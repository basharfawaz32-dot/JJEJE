import Foundation
import Network
import Darwin
import SwiftUI

// MARK: - Unified Cross-Play Wi-Fi LAN Manager (Android ↔ iPhone)
// Exact Byte-for-Byte Protocol Match to Android LanNetworkManager.kt:
// - TCP Port: 45455 (newline-delimited UTF-8 JSON)
// - UDP Discovery Beacon Port: 45456
// - Magic: "LIGHT_WARS_EXACT_LAN_V2"

final class LanManager: ObservableObject {
    static let tcpPort: UInt16 = 45455
    static let udpPort: UInt16 = 45456
    private static let beaconMagic = "LIGHT_WARS_EXACT_LAN_V2"

    @Published var isHosting = false
    @Published var isConnectedToHost = false
    @Published var localIp = "127.0.0.1"
    @Published var roomCode = "LWRS"
    @Published var hostName = ""
    @Published var config = MatchConfig()
    @Published var players: [PlayerState] = []
    @Published var discoveredRooms: [DiscoveredRoom] = []
    @Published var timeRemainingSec = 180
    @Published var matchActive = false
    @Published var statusMessage: String? = nil

    // Callbacks into UI / Battle Engine
    var onMatchStart: ((Int) -> Void)?
    var onMatchEnd: ((String) -> Void)?
    var onCombatEvent: (([String: Any]) -> Void)?
    var onDisconnected: (() -> Void)?

    private let queue = DispatchQueue(label: "com.laserpulse.lan", qos: .userInitiated)
    private var tcpListener: NWListener?
    private var hostClients: [ObjectIdentifier: HostClient] = [:]
    private var clientConn: NWConnection?
    private var clientBuffer = Data()

    private var udpSendSocket: Int32 = -1
    private var udpRecvSocket: Int32 = -1
    private var beaconTimer: Timer?
    private var matchTimer: Timer?
    private var discoveryRunning = false
    private var roomMap: [String: DiscoveredRoom] = [:]

    private weak var localStore: GameStore?

    private static let maxLineBytes = 4096
    private static let maxBufferBytes = 65536

    private final class HostClient {
        let conn: NWConnection
        var playerId: String?
        var buffer = Data()
        var lastShotTime: TimeInterval = 0
        var lastPowerUpTime: TimeInterval = 0
        init(_ conn: NWConnection) { self.conn = conn }
    }

    private static func sanitizeName(_ raw: String?) -> String {
        let cleaned = (raw ?? "")
            .replacingOccurrences(of: "\n", with: "")
            .replacingOccurrences(of: "\r", with: "")
            .replacingOccurrences(of: "\t", with: "")
            .replacingOccurrences(of: "<", with: "")
            .replacingOccurrences(of: ">", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return cleaned.isEmpty ? "مقاتل" : String(cleaned.prefix(16))
    }

    private static func sanitizeBlasterId(_ raw: String?) -> String {
        guard let candidate = raw, LightWarsCatalog.blasters.contains(where: { $0.id == candidate }) else {
            return "viper"
        }
        return candidate
    }

    init() {
        refreshLocalIp()
    }

    deinit {
        stopAll()
    }

    func attach(store: GameStore) {
        self.localStore = store
    }

    func refreshLocalIp() {
        localIp = Self.getLocalIPv4()
    }

    static func generateRoomCode() -> String {
        let alphabet = Array("ABCDEFGHJKLMNPQRSTUVWXYZ")
        return String((0..<4).map { _ in alphabet.randomElement()! })
    }

    static func getLocalIPv4() -> String {
        var best: (ip: String, prio: Int)? = nil
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let first = ifaddr else { return "127.0.0.1" }
        defer { freeifaddrs(ifaddr) }
        var ptr: UnsafeMutablePointer<ifaddrs>? = first
        while let current = ptr {
            let iface = current.pointee
            if let addr = iface.ifa_addr, addr.pointee.sa_family == UInt8(AF_INET) {
                let name = String(cString: iface.ifa_name)
                var hostname = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                getnameinfo(addr, socklen_t(addr.pointee.sa_len), &hostname, socklen_t(hostname.count), nil, 0, NI_NUMERICHOST)
                let ip = String(cString: hostname)
                if ip != "127.0.0.1" && !ip.hasPrefix("169.254.") {
                    let prio: Int
                    if name == "en0" { prio = 1 }
                    else if name.hasPrefix("ap") || name.hasPrefix("bridge") { prio = 2 }
                    else if ip.hasPrefix("192.168.") { prio = 3 }
                    else if ip.hasPrefix("10.") { prio = 4 }
                    else { prio = 5 }
                    if best == nil || prio < best!.prio { best = (ip, prio) }
                }
            }
            ptr = iface.ifa_next
        }
        return best?.ip ?? "127.0.0.1"
    }

    // MARK: - HOST MODE (TCP 45455 Server + UDP 45456 Broadcast Beacon)

    func startHosting(store: GameStore) {
        stopAll()
        attach(store: store)
        refreshLocalIp()
        roomCode = Self.generateRoomCode()
        hostName = store.playerName
        matchActive = false
        timeRemainingSec = config.durationSec

        let hostPlayer = PlayerState(
            id: store.playerId,
            name: store.playerName,
            rank: store.level,
            team: config.mode.isTeamMode ? .alpha : .none,
            hp: config.maxHp,
            maxHp: config.maxHp,
            isHost: true,
            blasterId: store.selectedBlasterId,
            laserColorHex: store.selectedBlaster.bulletArgB,
            slotNumber: 1,
            trackingModeName: "ARKIT_360"
        )
        players = [hostPlayer]

        do {
            let params = NWParameters.tcp
            params.allowLocalEndpointReuse = true
            let opts = NWProtocolTCP.Options()
            opts.noDelay = true
            params.defaultProtocolStack.transportProtocol = opts
            let port = NWEndpoint.Port(rawValue: Self.tcpPort)!
            let listener = try NWListener(using: params, on: port)
            listener.newConnectionHandler = { [weak self] conn in
                self?.handleIncomingClient(conn)
            }
            listener.stateUpdateHandler = { [weak self] state in
                DispatchQueue.main.async {
                    switch state {
                    case .ready:
                        self?.isHosting = true
                        self?.statusMessage = "الغرفة جاهزة على \(self?.localIp ?? "")"
                    case .failed(let err):
                        self?.statusMessage = "تعذر إنشاء الغرفة: \(err.localizedDescription)"
                    default: break
                    }
                }
            }
            listener.start(queue: queue)
            tcpListener = listener
            startUdpBeacon()
        } catch {
            statusMessage = "فشل تشغيل خادم الغرفة: \(error.localizedDescription)"
        }
    }

    func updateConfig(_ newConfig: MatchConfig) {
        config = newConfig
        timeRemainingSec = newConfig.durationSec
        for i in players.indices {
            players[i].maxHp = newConfig.maxHp
            players[i].hp = newConfig.maxHp
            if newConfig.mode.isTeamMode {
                if players[i].team == .none { players[i].team = (i % 2 == 0) ? .alpha : .bravo }
            } else {
                players[i].team = .none
            }
        }
        broadcastState()
    }

    func toggleLocalTeam() {
        guard config.mode.isTeamMode else { return }
        if isHosting {
            if let idx = players.firstIndex(where: { $0.id == localStore?.playerId }) {
                players[idx].team = (players[idx].team == .alpha) ? .bravo : .alpha
                broadcastState()
            }
        } else {
            sendClientJSON(["type": "TEAM_TOGGLE"])
        }
    }

    func hostStartMatch() {
        guard isHosting else { return }
        matchActive = true
        timeRemainingSec = config.durationSec
        for i in players.indices {
            players[i].hp = config.maxHp
            players[i].maxHp = config.maxHp
            players[i].score = 0
            players[i].eliminations = 0
            players[i].deaths = 0
            players[i].isEliminated = false
            players[i].respawnRemainingSec = 0
            players[i].isFlashed = false
        }
        broadcastRawJSON(["type": "MATCH_START", "countdownSec": 3])
        broadcastState()
        DispatchQueue.main.async { self.onMatchStart?(3) }
        startHostMatchTimer()
    }

    private func startHostMatchTimer() {
        matchTimer?.invalidate()
        matchTimer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] _ in
            guard let self = self, self.isHosting, self.matchActive else { return }
            for i in self.players.indices where self.players[i].isEliminated {
                self.players[i].respawnRemainingSec = max(0, self.players[i].respawnRemainingSec - 1)
                if self.players[i].respawnRemainingSec == 0 {
                    self.players[i].isEliminated = false
                    self.players[i].hp = self.config.maxHp
                }
            }
            self.timeRemainingSec = max(0, self.timeRemainingSec - 1)
            self.broadcastState()
            if self.timeRemainingSec == 0 {
                self.finishHostMatch()
            }
        }
    }

    private func finishHostMatch() {
        matchTimer?.invalidate()
        matchTimer = nil
        matchActive = false
        let winner: String
        if config.mode.isTeamMode {
            let alpha = players.filter { $0.team == .alpha }.reduce(0) { $0 + $1.eliminations }
            let bravo = players.filter { $0.team == .bravo }.reduce(0) { $0 + $1.eliminations }
            winner = alpha > bravo ? "فوز فريق ألفا!" : (bravo > alpha ? "فوز فريق برافو!" : "تعادل مثير!")
        } else {
            let top = players.max(by: { $0.eliminations < $1.eliminations })
            winner = top != nil ? "الفائز: \(top!.name)" : "انتهت الجولة"
        }
        broadcastRawJSON(["type": "MATCH_END", "winnerLabelAr": winner])
        broadcastState()
        DispatchQueue.main.async { self.onMatchEnd?(winner) }
    }

    func sendShot(damage: Int, targetId: String?, colorHex: Int64) {
        guard let store = localStore else { return }
        if isHosting {
            handleShotOnHost(shooterId: store.playerId, targetId: targetId, damage: damage, colorHex: colorHex)
        } else {
            var payload: [String: Any] = [
                "type": "SHOT",
                "shooterId": store.playerId,
                "damage": damage,
                "colorHex": colorHex,
                "coverClear": true,
                "sightLocked": targetId != nil,
                "visibilityScore": targetId != nil ? 1.0 : 0.0
            ]
            if let t = targetId { payload["targetId"] = t }
            sendClientJSON(payload)
        }
    }

    func sendPowerUp(_ powerUp: PowerUpType) {
        guard let store = localStore else { return }
        if isHosting {
            handlePowerUpOnHost(senderId: store.playerId, powerUp: powerUp)
        } else {
            sendClientJSON([
                "type": "POWERUP",
                "senderId": store.playerId,
                "powerUp": powerUp.rawValue
            ])
        }
    }

    private func handleShotOnHost(shooterId: String, targetId: String?, damage: Int, colorHex: Int64) {
        guard isHosting, matchActive, let sIdx = players.firstIndex(where: { $0.id == shooterId }) else { return }
        guard let tId = targetId, let tIdx = players.firstIndex(where: { $0.id == tId }), sIdx != tIdx else { return }
        guard !players[sIdx].isEliminated, !players[tIdx].isEliminated else { return }
        if config.mode.isTeamMode && !config.friendlyFire && players[sIdx].team == players[tIdx].team { return }

        let baseDmg = LightWarsCatalog.blaster(id: players[sIdx].blasterId).damage
        let maxAllowedDmg = min(360, max(20, baseDmg * 2))
        let dmg = min(maxAllowedDmg, max(5, damage))
        players[tIdx].hp = max(0, players[tIdx].hp - dmg)
        let killed = players[tIdx].hp == 0
        if killed {
            players[tIdx].isEliminated = true
            players[tIdx].respawnRemainingSec = config.respawnSec
            players[tIdx].deaths += 1
            players[sIdx].eliminations += 1
            players[sIdx].score += 100
        }
        let evt: [String: Any] = [
            "type": "EVENT",
            "kind": killed ? "ELIM" : "HIT",
            "shooterId": shooterId,
            "targetId": tId,
            "shooterName": players[sIdx].name,
            "targetName": players[tIdx].name,
            "damage": dmg,
            "colorHex": colorHex
        ]
        broadcastRawJSON(evt)
        broadcastState()
        DispatchQueue.main.async { self.onCombatEvent?(evt) }
    }

    private func handlePowerUpOnHost(senderId: String, powerUp: PowerUpType) {
        guard let sIdx = players.firstIndex(where: { $0.id == senderId }) else { return }
        if powerUp == .flashBang {
            let senderTeam = players[sIdx].team
            for i in players.indices where i != sIdx {
                if !config.mode.isTeamMode || players[i].team != senderTeam {
                    players[i].isFlashed = true
                }
            }
            let evt: [String: Any] = [
                "type": "EVENT",
                "kind": "FLASH",
                "senderId": senderId,
                "senderName": players[sIdx].name
            ]
            broadcastRawJSON(evt)
            broadcastState()
            DispatchQueue.main.async { self.onCombatEvent?(evt) }
            DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) { [weak self] in
                guard let self = self else { return }
                for i in self.players.indices { self.players[i].isFlashed = false }
                self.broadcastState()
            }
        }
    }

    private func handleIncomingClient(_ conn: NWConnection) {
        let client = HostClient(conn)
        let key = ObjectIdentifier(conn)
        hostClients[key] = client
        conn.stateUpdateHandler = { [weak self] state in
            switch state {
            case .failed, .cancelled:
                self?.removeHostClient(key)
            default: break
            }
        }
        conn.start(queue: queue)
        receiveLoop(client: client, key: key)
    }

    private func receiveLoop(client: HostClient, key: ObjectIdentifier) {
        client.conn.receive(minimumIncompleteLength: 1, maximumLength: 16384) { [weak self] data, _, isComplete, err in
            guard let self = self else { return }
            if let data = data, !data.isEmpty {
                if client.buffer.count + data.count > Self.maxBufferBytes {
                    client.buffer.removeAll()
                    self.removeHostClient(key)
                    return
                }
                client.buffer.append(data)
                while let nl = client.buffer.firstIndex(of: 0x0A) {
                    let lineData = client.buffer.subdata(in: 0..<nl)
                    client.buffer.removeSubrange(0...nl)
                    if lineData.count <= Self.maxLineBytes,
                       let obj = try? JSONSerialization.jsonObject(with: lineData) as? [String: Any] {
                        self.processHostMessage(obj, from: client)
                    }
                }
                if client.buffer.count > Self.maxLineBytes {
                    client.buffer.removeAll()
                    self.removeHostClient(key)
                    return
                }
            }
            if isComplete || err != nil {
                self.removeHostClient(key)
            } else {
                self.receiveLoop(client: client, key: key)
            }
        }
    }

    private func removeHostClient(_ key: ObjectIdentifier) {
        guard let client = hostClients.removeValue(forKey: key) else { return }
        client.conn.cancel()
        if let pid = client.playerId {
            DispatchQueue.main.async {
                self.players.removeAll { $0.id == pid }
                self.broadcastState()
            }
        }
    }

    private func processHostMessage(_ json: [String: Any], from client: HostClient) {
        let type = json["type"] as? String ?? ""
        DispatchQueue.main.async {
            switch type {
            case "JOIN":
                guard let rawPid = json["playerId"] as? String else { return }
                let pid = String(rawPid.trimmingCharacters(in: .whitespacesAndNewlines).prefix(64))
                guard !pid.isEmpty else { return }
                let existing = self.players.contains { $0.id == pid }
                if !existing && self.players.count >= self.config.maxPlayers {
                    let err: [String: Any] = ["type": "ERROR", "message": "الغرفة ممتلئة (\(self.config.maxPlayers)/\(self.config.maxPlayers))"]
                    self.sendJSON(err, on: client.conn)
                    return
                }
                client.playerId = pid
                let alphaCount = self.players.filter { $0.team == .alpha }.count
                let bravoCount = self.players.filter { $0.team == .bravo }.count
                let team: Team = self.config.mode.isTeamMode ? (alphaCount <= bravoCount ? .alpha : .bravo) : .none
                let cleanRank = min(9999, max(1, (json["rank"] as? Int) ?? 1))
                let p = PlayerState(
                    id: pid,
                    name: Self.sanitizeName(json["name"] as? String),
                    rank: cleanRank,
                    team: team,
                    hp: self.config.maxHp,
                    maxHp: self.config.maxHp,
                    isHost: false,
                    blasterId: Self.sanitizeBlasterId(json["blasterId"] as? String),
                    laserColorHex: Int64((json["laserColorHex"] as? NSNumber)?.int64Value ?? Int64(bitPattern: 0xFFFF2A6D)),
                    slotNumber: self.players.count + 1
                )
                self.players.removeAll { $0.id == pid }
                self.players.append(p)
                self.broadcastState()
            case "SHOT":
                guard let shooter = client.playerId, !shooter.isEmpty else { return }
                let now = Date().timeIntervalSince1970
                guard now - client.lastShotTime >= 0.05 else { return }
                client.lastShotTime = now
                let target = (json["targetId"] as? String).map { String($0.prefix(64)) }
                let dmg = (json["damage"] as? Int) ?? 20
                let color = Int64((json["colorHex"] as? NSNumber)?.int64Value ?? Int64(bitPattern: 0xFF00F0FF))
                self.handleShotOnHost(shooterId: shooter, targetId: target, damage: dmg, colorHex: color)
            case "POWERUP":
                guard let sender = client.playerId, !sender.isEmpty else { return }
                let now = Date().timeIntervalSince1970
                guard now - client.lastPowerUpTime >= 1.0 else { return }
                client.lastPowerUpTime = now
                if let raw = json["powerUp"] as? String, let pu = PowerUpType(rawValue: raw) {
                    self.handlePowerUpOnHost(senderId: sender, powerUp: pu)
                }
            case "TEAM_TOGGLE":
                guard let pid = client.playerId, self.config.mode.isTeamMode,
                      let idx = self.players.firstIndex(where: { $0.id == pid }) else { return }
                self.players[idx].team = (self.players[idx].team == .alpha) ? .bravo : .alpha
                self.broadcastState()
            case "LOADOUT":
                guard let pid = client.playerId,
                      let idx = self.players.firstIndex(where: { $0.id == pid }) else { return }
                self.players[idx].blasterId = Self.sanitizeBlasterId(json["blasterId"] as? String)
                self.players[idx].laserColorHex = Int64((json["laserColorHex"] as? NSNumber)?.int64Value ?? Int64(bitPattern: 0xFF00F0FF))
                self.broadcastState()
            default:
                break
            }
        }
    }

    private func broadcastState() {
        let pArr: [[String: Any]] = players.map { p in
            [
                "id": p.id, "name": p.name, "rank": p.rank, "team": p.team.rawValue,
                "hp": p.hp, "maxHp": p.maxHp, "score": p.score,
                "eliminations": p.eliminations, "deaths": p.deaths,
                "isHost": p.isHost, "isEliminated": p.isEliminated,
                "respawnRemainingSec": p.respawnRemainingSec, "isFlashed": p.isFlashed,
                "blasterId": p.blasterId, "laserColorHex": p.laserColorHex,
                "slotNumber": p.slotNumber, "outfitSigCompact": p.outfitSigCompact,
                "poseX": Double(p.poseX), "poseY": Double(p.poseY), "poseZ": Double(p.poseZ),
                "headingDeg": Double(p.headingDeg), "trackingModeName": p.trackingModeName
            ]
        }
        let payload: [String: Any] = [
            "type": "STATE",
            "roomCode": roomCode,
            "hostName": hostName,
            "timeRemainingSec": timeRemainingSec,
            "matchActive": matchActive,
            "config": [
                "mode": config.mode.rawValue,
                "durationSec": config.durationSec,
                "maxHp": config.maxHp,
                "friendlyFire": config.friendlyFire,
                "respawnSec": config.respawnSec
            ],
            "players": pArr
        ]
        broadcastRawJSON(payload)
    }

    private func broadcastRawJSON(_ obj: [String: Any]) {
        guard !hostClients.isEmpty else { return }
        for c in hostClients.values { sendJSON(obj, on: c.conn) }
    }

    private func sendJSON(_ obj: [String: Any], on conn: NWConnection) {
        guard var data = try? JSONSerialization.data(withJSONObject: obj) else { return }
        data.append(0x0A)
        conn.send(content: data, completion: .contentProcessed { _ in })
    }

    // MARK: - UDP Beacon Broadcaster (Matches Android 1100ms Interval)

    private func startUdpBeacon() {
        stopUdpBeacon()
        let fd = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        guard fd >= 0 else { return }
        var yes: Int32 = 1
        setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &yes, socklen_t(MemoryLayout<Int32>.size))
        udpSendSocket = fd

        beaconTimer = Timer.scheduledTimer(withTimeInterval: 1.1, repeats: true) { [weak self] _ in
            self?.sendBeaconPacket()
        }
        sendBeaconPacket()
    }

    private func sendBeaconPacket() {
        guard udpSendSocket >= 0 else { return }
        let ip = Self.getLocalIPv4()
        let obj: [String: Any] = [
            "magic": Self.beaconMagic,
            "hostName": hostName,
            "hostIp": ip,
            "port": Int(Self.tcpPort),
            "roomCode": roomCode,
            "mode": config.mode.rawValue,
            "playerCount": players.count,
            "maxPlayers": config.maxPlayers,
            "isStarted": matchActive
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: obj) else { return }
        sendUdpData(data, to: "255.255.255.255")
        let parts = ip.split(separator: ".")
        if parts.count == 4 {
            sendUdpData(data, to: "\(parts[0]).\(parts[1]).\(parts[2]).255")
        }
    }

    private func sendUdpData(_ data: Data, to ip: String) {
        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = Self.udpPort.bigEndian
        inet_pton(AF_INET, ip, &addr.sin_addr)
        data.withUnsafeBytes { raw in
            guard let ptr = raw.baseAddress else { return }
            withUnsafePointer(to: &addr) { aPtr in
                aPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sPtr in
                    _ = sendto(udpSendSocket, ptr, data.count, 0, sPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                }
            }
        }
    }

    private func stopUdpBeacon() {
        beaconTimer?.invalidate()
        beaconTimer = nil
        if udpSendSocket >= 0 {
            close(udpSendSocket)
            udpSendSocket = -1
        }
    }

    // MARK: - UDP Discovery Listener (Finds BOTH Android & iPhone Hosts)

    func startDiscovery() {
        stopDiscovery()
        roomMap.removeAll()
        discoveredRooms = []
        discoveryRunning = true

        queue.async { [weak self] in
            guard let self = self else { return }
            let fd = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
            guard fd >= 0 else { return }
            var yes: Int32 = 1
            setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, &yes, socklen_t(MemoryLayout<Int32>.size))
            setsockopt(fd, SOL_SOCKET, SO_REUSEPORT, &yes, socklen_t(MemoryLayout<Int32>.size))
            var tv = timeval(tv_sec: 1, tv_usec: 0)
            setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, socklen_t(MemoryLayout<timeval>.size))

            var addr = sockaddr_in()
            addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
            addr.sin_family = sa_family_t(AF_INET)
            addr.sin_port = Self.udpPort.bigEndian
            addr.sin_addr.s_addr = INADDR_ANY

            let bindRes = withUnsafePointer(to: &addr) { aPtr in
                aPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sPtr in
                    bind(fd, sPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                }
            }
            guard bindRes == 0 else {
                close(fd)
                return
            }
            self.udpRecvSocket = fd

            var buf = [UInt8](repeating: 0, count: 2048)
            while self.discoveryRunning {
                var sender = sockaddr_in()
                var senderLen = socklen_t(MemoryLayout<sockaddr_in>.size)
                let count = withUnsafeMutablePointer(to: &sender) { sPtr in
                    sPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { saPtr in
                        recvfrom(fd, &buf, buf.count, 0, saPtr, &senderLen)
                    }
                }
                if count > 0 {
                    let data = Data(buf[0..<count])
                    if let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                       (json["magic"] as? String) == Self.beaconMagic {
                        var ipBuf = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
                        inet_ntop(AF_INET, &sender.sin_addr, &ipBuf, socklen_t(INET_ADDRSTRLEN))
                        let fallbackIp = String(cString: ipBuf)
                        let ip = (json["hostIp"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? fallbackIp
                        let modeRaw = (json["mode"] as? String) ?? GameMode.teams.rawValue
                        let room = DiscoveredRoom(
                            hostName: (json["hostName"] as? String) ?? "HOST",
                            hostIp: ip,
                            port: (json["port"] as? Int) ?? Int(Self.tcpPort),
                            roomCode: (json["roomCode"] as? String) ?? "----",
                            mode: GameMode(rawValue: modeRaw) ?? .teams,
                            playerCount: (json["playerCount"] as? Int) ?? 1,
                            maxPlayers: (json["maxPlayers"] as? Int) ?? 6,
                            isStarted: (json["isStarted"] as? Bool) ?? false,
                            lastSeenMs: Int64(Date().timeIntervalSince1970 * 1000)
                        )
                        self.roomMap[ip] = room
                    }
                }
                let now = Int64(Date().timeIntervalSince1970 * 1000)
                self.roomMap = self.roomMap.filter { now - $0.value.lastSeenMs <= 5000 }
                let sorted = self.roomMap.values.sorted { $0.lastSeenMs > $1.lastSeenMs }
                DispatchQueue.main.async { self.discoveredRooms = sorted }
            }
            close(fd)
            self.udpRecvSocket = -1
        }
    }

    func stopDiscovery() {
        discoveryRunning = false
        if udpRecvSocket >= 0 {
            close(udpRecvSocket)
            udpRecvSocket = -1
        }
    }

    // MARK: - Client Mode (Join Android or iPhone Host by IP)

    func joinRoom(ip: String, port: UInt16 = tcpPort, store: GameStore) {
        stopClient()
        attach(store: store)
        let cleanIp = ip.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanIp.isEmpty else {
            statusMessage = "أدخل عنوان IP الخاص بالمضيف أولاً"
            return
        }
        statusMessage = "جاري الاتصال بـ \(cleanIp)..."
        let opts = NWProtocolTCP.Options()
        opts.noDelay = true
        let params = NWParameters.tcp
        params.defaultProtocolStack.transportProtocol = opts
        let endpoint = NWEndpoint.hostPort(host: NWEndpoint.Host(cleanIp), port: NWEndpoint.Port(rawValue: port) ?? NWEndpoint.Port(rawValue: Self.tcpPort)!)
        let conn = NWConnection(to: endpoint, using: params)
        clientConn = conn
        clientBuffer.removeAll()

        conn.stateUpdateHandler = { [weak self] state in
            guard let self = self else { return }
            switch state {
            case .ready:
                self.sendClientJSON([
                    "type": "JOIN",
                    "playerId": store.playerId,
                    "name": store.playerName,
                    "rank": store.level,
                    "blasterId": store.selectedBlasterId,
                    "laserColorHex": store.selectedBlaster.bulletArgB
                ])
                DispatchQueue.main.async {
                    self.isConnectedToHost = true
                    self.statusMessage = "متصل بالمضيف \(cleanIp)"
                }
                self.clientReceiveLoop()
            case .failed:
                DispatchQueue.main.async {
                    self.isConnectedToHost = false
                    self.statusMessage = "تعذر الاتصال بـ \(cleanIp) — تأكد من نفس شبكة Wi-Fi"
                    self.onDisconnected?()
                }
            default: break
            }
        }
        conn.start(queue: queue)
    }

    private func clientReceiveLoop() {
        clientConn?.receive(minimumIncompleteLength: 1, maximumLength: 16384) { [weak self] data, _, isComplete, err in
            guard let self = self else { return }
            if let data = data, !data.isEmpty {
                if self.clientBuffer.count + data.count > Self.maxBufferBytes {
                    self.clientBuffer.removeAll()
                    self.stopClient()
                    DispatchQueue.main.async { self.onDisconnected?() }
                    return
                }
                self.clientBuffer.append(data)
                while let nl = self.clientBuffer.firstIndex(of: 0x0A) {
                    let lineData = self.clientBuffer.subdata(in: 0..<nl)
                    self.clientBuffer.removeSubrange(0...nl)
                    if lineData.count <= Self.maxLineBytes * 8,
                       let json = try? JSONSerialization.jsonObject(with: lineData) as? [String: Any] {
                        self.handleServerMessage(json)
                    }
                }
            }
            if isComplete || err != nil {
                DispatchQueue.main.async {
                    self.isConnectedToHost = false
                    self.onDisconnected?()
                }
            } else {
                self.clientReceiveLoop()
            }
        }
    }

    private func handleServerMessage(_ json: [String: Any]) {
        let type = json["type"] as? String ?? ""
        DispatchQueue.main.async {
            switch type {
            case "STATE":
                self.roomCode = String(((json["roomCode"] as? String) ?? "----").prefix(8))
                self.hostName = Self.sanitizeName(json["hostName"] as? String)
                self.timeRemainingSec = min(3600, max(0, (json["timeRemainingSec"] as? Int) ?? 180))
                self.matchActive = (json["matchActive"] as? Bool) ?? false
                if let cfg = json["config"] as? [String: Any] {
                    self.config = MatchConfig(
                        mode: GameMode(rawValue: (cfg["mode"] as? String) ?? "TEAMS") ?? .teams,
                        durationSec: min(1200, max(30, (cfg["durationSec"] as? Int) ?? 180)),
                        maxHp: min(2000, max(50, (cfg["maxHp"] as? Int) ?? 500)),
                        friendlyFire: (cfg["friendlyFire"] as? Bool) ?? false,
                        respawnSec: min(30, max(1, (cfg["respawnSec"] as? Int) ?? 4))
                    )
                }
                if let arr = json["players"] as? [[String: Any]] {
                    self.players = arr.prefix(12).map { o in
                        PlayerState(
                            id: String(((o["id"] as? String) ?? "").prefix(64)),
                            name: Self.sanitizeName(o["name"] as? String),
                            rank: min(9999, max(1, (o["rank"] as? Int) ?? 1)),
                            team: Team(rawValue: (o["team"] as? String) ?? "NONE") ?? .none,
                            hp: min(2000, max(0, (o["hp"] as? Int) ?? 500)),
                            maxHp: min(2000, max(50, (o["maxHp"] as? Int) ?? 500)),
                            score: max(0, (o["score"] as? Int) ?? 0),
                            eliminations: max(0, (o["eliminations"] as? Int) ?? 0),
                            deaths: max(0, (o["deaths"] as? Int) ?? 0),
                            isHost: (o["isHost"] as? Bool) ?? false,
                            isEliminated: (o["isEliminated"] as? Bool) ?? false,
                            respawnRemainingSec: min(60, max(0, (o["respawnRemainingSec"] as? Int) ?? 0)),
                            isFlashed: (o["isFlashed"] as? Bool) ?? false,
                            blasterId: Self.sanitizeBlasterId(o["blasterId"] as? String),
                            laserColorHex: Int64((o["laserColorHex"] as? NSNumber)?.int64Value ?? Int64(bitPattern: 0xFFFFD166)),
                            slotNumber: min(12, max(1, (o["slotNumber"] as? Int) ?? 1))
                        )
                    }
                }
            case "MATCH_START":
                self.onMatchStart?((json["countdownSec"] as? Int) ?? 3)
            case "MATCH_END":
                self.onMatchEnd?((json["winnerLabelAr"] as? String) ?? "انتهت الجولة")
            case "EVENT":
                self.onCombatEvent?(json)
            case "ERROR":
                self.statusMessage = (json["message"] as? String) ?? "خطأ في الغرفة"
            default:
                break
            }
        }
    }

    private func sendClientJSON(_ obj: [String: Any]) {
        guard let conn = clientConn else { return }
        sendJSON(obj, on: conn)
    }

    func stopClient() {
        clientConn?.cancel()
        clientConn = nil
        isConnectedToHost = false
    }

    func stopHost() {
        matchTimer?.invalidate()
        matchTimer = nil
        stopUdpBeacon()
        tcpListener?.cancel()
        tcpListener = nil
        for c in hostClients.values { c.conn.cancel() }
        hostClients.removeAll()
        isHosting = false
    }

    func stopAll() {
        stopDiscovery()
        stopHost()
        stopClient()
    }
}

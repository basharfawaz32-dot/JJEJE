import Foundation
import Network
import Darwin
import SwiftUI

// MARK: - Unified Cross-Play Wi-Fi LAN Manager (Android ↔ iPhone)
// Exact Byte-for-Byte Protocol Match to Android LanNetworkManager.kt:
// - TCP Port: 45455 (newline-delimited UTF-8 JSON)
// - UDP Discovery Beacon Port: 45456
// - Bonjour Service: _laserpulse._tcp (triggers iOS Local Network permission cleanly)
// - Magic: "LIGHT_WARS_EXACT_LAN_V2"

final class LanManager: ObservableObject {
    static let tcpPort: UInt16 = 45455
    static let udpPort: UInt16 = 45456
    private static let beaconMagic = "LIGHT_WARS_EXACT_LAN_V2"
    private static let bonjourType = "_laserpulse._tcp"

    @Published var isHosting = false
    @Published var isConnecting = false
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
    private var bonjourBrowser: NWBrowser?
    private var hostClients: [ObjectIdentifier: HostClient] = [:]
    private var clientConn: NWConnection?
    private var clientConnectTimeout: DispatchWorkItem?
    private var clientBuffer = Data()
    private var clientConnectionGen: Int = 0

    private var udpSendSockets: [(fd: Int32, broadcastIp: String)] = []
    private var udpRecvSocket: Int32 = -1
    private var beaconTimer: DispatchSourceTimer?
    private var matchTimer: DispatchSourceTimer?
    private var discoveryRunning = false
    private var discoveryGen: Int = 0
    private var roomMap: [String: DiscoveredRoom] = [:]

    // Thread-safe snapshot of beacon fields read on background queue
    private struct BeaconSnapshot {
        var hostName: String = "HOST"
        var roomCode: String = "LWRS"
        var modeRaw: String = GameMode.teams.rawValue
        var playerCount: Int = 1
        var maxPlayers: Int = 6
        var isStarted: Bool = false
    }
    private var beaconSnapshot = BeaconSnapshot()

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

    private struct LanInterface {
        let name: String
        let index: UInt32
        let ip: String
        let broadcastIp: String
        let priority: Int
    }

    // MARK: - Safe JSON Helpers (Kotlin Int/Long/Double/Boolean Compatible)

    private static func readInt(_ value: Any?, default def: Int) -> Int {
        if let n = value as? NSNumber { return n.intValue }
        if let s = value as? String, let v = Int(s) { return v }
        return def
    }

    private static func readInt64(_ value: Any?, default def: Int64) -> Int64 {
        if let n = value as? NSNumber { return n.int64Value }
        if let s = value as? String, let v = Int64(s) { return v }
        return def
    }

    private static func readBool(_ value: Any?, default def: Bool) -> Bool {
        if let b = value as? Bool { return b }
        if let n = value as? NSNumber { return n.boolValue }
        return def
    }

    private static func readFloat(_ value: Any?, default def: Float) -> Float {
        if let n = value as? NSNumber {
            let f = n.floatValue
            return f.isFinite ? f : def
        }
        if let s = value as? String, let f = Float(s), f.isFinite { return f }
        return def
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

    private static func isPrivateIPv4(_ ip: String) -> Bool {
        let parts = ip.split(separator: ".").compactMap { Int($0) }
        guard parts.count == 4, parts.allSatisfy({ (0...255).contains($0) }) else { return false }
        if parts[0] == 10 { return true }
        if parts[0] == 172 && (16...31).contains(parts[1]) { return true }
        if parts[0] == 192 && parts[1] == 168 { return true }
        return false
    }

    private static func isVirtualOrCellularInterface(_ name: String) -> Bool {
        let lower = name.lowercased()
        return lower.hasPrefix("lo") ||
               lower.hasPrefix("pdp_ip") ||
               lower.hasPrefix("utun") ||
               lower.hasPrefix("ipsec") ||
               lower.hasPrefix("ppp") ||
               lower.hasPrefix("awdl") ||
               lower.hasPrefix("llw") ||
               lower.hasPrefix("anpi") ||
               lower.hasPrefix("gif") ||
               lower.hasPrefix("stf")
    }

    private static func activeLanInterfaces() -> [LanInterface] {
        var result: [LanInterface] = []
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let first = ifaddr else { return result }
        defer { freeifaddrs(ifaddr) }

        var ptr: UnsafeMutablePointer<ifaddrs>? = first
        while let current = ptr {
            let iface = current.pointee
            let flags = Int32(iface.ifa_flags)
            let isUp = (flags & IFF_UP) != 0 && (flags & IFF_RUNNING) != 0 && (flags & IFF_LOOPBACK) == 0
            if isUp, let addr = iface.ifa_addr, addr.pointee.sa_family == UInt8(AF_INET) {
                let name = String(cString: iface.ifa_name)
                if !isVirtualOrCellularInterface(name) {
                    var hostBuf = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                    getnameinfo(addr, socklen_t(addr.pointee.sa_len), &hostBuf, socklen_t(hostBuf.count), nil, 0, NI_NUMERICHOST)
                    let ip = String(cString: hostBuf)

                    if ip != "127.0.0.1" && ip != "0.0.0.0" && !ip.hasPrefix("169.254.") {
                        var bcast = ""
                        if (flags & IFF_BROADCAST) != 0, let dst = iface.ifa_dstaddr, dst.pointee.sa_family == UInt8(AF_INET) {
                            var bBuf = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                            getnameinfo(dst, socklen_t(dst.pointee.sa_len), &bBuf, socklen_t(bBuf.count), nil, 0, NI_NUMERICHOST)
                            let candidate = String(cString: bBuf)
                            if !candidate.isEmpty && candidate != "0.0.0.0" {
                                bcast = candidate
                            }
                        }
                        if bcast.isEmpty {
                            let parts = ip.split(separator: ".")
                            if parts.count == 4 {
                                bcast = "\(parts[0]).\(parts[1]).\(parts[2]).255"
                            } else {
                                bcast = "255.255.255.255"
                            }
                        }

                        let prio: Int
                        if name == "en0" { prio = 1 }
                        else if name.hasPrefix("bridge") || name.hasPrefix("ap") { prio = 2 }
                        else if name.hasPrefix("en") { prio = 3 }
                        else if ip.hasPrefix("192.168.") { prio = 4 }
                        else if ip.hasPrefix("172.20.10.") { prio = 5 }
                        else if ip.hasPrefix("10.") { prio = 6 }
                        else { prio = 7 }

                        let idx = if_nametoindex(name)
                        result.append(LanInterface(name: name, index: idx, ip: ip, broadcastIp: bcast, priority: prio))
                    }
                }
            }
            ptr = iface.ifa_next
        }
        return result.sorted { $0.priority < $1.priority }
    }

    static func getLocalIPv4() -> String {
        activeLanInterfaces().first?.ip ?? "127.0.0.1"
    }

    static func makeLanTcpParameters() -> NWParameters {
        let tcpOpts = NWProtocolTCP.Options()
        tcpOpts.noDelay = true
        tcpOpts.connectionTimeout = 5
        let params = NWParameters(tls: nil, tcp: tcpOpts)
        params.allowLocalEndpointReuse = true
        params.prohibitedInterfaceTypes = [.cellular]
        params.includePeerToPeer = true
        if let ipOpts = params.defaultProtocolStack.internetProtocol as? NWProtocolIP.Options {
            ipOpts.version = .v4
        }
        return params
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

    private func syncBeaconSnapshot() {
        let snap = BeaconSnapshot(
            hostName: hostName.isEmpty ? "HOST" : hostName,
            roomCode: roomCode,
            modeRaw: config.mode.rawValue,
            playerCount: max(1, players.count),
            maxPlayers: config.maxPlayers,
            isStarted: matchActive
        )
        queue.async { [weak self] in
            self?.beaconSnapshot = snap
        }
    }

    // MARK: - HOST MODE (TCP 45455 Server + UDP 45456 Multi-Interface Beacon + Bonjour)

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
            outfitSigCompact: store.myOutfitSigCompact,
            trackingModeName: "ARKIT_360"
        )
        players = [hostPlayer]
        syncBeaconSnapshot()

        do {
            let params = Self.makeLanTcpParameters()
            let port = NWEndpoint.Port(rawValue: Self.tcpPort)!
            let listener = try NWListener(using: params, on: port)
            listener.service = NWListener.Service(name: "\(roomCode)-\(store.playerName)", type: Self.bonjourType)
            listener.newConnectionHandler = { [weak self] conn in
                self?.handleIncomingClient(conn)
            }
            listener.stateUpdateHandler = { [weak self] state in
                DispatchQueue.main.async {
                    switch state {
                    case .ready:
                        self?.isHosting = true
                        self?.refreshLocalIp()
                        self?.statusMessage = "الغرفة جاهزة على \(self?.localIp ?? "")"
                    case .waiting(let err):
                        self?.statusMessage = "بانتظار الشبكة المحلية... (\(err.localizedDescription))"
                    case .failed(let err):
                        self?.isHosting = false
                        self?.statusMessage = "تعذر إنشاء الغرفة — تأكد من إذن الشبكة المحلية: \(err.localizedDescription)"
                    default: break
                    }
                }
            }
            listener.start(queue: queue)
            tcpListener = listener
            isHosting = true
            startUdpBeacon()
        } catch {
            isHosting = false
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
        syncBeaconSnapshot()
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
        syncBeaconSnapshot()
        broadcastRawJSON(["type": "MATCH_START", "countdownSec": 3])
        broadcastState()
        DispatchQueue.main.async { self.onMatchStart?(3) }
        startHostMatchTimer()
    }

    private func startHostMatchTimer() {
        matchTimer?.cancel()
        matchTimer = nil
        let timer = DispatchSource.makeTimerSource(queue: .main)
        timer.schedule(deadline: .now() + 1.0, repeating: 1.0)
        timer.setEventHandler { [weak self] in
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
        timer.resume()
        matchTimer = timer
    }

    private func finishHostMatch() {
        matchTimer?.cancel()
        matchTimer = nil
        matchActive = false
        syncBeaconSnapshot()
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

    func sendOutfitSig(_ sig: String, store: GameStore) {
        let trimmed = sig.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        store.myOutfitSigCompact = trimmed
        store.outfitCaptured = true
        store.showIdentityScanner = false
        if let idx = players.firstIndex(where: { $0.id == store.playerId }) {
            players[idx].outfitSigCompact = trimmed
        }
        if isHosting {
            broadcastState()
        } else if isConnectedToHost {
            sendClientJSON([
                "type": "OUTFIT_SIG",
                "sig": trimmed
            ])
        }
        let parsed = OutfitSignature.fromCompactString(trimmed)
        let label = (parsed?.hasFaceZone == true) ? "بصمة الوجه والملابس" : "بصمة الملابس فقط"
        store.showToast("تم حفظ \(label) ✓")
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
            "event": killed ? "KILL" : "HIT",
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
                "event": "POWERUP",
                "kind": "FLASH",
                "powerUp": powerUp.rawValue,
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
                    var lineData = client.buffer.subdata(in: 0..<nl)
                    client.buffer.removeSubrange(0...nl)
                    if lineData.last == 0x0D { lineData.removeLast() }
                    if !lineData.isEmpty, lineData.count <= Self.maxLineBytes,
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
                self.syncBeaconSnapshot()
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
                let cleanRank = min(9999, max(1, Self.readInt(json["rank"], default: 1)))
                let joinSig = String(((json["outfitSigCompact"] as? String) ?? "").prefix(512))
                let p = PlayerState(
                    id: pid,
                    name: Self.sanitizeName(json["name"] as? String),
                    rank: cleanRank,
                    team: team,
                    hp: self.config.maxHp,
                    maxHp: self.config.maxHp,
                    isHost: false,
                    blasterId: Self.sanitizeBlasterId(json["blasterId"] as? String),
                    laserColorHex: Self.readInt64(json["laserColorHex"], default: Int64(bitPattern: 0xFFFF2A6D)),
                    slotNumber: self.players.count + 1,
                    outfitSigCompact: joinSig
                )
                self.players.removeAll { $0.id == pid }
                self.players.append(p)
                self.statusMessage = "انضم لاعب: \(p.name)"
                self.syncBeaconSnapshot()
                self.broadcastState()
            case "SHOT":
                guard let shooter = client.playerId, !shooter.isEmpty else { return }
                let now = Date().timeIntervalSince1970
                guard now - client.lastShotTime >= 0.05 else { return }
                client.lastShotTime = now
                let target = (json["targetId"] as? String).map { String($0.prefix(64)) }
                let dmg = Self.readInt(json["damage"], default: 20)
                let color = Self.readInt64(json["colorHex"], default: Int64(bitPattern: 0xFF00F0FF))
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
                self.players[idx].laserColorHex = Self.readInt64(json["laserColorHex"], default: Int64(bitPattern: 0xFF00F0FF))
                self.broadcastState()
            case "OUTFIT_SIG":
                guard let pid = client.playerId,
                      let idx = self.players.firstIndex(where: { $0.id == pid }) else { return }
                let sig = String(((json["sig"] as? String) ?? "").prefix(512))
                self.players[idx].outfitSigCompact = sig
                self.broadcastState()
            case "POSE":
                guard let pid = client.playerId,
                      let idx = self.players.firstIndex(where: { $0.id == pid }) else { return }
                self.players[idx].poseX = Self.readFloat(json["x"], default: self.players[idx].poseX)
                self.players[idx].poseY = Self.readFloat(json["y"], default: self.players[idx].poseY)
                self.players[idx].poseZ = Self.readFloat(json["z"], default: self.players[idx].poseZ)
                self.players[idx].headingDeg = Self.readFloat(json["headingDeg"], default: self.players[idx].headingDeg)
                if let tm = (json["trackingModeName"] as? String) ?? (json["trackingMode"] as? String), !tm.isEmpty {
                    self.players[idx].trackingModeName = String(tm.prefix(32))
                }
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
        queue.async { [weak self] in
            guard let self = self, !self.hostClients.isEmpty else { return }
            for c in self.hostClients.values {
                self.sendJSON(obj, on: c.conn)
            }
        }
    }

    private func sendJSON(_ obj: [String: Any], on conn: NWConnection) {
        guard var data = try? JSONSerialization.data(withJSONObject: obj) else { return }
        data.append(0x0A)
        conn.send(content: data, completion: .contentProcessed { _ in })
    }

    // MARK: - UDP Beacon Broadcaster (Multi-Interface IP_BOUND_IF + Real Subnet Broadcast)

    private func startUdpBeacon() {
        stopUdpBeacon()
        queue.async { [weak self] in
            guard let self = self else { return }
            let timer = DispatchSource.makeTimerSource(queue: self.queue)
            timer.schedule(deadline: .now(), repeating: 1.0)
            timer.setEventHandler { [weak self] in
                self?.sendBeaconPacketOnQueue()
            }
            timer.resume()
            self.beaconTimer = timer
        }
    }

    private func rebuildBeaconSocketsIfNeeded() -> [LanInterface] {
        for item in udpSendSockets { close(item.fd) }
        udpSendSockets.removeAll()

        let ifaces = Self.activeLanInterfaces()
        var yes: Int32 = 1

        // 1) Interface-bound sockets guarantee broadcasts leave Wi-Fi/Hotspot even when cellular is active
        for iface in ifaces {
            let fd = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
            guard fd >= 0 else { continue }
            setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &yes, socklen_t(MemoryLayout<Int32>.size))
            if iface.index > 0 {
                var ifIdx = iface.index
                setsockopt(fd, IPPROTO_IP, IP_BOUND_IF, &ifIdx, socklen_t(MemoryLayout<UInt32>.size))
            }
            udpSendSockets.append((fd: fd, broadcastIp: iface.broadcastIp))
        }

        // 2) Fallback global socket
        let globalFd = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        if globalFd >= 0 {
            setsockopt(globalFd, SOL_SOCKET, SO_BROADCAST, &yes, socklen_t(MemoryLayout<Int32>.size))
            udpSendSockets.append((fd: globalFd, broadcastIp: "255.255.255.255"))
        }
        return ifaces
    }

    private func sendBeaconPacketOnQueue() {
        let ifaces = rebuildBeaconSocketsIfNeeded()
        guard !udpSendSockets.isEmpty else { return }
        let ip = ifaces.first?.ip ?? "127.0.0.1"
        if localIp != ip {
            DispatchQueue.main.async { self.localIp = ip }
        }
        let snap = beaconSnapshot
        let obj: [String: Any] = [
            "magic": Self.beaconMagic,
            "hostName": snap.hostName,
            "hostIp": ip,
            "port": Int(Self.tcpPort),
            "roomCode": snap.roomCode,
            "mode": snap.modeRaw,
            "playerCount": snap.playerCount,
            "maxPlayers": snap.maxPlayers,
            "isStarted": snap.isStarted
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: obj) else { return }

        for sock in udpSendSockets {
            sendUdpData(fd: sock.fd, data: data, to: sock.broadcastIp)
            if sock.broadcastIp != "255.255.255.255" {
                sendUdpData(fd: sock.fd, data: data, to: "255.255.255.255")
            }
        }
    }

    private func sendUdpData(fd: Int32, data: Data, to ip: String) {
        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = Self.udpPort.bigEndian
        inet_pton(AF_INET, ip, &addr.sin_addr)
        data.withUnsafeBytes { raw in
            guard let ptr = raw.baseAddress else { return }
            withUnsafePointer(to: &addr) { aPtr in
                aPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sPtr in
                    _ = sendto(fd, ptr, data.count, 0, sPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                }
            }
        }
    }

    private func stopUdpBeacon() {
        queue.async { [weak self] in
            guard let self = self else { return }
            self.beaconTimer?.cancel()
            self.beaconTimer = nil
            for item in self.udpSendSockets {
                close(item.fd)
            }
            self.udpSendSockets.removeAll()
        }
    }

    // MARK: - UDP Discovery + Bonjour Browser (Finds BOTH Android & iPhone Hosts)

    func startDiscovery() {
        stopDiscovery()
        roomMap.removeAll()
        discoveredRooms = []
        statusMessage = nil
        discoveryRunning = true
        discoveryGen += 1
        let myGen = discoveryGen

        // Start Bonjour browser too so iOS Local Network permission prompt fires cleanly
        let params = NWParameters.tcp
        params.includePeerToPeer = true
        let browser = NWBrowser(for: .bonjour(type: Self.bonjourType, domain: nil), using: params)
        browser.stateUpdateHandler = { [weak self] state in
            if case .failed(let err) = state {
                DispatchQueue.main.async {
                    self?.statusMessage = "تأكد من تفعيل إذن الشبكة المحلية في الإعدادات (\(err.localizedDescription))"
                }
            }
        }
        browser.start(queue: queue)
        bonjourBrowser = browser

        // Dedicated UDP receive thread avoids blocking the shared TCP/timer dispatch queue
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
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
            var accepted = false
            self.queue.sync {
                if self.discoveryGen == myGen {
                    self.udpRecvSocket = fd
                    accepted = true
                }
            }
            guard accepted else {
                close(fd)
                return
            }

            var buf = [UInt8](repeating: 0, count: 2048)
            while self.discoveryRunning && self.discoveryGen == myGen {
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
                        let senderIp = String(cString: ipBuf)
                        let advertisedIp = (json["hostIp"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                        let ip = Self.isPrivateIPv4(senderIp) ? senderIp : (Self.isPrivateIPv4(advertisedIp) ? advertisedIp : senderIp)
                        if !ip.isEmpty && ip != "0.0.0.0" && ip != "127.0.0.1" {
                            let modeRaw = (json["mode"] as? String) ?? GameMode.teams.rawValue
                            let room = DiscoveredRoom(
                                hostName: Self.sanitizeName(json["hostName"] as? String),
                                hostIp: ip,
                                port: Self.readInt(json["port"], default: Int(Self.tcpPort)),
                                roomCode: (json["roomCode"] as? String) ?? "----",
                                mode: GameMode(rawValue: modeRaw) ?? .teams,
                                playerCount: Self.readInt(json["playerCount"], default: 1),
                                maxPlayers: Self.readInt(json["maxPlayers"], default: 6),
                                isStarted: Self.readBool(json["isStarted"], default: false),
                                lastSeenMs: Int64(Date().timeIntervalSince1970 * 1000)
                            )
                            self.queue.async {
                                self.roomMap[ip] = room
                            }
                        }
                    }
                }
                let now = Int64(Date().timeIntervalSince1970 * 1000)
                self.queue.async {
                    guard self.discoveryGen == myGen else { return }
                    self.roomMap = self.roomMap.filter { now - $0.value.lastSeenMs <= 5500 }
                    let sorted = self.roomMap.values.sorted { $0.lastSeenMs > $1.lastSeenMs }
                    DispatchQueue.main.async { self.discoveredRooms = sorted }
                }
            }
            close(fd)
            self.queue.async {
                if self.udpRecvSocket == fd { self.udpRecvSocket = -1 }
            }
        }
    }

    func stopDiscovery() {
        discoveryRunning = false
        discoveryGen += 1
        bonjourBrowser?.cancel()
        bonjourBrowser = nil
        queue.async { [weak self] in
            guard let self = self else { return }
            if self.udpRecvSocket >= 0 {
                close(self.udpRecvSocket)
                self.udpRecvSocket = -1
            }
        }
    }

    // MARK: - Client Mode (Join Android or iPhone Host by IP with Timeout & Clear Errors)

    func joinRoom(ip: String, port: UInt16 = tcpPort, store: GameStore) {
        stopClient()
        attach(store: store)
        let cleanIp = ip.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanIp.isEmpty else {
            statusMessage = "أدخل عنوان IP الخاص بالمضيف أولاً"
            return
        }

        // Snapshot player values on main thread before entering network callbacks
        let playerIdSnap = store.playerId
        let playerNameSnap = store.playerName
        let rankSnap = store.level
        let blasterIdSnap = store.selectedBlasterId
        let laserHexSnap = store.selectedBlaster.bulletArgB
        let outfitSigSnap = store.myOutfitSigCompact

        isConnecting = true
        isConnectedToHost = false
        statusMessage = "جاري الاتصال بـ \(cleanIp)..."
        clientConnectionGen += 1
        let myGen = clientConnectionGen

        let params = Self.makeLanTcpParameters()
        let endpoint = NWEndpoint.hostPort(
            host: NWEndpoint.Host(cleanIp),
            port: NWEndpoint.Port(rawValue: port) ?? NWEndpoint.Port(rawValue: Self.tcpPort)!
        )
        let conn = NWConnection(to: endpoint, using: params)
        clientConn = conn
        clientBuffer.removeAll()

        // Hard 5.5s timeout so unreachable IPs never hang indefinitely
        let timeoutWork = DispatchWorkItem { [weak self] in
            guard let self = self, self.clientConnectionGen == myGen, !self.isConnectedToHost else { return }
            self.stopClient()
            self.statusMessage = "انتهت مهلة الاتصال بـ \(cleanIp) — تأكد من نفس شبكة Wi-Fi أو نقطة الاتصال وإذن الشبكة المحلية."
        }
        clientConnectTimeout = timeoutWork
        DispatchQueue.main.asyncAfter(deadline: .now() + 5.5, execute: timeoutWork)

        conn.stateUpdateHandler = { [weak self] state in
            guard let self = self, self.clientConnectionGen == myGen else { return }
            switch state {
            case .ready:
                DispatchQueue.main.async {
                    self.clientConnectTimeout?.cancel()
                    self.clientConnectTimeout = nil
                    self.isConnecting = false
                    self.isConnectedToHost = true
                    self.statusMessage = "متصل بالمضيف \(cleanIp)"
                }
                self.sendJSON([
                    "type": "JOIN",
                    "playerId": playerIdSnap,
                    "name": playerNameSnap,
                    "rank": rankSnap,
                    "blasterId": blasterIdSnap,
                    "laserColorHex": laserHexSnap,
                    "outfitSigCompact": outfitSigSnap
                ], on: conn)
                if !outfitSigSnap.isEmpty {
                    self.sendJSON([
                        "type": "OUTFIT_SIG",
                        "sig": outfitSigSnap
                    ], on: conn)
                }
                self.clientReceiveLoop(conn: conn, gen: myGen)
            case .waiting(let err):
                DispatchQueue.main.async {
                    self.statusMessage = "جاري محاولة الوصول لـ \(cleanIp)... (\(err.localizedDescription))"
                }
            case .failed(let err):
                DispatchQueue.main.async {
                    self.clientConnectTimeout?.cancel()
                    self.clientConnectTimeout = nil
                    let wasConnected = self.isConnectedToHost
                    self.stopClient()
                    self.statusMessage = "تعذر الاتصال بـ \(cleanIp) — تأكد من اتصال الجهازين بنفس الشبكة (\(err.localizedDescription))"
                    if wasConnected { self.onDisconnected?() }
                }
            case .cancelled:
                DispatchQueue.main.async {
                    self.isConnecting = false
                    self.isConnectedToHost = false
                }
            default: break
            }
        }
        conn.start(queue: queue)
    }

    private func clientReceiveLoop(conn: NWConnection, gen: Int) {
        conn.receive(minimumIncompleteLength: 1, maximumLength: 16384) { [weak self] data, _, isComplete, err in
            guard let self = self, self.clientConnectionGen == gen else { return }
            if let data = data, !data.isEmpty {
                if self.clientBuffer.count + data.count > Self.maxBufferBytes {
                    self.clientBuffer.removeAll()
                    self.stopClient()
                    DispatchQueue.main.async { self.onDisconnected?() }
                    return
                }
                self.clientBuffer.append(data)
                while let nl = self.clientBuffer.firstIndex(of: 0x0A) {
                    var lineData = self.clientBuffer.subdata(in: 0..<nl)
                    self.clientBuffer.removeSubrange(0...nl)
                    if lineData.last == 0x0D { lineData.removeLast() }
                    if !lineData.isEmpty, lineData.count <= Self.maxLineBytes * 8,
                       let json = try? JSONSerialization.jsonObject(with: lineData) as? [String: Any] {
                        self.handleServerMessage(json)
                    }
                }
            }
            if isComplete || err != nil {
                DispatchQueue.main.async {
                    let wasConnected = self.isConnectedToHost
                    self.isConnecting = false
                    self.isConnectedToHost = false
                    if wasConnected { self.onDisconnected?() }
                }
            } else {
                self.clientReceiveLoop(conn: conn, gen: gen)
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
                self.timeRemainingSec = min(3600, max(0, Self.readInt(json["timeRemainingSec"], default: 180)))
                self.matchActive = Self.readBool(json["matchActive"], default: false)
                if let cfg = json["config"] as? [String: Any] {
                    self.config = MatchConfig(
                        mode: GameMode(rawValue: (cfg["mode"] as? String) ?? "TEAMS") ?? .teams,
                        durationSec: min(1200, max(30, Self.readInt(cfg["durationSec"], default: 180))),
                        maxHp: min(2000, max(50, Self.readInt(cfg["maxHp"], default: 500))),
                        friendlyFire: Self.readBool(cfg["friendlyFire"], default: false),
                        respawnSec: min(30, max(1, Self.readInt(cfg["respawnSec"], default: 4)))
                    )
                }
                if let arr = json["players"] as? [[String: Any]] {
                    self.players = arr.prefix(12).map { o in
                        PlayerState(
                            id: String(((o["id"] as? String) ?? "").prefix(64)),
                            name: Self.sanitizeName(o["name"] as? String),
                            rank: min(9999, max(1, Self.readInt(o["rank"], default: 1))),
                            team: Team(rawValue: (o["team"] as? String) ?? "NONE") ?? .none,
                            hp: min(2000, max(0, Self.readInt(o["hp"], default: 500))),
                            maxHp: min(2000, max(50, Self.readInt(o["maxHp"], default: 500))),
                            score: max(0, Self.readInt(o["score"], default: 0)),
                            eliminations: max(0, Self.readInt(o["eliminations"], default: 0)),
                            deaths: max(0, Self.readInt(o["deaths"], default: 0)),
                            isHost: Self.readBool(o["isHost"], default: false),
                            isEliminated: Self.readBool(o["isEliminated"], default: false),
                            respawnRemainingSec: min(60, max(0, Self.readInt(o["respawnRemainingSec"], default: 0))),
                            isFlashed: Self.readBool(o["isFlashed"], default: false),
                            blasterId: Self.sanitizeBlasterId(o["blasterId"] as? String),
                            laserColorHex: Self.readInt64(o["laserColorHex"], default: Int64(bitPattern: 0xFFFFD166)),
                            slotNumber: min(12, max(1, Self.readInt(o["slotNumber"], default: 1))),
                            outfitSigCompact: (o["outfitSigCompact"] as? String) ?? "",
                            poseX: Self.readFloat(o["poseX"], default: 0),
                            poseY: Self.readFloat(o["poseY"], default: 0),
                            poseZ: Self.readFloat(o["poseZ"], default: 0),
                            headingDeg: Self.readFloat(o["headingDeg"], default: 0),
                            trackingModeName: (o["trackingModeName"] as? String) ?? "ARKIT_360"
                        )
                    }
                }
            case "MATCH_START":
                self.onMatchStart?(Self.readInt(json["countdownSec"], default: 3))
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
        queue.async { [weak self] in
            self?.sendJSON(obj, on: conn)
        }
    }

    func stopClient() {
        clientConnectTimeout?.cancel()
        clientConnectTimeout = nil
        clientConnectionGen += 1
        clientConn?.cancel()
        clientConn = nil
        clientBuffer.removeAll()
        isConnecting = false
        isConnectedToHost = false
    }

    func stopHost() {
        matchTimer?.cancel()
        matchTimer = nil
        stopUdpBeacon()
        tcpListener?.cancel()
        tcpListener = nil
        queue.async { [weak self] in
            guard let self = self else { return }
            for c in self.hostClients.values { c.conn.cancel() }
            self.hostClients.removeAll()
        }
        isHosting = false
    }

    func stopAll() {
        stopDiscovery()
        stopHost()
        stopClient()
    }
}

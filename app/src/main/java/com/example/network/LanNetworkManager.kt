package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.data.DiscoveredRoom
import com.example.data.GameMode
import com.example.data.LightWarsCatalog
import com.example.data.MatchConfig
import com.example.data.PlayerState
import com.example.data.PowerUpType
import com.example.data.Team
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Zero-cost Local LAN Multiplayer Server & Client.
 * Runs directly on the host device (e.g., Honor MagicPad 2) over local Wi-Fi or Hotspot.
 * Matches Light Wars AR's 4-letter Room Code, 4-player Free-For-All, and 6-player 3v3 Teams (Alpha vs Bravo).
 */
class LanNetworkManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: Listener
) {
    companion object {
        const val TCP_PORT = 45455
        const val UDP_PORT = 45456
        private const val BEACON_MAGIC = "LIGHT_WARS_EXACT_LAN_V2"
        const val MAX_LINE_LENGTH = 4096
        private const val MIN_SHOT_INTERVAL_MS = 50L
        private const val MIN_POWERUP_INTERVAL_MS = 1000L

        fun sanitizePlayerName(raw: String): String {
            return raw.replace(Regex("[\\n\\r\\t<>]"), "").trim().ifEmpty { "مقاتل" }.take(16)
        }

        fun sanitizeBlasterId(raw: String): String {
            return if (raw in LightWarsCatalog.validBlasterIds) raw else "viper"
        }

        fun readBoundedLine(reader: BufferedReader, maxLen: Int = MAX_LINE_LENGTH): String? {
            val sb = StringBuilder()
            while (true) {
                val ch = reader.read()
                if (ch == -1) {
                    return if (sb.isEmpty()) null else sb.toString()
                }
                if (ch == '\n'.code) {
                    if (sb.isNotEmpty() && sb[sb.length - 1] == '\r') {
                        sb.deleteCharAt(sb.length - 1)
                    }
                    return sb.toString()
                }
                if (sb.length >= maxLen) {
                    throw IllegalArgumentException("Socket line exceeded $maxLen bytes")
                }
                sb.append(ch.toChar())
            }
        }
    }

    interface Listener {
        fun onRoomsUpdated(rooms: List<DiscoveredRoom>)
        fun onClientConnectedToHost(hostIp: String)
        fun onClientConnectionFailed(reasonAr: String)
        fun onClientDisconnected()
        fun onServerStateReceived(
            players: List<PlayerState>,
            config: MatchConfig,
            timeRemainingSec: Int,
            matchActive: Boolean,
            roomCode: String,
            hostName: String
        )
        fun onCombatEventReceived(event: JSONObject)
        fun onMatchStartedFromHost(countdownSec: Int)
        fun onMatchEndedFromHost(winnerLabelAr: String)
        fun onHostReceiveClientJoin(clientId: String, name: String, rank: Int, blasterId: String, laserColorHex: Long)
        fun onHostReceiveClientLeave(clientId: String)
        fun onHostReceiveClientShot(
            shooterId: String,
            targetId: String?,
            damage: Int,
            colorHex: Long,
            coverClear: Boolean = true,
            sightLocked: Boolean = true,
            visibilityScore: Float = 1f
        )
        fun onHostReceiveClientPowerUp(senderId: String, powerUp: PowerUpType)
        fun onHostReceiveClientTeamToggle(clientId: String)
        fun onHostReceiveClientLoadoutUpdate(clientId: String, blasterId: String, laserColorHex: Long)
        fun onHostReceiveClientPose(clientId: String, x: Float, y: Float, z: Float, headingDeg: Float, trackingModeName: String) {}
        fun onHostReceiveClientOutfitSig(clientId: String, outfitSigCompact: String) {}
        fun onHostIpUpdated(ip: String) {}
    }

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var beaconJob: Job? = null
    private var discoveryJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientReaderJob: Job? = null
    private var clientWriter: BufferedWriter? = null
    private var discoverySocket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var nsdRegListener: NsdManager.RegistrationListener? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null

    private val clientHandlers = ConcurrentHashMap<String, ClientConnection>()
    private val discoveredMap = ConcurrentHashMap<String, DiscoveredRoom>()
    private val clientSessionGen = AtomicLong(0L)

    @Volatile
    private var isHostRunning = false

    @Volatile
    private var lastReportedHostIp: String = ""

    @Volatile
    private var currentBeaconInfo = BeaconInfo(
        hostName = "HOST",
        roomCode = "LWRS",
        mode = GameMode.TEAMS,
        playerCount = 1,
        maxPlayers = 6,
        isStarted = false
    )

    data class BeaconInfo(
        val hostName: String,
        val roomCode: String,
        val mode: GameMode,
        val playerCount: Int,
        val maxPlayers: Int,
        val isStarted: Boolean
    )

    private class ClientConnection(
        val socket: Socket,
        val writer: BufferedWriter,
        @Volatile var playerId: String? = null,
        @Volatile var lastShotAtMs: Long = 0L,
        @Volatile var lastPowerUpAtMs: Long = 0L
    ) {
        @Synchronized
        fun sendLine(json: String): Boolean {
            return try {
                writer.write(json)
                writer.newLine()
                writer.flush()
                true
            } catch (_: Exception) {
                false
            }
        }

        fun close() {
            try {
                socket.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun isVirtualOrCellularInterface(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("lo") ||
            lower.startsWith("tun") ||
            lower.startsWith("tap") ||
            lower.startsWith("ppp") ||
            lower.startsWith("rmnet") ||
            lower.startsWith("ccmni") ||
            lower.startsWith("pdp") ||
            lower.startsWith("dummy") ||
            lower.startsWith("v4-") ||
            lower.startsWith("epdg") ||
            lower.startsWith("p2p") ||
            lower.contains("p2p-") ||
            lower.startsWith("aware") ||
            lower.startsWith("clat") ||
            lower.startsWith("rndis") ||
            lower.startsWith("ncm") ||
            lower.startsWith("usb")
    }

    private fun isPrivateIPv4(ip: String): Boolean {
        val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return parts[0] == 10 ||
            (parts[0] == 172 && parts[1] in 16..31) ||
            (parts[0] == 192 && parts[1] == 168)
    }

    private fun getActiveLanBroadcastAddresses(): Set<InetAddress> {
        val targets = linkedSetOf<InetAddress>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || isVirtualOrCellularInterface(iface.name)) continue
                for (ifa in iface.interfaceAddresses) {
                    val addr = ifa.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        ifa.broadcast?.let { targets.add(it) }
                        val host = addr.hostAddress ?: continue
                        val parts = host.split(".")
                        if (parts.size == 4) {
                            runCatching { targets.add(InetAddress.getByName("${parts[0]}.${parts[1]}.${parts[2]}.255")) }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        runCatching { targets.add(InetAddress.getByName("255.255.255.255")) }
        return targets
    }

    private fun getCandidateLanIPv4s(): List<Pair<String, Int>> {
        val candidates = mutableListOf<Pair<String, Int>>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || isVirtualOrCellularInterface(iface.name)) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("169.254.") || ip == "0.0.0.0") continue
                        val ifacePenalty = if (isPrivateIPv4(ip)) 0 else 100
                        val priority = ifacePenalty + when {
                            iface.name.equals("wlan0", true) -> 1
                            iface.name.contains("swlan", true) || iface.name.startsWith("ap", true) || iface.name.contains("softap", true) -> 2
                            iface.name.contains("wlan", true) -> 3
                            ip.startsWith("192.168.") -> 4
                            ip.startsWith("172.20.10.") -> 5
                            ip.startsWith("10.") -> 6
                            ip.startsWith("172.") -> 7
                            else -> 8
                        }
                        candidates.add(ip to priority)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return candidates.sortedBy { it.second }
    }

    fun getLocalIpAddress(): String {
        return getCandidateLanIPv4s().firstOrNull()?.first ?: "127.0.0.1"
    }

    /** Generates a 4-letter match Room Code (matching Light Wars AR). */
    fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ"
        return buildString {
            repeat(4) { append(alphabet.random()) }
        }
    }

    fun updateBeaconInfo(info: BeaconInfo) {
        currentBeaconInfo = info
    }

    fun startHostServer(initialBeacon: BeaconInfo): Result<String> {
        stopAll()
        return try {
            val localIp = getLocalIpAddress()
            lastReportedHostIp = localIp
            currentBeaconInfo = initialBeacon
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(TCP_PORT), 32)
            serverSocket = srv
            isHostRunning = true
            registerNsdService(initialBeacon)

            acceptJob = scope.launch(Dispatchers.IO) {
                while (isActive && isHostRunning) {
                    try {
                        val incoming = srv.accept()
                        incoming.tcpNoDelay = true
                        handleIncomingClient(incoming)
                    } catch (_: Exception) {
                        if (!isHostRunning) break
                    }
                }
            }

            beaconJob = scope.launch(Dispatchers.IO) {
                var socket: DatagramSocket? = null
                try {
                    socket = DatagramSocket().apply { broadcast = true }
                    while (isActive && isHostRunning) {
                        val info = currentBeaconInfo
                        val currentIp = getLocalIpAddress()
                        if (currentIp != lastReportedHostIp && currentIp != "127.0.0.1") {
                            lastReportedHostIp = currentIp
                            scope.launch(Dispatchers.Main) {
                                listener.onHostIpUpdated(currentIp)
                            }
                        }
                        val payload = JSONObject().apply {
                            put("magic", BEACON_MAGIC)
                            put("hostName", info.hostName)
                            put("hostIp", currentIp)
                            put("port", TCP_PORT)
                            put("roomCode", info.roomCode)
                            put("mode", info.mode.name)
                            put("playerCount", info.playerCount)
                            put("maxPlayers", info.maxPlayers)
                            put("isStarted", info.isStarted)
                        }.toString().toByteArray(Charsets.UTF_8)

                        for (bcast in getActiveLanBroadcastAddresses()) {
                            try {
                                socket.send(DatagramPacket(payload, payload.size, bcast, UDP_PORT))
                            } catch (_: Exception) {
                            }
                        }
                        delay(1000)
                    }
                } catch (_: Exception) {
                } finally {
                    socket?.close()
                }
            }

            Result.success(localIp)
        } catch (e: Exception) {
            stopAll()
            Result.failure(e)
        }
    }

    private fun handleIncomingClient(socket: Socket) {
        scope.launch(Dispatchers.IO) {
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val conn = ClientConnection(socket, writer)
            val tempKey = "${socket.inetAddress.hostAddress}:${socket.port}"
            clientHandlers[tempKey] = conn

            try {
                while (isActive && isHostRunning) {
                    val line = readBoundedLine(reader) ?: break
                    if (line.isBlank()) continue
                    val json = JSONObject(line)
                    when (json.optString("type")) {
                        "JOIN" -> {
                            val id = json.optString("playerId").trim().take(64)
                            if (id.isNotBlank()) {
                                val info = currentBeaconInfo
                                val isReconnect = clientHandlers.containsKey(id)
                                if (!isReconnect && info.playerCount >= info.maxPlayers) {
                                    conn.sendLine(JSONObject().apply {
                                        put("type", "ERROR")
                                        put("message", "الغرفة ممتلئة (${info.maxPlayers}/${info.maxPlayers})")
                                    }.toString())
                                    break
                                }
                                // استبدال أي اتصال قديم لنفس اللاعب لمنع التكرار أو خربطة الترقيم
                                val previous = clientHandlers.remove(id)
                                if (previous != null && previous !== conn) {
                                    previous.playerId = null
                                    previous.close()
                                }
                                conn.playerId = id
                                clientHandlers.remove(tempKey)
                                clientHandlers[id] = conn
                                val cleanName = sanitizePlayerName(json.optString("name", "مقاتل"))
                                val cleanRank = json.optInt("rank", 1).coerceIn(1, 9999)
                                val cleanBlaster = sanitizeBlasterId(json.optString("blasterId", "viper"))
                                val cleanColor = json.optLong("laserColorHex", 0xFFFF2A6D)
                                val joinSig = json.optString("outfitSigCompact", "").trim().take(512)
                                scope.launch(Dispatchers.Main) {
                                    listener.onHostReceiveClientJoin(
                                        clientId = id,
                                        name = cleanName,
                                        rank = cleanRank,
                                        blasterId = cleanBlaster,
                                        laserColorHex = cleanColor
                                    )
                                    if (joinSig.isNotBlank()) {
                                        listener.onHostReceiveClientOutfitSig(id, joinSig)
                                    }
                                }
                            }
                        }
                        "SHOT" -> {
                            val id = conn.playerId ?: continue
                            val now = System.currentTimeMillis()
                            if (now - conn.lastShotAtMs < MIN_SHOT_INTERVAL_MS) continue
                            conn.lastShotAtMs = now
                            val targetId = json.optString("targetId").trim().take(64).takeIf { it.isNotBlank() }
                            val damage = json.optInt("damage", 20).coerceIn(5, 360)
                            val colorHex = json.optLong("colorHex", 0xFF00F0FF)
                            val coverClear = json.optBoolean("coverClear", false)
                            val sightLocked = json.optBoolean("sightLocked", false)
                            val rawVis = json.optDouble("visibilityScore", 0.0).toFloat()
                            val visibilityScore = if (rawVis.isFinite()) rawVis.coerceIn(0f, 1f) else 0f
                            scope.launch(Dispatchers.Main) {
                                listener.onHostReceiveClientShot(
                                    shooterId = id,
                                    targetId = targetId,
                                    damage = damage,
                                    colorHex = colorHex,
                                    coverClear = coverClear,
                                    sightLocked = sightLocked,
                                    visibilityScore = visibilityScore
                                )
                            }
                        }
                        "POWERUP" -> {
                            val id = conn.playerId ?: continue
                            val now = System.currentTimeMillis()
                            if (now - conn.lastPowerUpAtMs < MIN_POWERUP_INTERVAL_MS) continue
                            conn.lastPowerUpAtMs = now
                            val powerUp = PowerUpType.entries.find { it.name == json.optString("powerUp") }
                            if (powerUp != null) {
                                scope.launch(Dispatchers.Main) {
                                    listener.onHostReceiveClientPowerUp(id, powerUp)
                                }
                            }
                        }
                        "TEAM_TOGGLE" -> {
                            val id = conn.playerId ?: continue
                            scope.launch(Dispatchers.Main) {
                                listener.onHostReceiveClientTeamToggle(id)
                            }
                        }
                        "LOADOUT" -> {
                            val id = conn.playerId ?: continue
                            val cleanBlaster = sanitizeBlasterId(json.optString("blasterId", "viper"))
                            val cleanColor = json.optLong("laserColorHex", 0xFF00F0FF)
                            scope.launch(Dispatchers.Main) {
                                listener.onHostReceiveClientLoadoutUpdate(
                                    id,
                                    cleanBlaster,
                                    cleanColor
                                )
                            }
                        }
                        "POSE" -> {
                            val id = conn.playerId ?: continue
                            val pxRaw = json.optDouble("x", 0.0).toFloat()
                            val pyRaw = json.optDouble("y", 0.0).toFloat()
                            val pzRaw = json.optDouble("z", 0.0).toFloat()
                            val hdgRaw = json.optDouble("headingDeg", 0.0).toFloat()
                            val px = if (pxRaw.isFinite()) pxRaw.coerceIn(-50f, 50f) else 0f
                            val py = if (pyRaw.isFinite()) pyRaw.coerceIn(-50f, 50f) else 0f
                            val pz = if (pzRaw.isFinite()) pzRaw.coerceIn(-50f, 50f) else 0f
                            val hdg = if (hdgRaw.isFinite()) ((hdgRaw % 360f) + 360f) % 360f else 0f
                            val mode = json.optString("trackingMode", "").take(32)
                            scope.launch(Dispatchers.Main) {
                                listener.onHostReceiveClientPose(id, px, py, pz, hdg, mode)
                            }
                        }
                        "OUTFIT_SIG" -> {
                            val id = conn.playerId ?: continue
                            val sig = json.optString("sig", "").take(512)
                            if (sig.isNotBlank()) {
                                scope.launch(Dispatchers.Main) {
                                    listener.onHostReceiveClientOutfitSig(id, sig)
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                val disconnectedId = conn.playerId
                clientHandlers.remove(tempKey, conn)
                if (disconnectedId != null) {
                    val removed = clientHandlers.remove(disconnectedId, conn)
                    if (removed) {
                        scope.launch(Dispatchers.Main) {
                            listener.onHostReceiveClientLeave(disconnectedId)
                        }
                    }
                }
                conn.close()
            }
        }
    }

    fun broadcastStateSnapshot(
        players: List<PlayerState>,
        config: MatchConfig,
        timeRemainingSec: Int,
        matchActive: Boolean,
        roomCode: String,
        hostName: String
    ) {
        if (!isHostRunning || clientHandlers.isEmpty()) return
        val json = JSONObject().apply {
            put("type", "STATE")
            put("roomCode", roomCode)
            put("hostName", hostName)
            put("timeRemainingSec", timeRemainingSec)
            put("matchActive", matchActive)
            put("config", JSONObject().apply {
                put("mode", config.mode.name)
                put("durationSec", config.durationSec)
                put("maxHp", config.maxHp)
                put("friendlyFire", config.friendlyFire)
                put("respawnSec", config.respawnSec)
            })
            val arr = JSONArray()
            players.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("rank", p.rank)
                    put("team", p.team.name)
                    put("hp", p.hp)
                    put("maxHp", p.maxHp)
                    put("score", p.score)
                    put("eliminations", p.eliminations)
                    put("deaths", p.deaths)
                    put("isHost", p.isHost)
                    put("isEliminated", p.isEliminated)
                    put("respawnRemainingSec", p.respawnRemainingSec)
                    put("isFlashed", p.isFlashed)
                    put("blasterId", p.blasterId)
                    put("laserColorHex", p.laserColorHex)
                    put("slotNumber", p.slotNumber)
                    put("outfitSigCompact", p.outfitSigCompact)
                    put("poseX", p.poseX.toDouble())
                    put("poseY", p.poseY.toDouble())
                    put("poseZ", p.poseZ.toDouble())
                    put("headingDeg", p.headingDeg.toDouble())
                    put("trackingModeName", p.trackingModeName)
                })
            }
            put("players", arr)
        }.toString()

        scope.launch(Dispatchers.IO) {
            val failed = mutableListOf<Pair<String, ClientConnection>>()
            clientHandlers.forEach { (key, conn) ->
                if (!conn.sendLine(json)) failed.add(key to conn)
            }
            failed.forEach { (key, conn) ->
                if (clientHandlers.remove(key, conn)) conn.close()
            }
        }
    }

    fun broadcastMatchStart(countdownSec: Int) {
        broadcastRaw(JSONObject().apply {
            put("type", "MATCH_START")
            put("countdownSec", countdownSec)
        }.toString())
    }

    fun broadcastMatchEnd(winnerLabelAr: String) {
        broadcastRaw(JSONObject().apply {
            put("type", "MATCH_END")
            put("winnerLabelAr", winnerLabelAr)
        }.toString())
    }

    fun broadcastCombatEvent(event: JSONObject) {
        broadcastRaw(event.toString())
    }

    private fun broadcastRaw(payload: String) {
        if (!isHostRunning || clientHandlers.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            clientHandlers.values.forEach { it.sendLine(payload) }
        }
    }

    // ========================== CLIENT ==========================

    fun startRoomDiscovery() {
        stopDiscovery()
        acquireMulticastLock()
        discoveredMap.clear()
        startNsdDiscovery()
        discoveryJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(UDP_PORT))
                    soTimeout = 1000
                }
                discoverySocket = socket
                val buffer = ByteArray(2048)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val json = JSONObject(text)
                        if (json.optString("magic") == BEACON_MAGIC) {
                            val senderIp = packet.address.hostAddress.orEmpty()
                            val advertisedIp = json.optString("hostIp").trim()
                            val ip = when {
                                isPrivateIPv4(senderIp) -> senderIp
                                isPrivateIPv4(advertisedIp) -> advertisedIp
                                senderIp.isNotBlank() && senderIp != "0.0.0.0" && senderIp != "127.0.0.1" -> senderIp
                                advertisedIp.isNotBlank() -> advertisedIp
                                else -> continue
                            }
                            val room = DiscoveredRoom(
                                hostName = sanitizePlayerName(json.optString("hostName", "HOST")),
                                hostIp = ip,
                                port = json.optInt("port", TCP_PORT),
                                roomCode = json.optString("roomCode", "----"),
                                mode = GameMode.entries.find { it.name == json.optString("mode") } ?: GameMode.TEAMS,
                                playerCount = json.optInt("playerCount", 1),
                                maxPlayers = json.optInt("maxPlayers", 6),
                                isStarted = json.optBoolean("isStarted", false),
                                lastSeenMs = System.currentTimeMillis()
                            )
                            discoveredMap[ip] = room
                            emitFreshRooms()
                        }
                    } catch (_: SocketTimeoutException) {
                        emitFreshRooms()
                    } catch (_: Exception) {
                        if (!isActive) break
                    }
                }
            } catch (_: Exception) {
            } finally {
                socket?.close()
                if (discoverySocket === socket) discoverySocket = null
                releaseMulticastLock()
            }
        }
    }

    private fun emitFreshRooms() {
        val now = System.currentTimeMillis()
        discoveredMap.entries.removeIf { now - it.value.lastSeenMs > 8000L }
        val sorted = discoveredMap.values.sortedByDescending { it.lastSeenMs }
        scope.launch(Dispatchers.Main) {
            listener.onRoomsUpdated(sorted)
        }
    }

    fun stopDiscovery() {
        stopNsdDiscovery()
        discoveryJob?.cancel()
        discoveryJob = null
        try {
            discoverySocket?.close()
        } catch (_: Exception) {
        }
        discoverySocket = null
        releaseMulticastLock()
    }

    private fun connectTcpSocketRobustly(cleanIp: String, port: Int): Socket {
        // Loopback (e.g. automated tests or same-device check): connect directly with no extra Wi-Fi detour
        if (cleanIp == "127.0.0.1" || cleanIp == "localhost") {
            val s = Socket()
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(cleanIp, port), 2500)
            return s
        }

        val targetAddr = InetAddress.getByName(cleanIp)
        val ipParts = cleanIp.split(".")
        val subnetPrefix = if (ipParts.size == 4) "${ipParts[0]}.${ipParts[1]}.${ipParts[2]}." else null
        var lastError: Exception? = null

        for (attempt in 0..1) {
            // 1) If phone is connected to Wi-Fi AND Mobile Data is ON, ConnectivityManager may route default sockets
            // over cellular when Wi-Fi has no internet! Explicitly bind socket via active Wi-Fi Network(s).
            try {
                val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val wifiNetworks = cm?.allNetworks.orEmpty().filter { net ->
                    val caps = cm?.getNetworkCapabilities(net)
                    caps != null &&
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                }
                for (net in wifiNetworks) {
                    var sock: Socket? = null
                    try {
                        sock = net.socketFactory.createSocket()
                        sock.tcpNoDelay = true
                        sock.connect(InetSocketAddress(targetAddr, port), 2200)
                        return sock
                    } catch (e: Exception) {
                        lastError = e
                        runCatching { sock?.close() }
                    }
                }
            } catch (_: Throwable) {
            }

            // 2) If this Android device itself is acting as the Hotspot AP (ap0 / swlan0) and connecting to a client
            // Host on that AP subnet, bind socket directly to our matching local LAN interface IP to bypass cellular!
            if (subnetPrefix != null) {
                for ((localIp, _) in getCandidateLanIPv4s()) {
                    if (localIp.startsWith(subnetPrefix) && localIp != cleanIp) {
                        var sock: Socket? = null
                        try {
                            sock = Socket()
                            sock.tcpNoDelay = true
                            sock.bind(InetSocketAddress(InetAddress.getByName(localIp), 0))
                            sock.connect(InetSocketAddress(targetAddr, port), 2200)
                            return sock
                        } catch (e: Exception) {
                            lastError = e
                            runCatching { sock?.close() }
                        }
                    }
                }
            }

            // 3) Standard socket fallback (Ethernet, USB tether, or OS routing)
            var fallbackSock: Socket? = null
            try {
                fallbackSock = Socket()
                fallbackSock.tcpNoDelay = true
                fallbackSock.connect(InetSocketAddress(targetAddr, port), 2600)
                return fallbackSock
            } catch (e: Exception) {
                lastError = e
                runCatching { fallbackSock?.close() }
            }

            if (attempt == 0) {
                Thread.sleep(280)
            }
        }
        throw (lastError ?: Exception("Connection failed to $cleanIp:$port"))
    }

    private fun normalizeIpInput(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫', '،' -> sb.append('.')
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    fun joinRoomByIp(
        ip: String,
        port: Int = TCP_PORT,
        playerId: String,
        playerName: String,
        rank: Int,
        blasterId: String,
        laserColorHex: Long
    ) {
        stopClient()
        val cleanIp = normalizeIpInput(ip)
        if (cleanIp.isEmpty()) {
            listener.onClientConnectionFailed("أدخل عنوان IP الخاص بالمضيف أولاً.")
            return
        }

        val myGen = clientSessionGen.incrementAndGet()
        clientReaderJob = scope.launch(Dispatchers.IO) {
            var didConnect = false
            var emittedFailure = false
            try {
                val socket = connectTcpSocketRobustly(cleanIp, port)
                if (!isActive || clientSessionGen.get() != myGen) {
                    runCatching { socket.close() }
                    return@launch
                }
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                clientWriter = writer

                // Send JOIN synchronously and flush before waiting for STATE frames
                val joinPacket = JSONObject().apply {
                    put("type", "JOIN")
                    put("playerId", playerId)
                    put("name", playerName)
                    put("rank", rank)
                    put("blasterId", blasterId)
                    put("laserColorHex", laserColorHex)
                }.toString()
                synchronized(writer) {
                    writer.write(joinPacket)
                    writer.newLine()
                    writer.flush()
                }

                didConnect = true
                scope.launch(Dispatchers.Main) {
                    if (clientSessionGen.get() == myGen) {
                        listener.onClientConnectedToHost(cleanIp)
                    }
                }

                while (isActive && clientSessionGen.get() == myGen) {
                    val line = readBoundedLine(reader, MAX_LINE_LENGTH * 8) ?: break
                    if (line.isBlank()) continue
                    val json = JSONObject(line)
                    when (json.optString("type")) {
                        "ERROR" -> {
                            val msg = json.optString("message", "الغرفة ممتلئة")
                            emittedFailure = true
                            scope.launch(Dispatchers.Main) { listener.onClientConnectionFailed(msg) }
                            break
                        }
                        "STATE" -> parseAndDispatchState(json)
                        "MATCH_START" -> {
                            val cd = json.optInt("countdownSec", 3)
                            scope.launch(Dispatchers.Main) { listener.onMatchStartedFromHost(cd) }
                        }
                        "MATCH_END" -> {
                            val win = json.optString("winnerLabelAr", "MATCH OVER")
                            scope.launch(Dispatchers.Main) { listener.onMatchEndedFromHost(win) }
                        }
                        "EVENT" -> {
                            scope.launch(Dispatchers.Main) { listener.onCombatEventReceived(json) }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                if (clientSessionGen.get() == myGen) {
                    emittedFailure = true
                    scope.launch(Dispatchers.Main) {
                        listener.onClientConnectionFailed("تعذر الاتصال بـ $cleanIp — تأكد من الاتصال بنفس الواي فاي أو نقطة الاتصال.")
                    }
                }
            } finally {
                if (clientSessionGen.get() == myGen) {
                    stopClient()
                    if (didConnect && !emittedFailure) {
                        scope.launch(Dispatchers.Main) {
                            listener.onClientDisconnected()
                        }
                    }
                }
            }
        }
    }

    private fun parseAndDispatchState(json: JSONObject) {
        val roomCode = json.optString("roomCode", "----").take(8)
        val hostName = sanitizePlayerName(json.optString("hostName", "HOST"))
        val timeRem = json.optInt("timeRemainingSec", 180).coerceIn(0, 3600)
        val matchActive = json.optBoolean("matchActive", false)
        val cfgObj = json.optJSONObject("config")
        val config = if (cfgObj != null) {
            MatchConfig(
                mode = GameMode.entries.find { it.name == cfgObj.optString("mode") } ?: GameMode.TEAMS,
                durationSec = cfgObj.optInt("durationSec", 180).coerceIn(30, 1200),
                maxHp = cfgObj.optInt("maxHp", 100).coerceIn(50, 2000),
                friendlyFire = cfgObj.optBoolean("friendlyFire", false),
                respawnSec = cfgObj.optInt("respawnSec", 4).coerceIn(1, 30)
            )
        } else MatchConfig()

        val playersList = mutableListOf<PlayerState>()
        val arr = json.optJSONArray("players") ?: JSONArray()
        for (i in 0 until arr.length().coerceAtMost(12)) {
            val o = arr.getJSONObject(i)
            playersList.add(
                PlayerState(
                    id = o.optString("id").take(64),
                    name = sanitizePlayerName(o.optString("name", "مقاتل")),
                    rank = o.optInt("rank", 1).coerceIn(1, 9999),
                    team = Team.entries.find { it.name == o.optString("team") } ?: Team.NONE,
                    hp = o.optInt("hp", 100).coerceIn(0, 2000),
                    maxHp = o.optInt("maxHp", 100).coerceIn(50, 2000),
                    score = o.optInt("score", 0).coerceAtLeast(0),
                    eliminations = o.optInt("eliminations", 0).coerceAtLeast(0),
                    deaths = o.optInt("deaths", 0).coerceAtLeast(0),
                    isHost = o.optBoolean("isHost", false),
                    isEliminated = o.optBoolean("isEliminated", false),
                    respawnRemainingSec = o.optInt("respawnRemainingSec", 0).coerceIn(0, 60),
                    isFlashed = o.optBoolean("isFlashed", false),
                    blasterId = sanitizeBlasterId(o.optString("blasterId", "viper")),
                    laserColorHex = o.optLong("laserColorHex", 0xFF00F0FF),
                    slotNumber = o.optInt("slotNumber", i + 1).coerceIn(1, 12),
                    outfitSigCompact = o.optString("outfitSigCompact", "").take(512),
                    poseX = o.optDouble("poseX", 0.0).toFloat(),
                    poseY = o.optDouble("poseY", 0.0).toFloat(),
                    poseZ = o.optDouble("poseZ", 0.0).toFloat(),
                    headingDeg = o.optDouble("headingDeg", 0.0).toFloat(),
                    trackingModeName = o.optString("trackingModeName", "").take(32)
                )
            )
        }

        scope.launch(Dispatchers.Main) {
            listener.onServerStateReceived(playersList, config, timeRem, matchActive, roomCode, hostName)
        }
    }

    fun sendShotToHost(
        targetId: String?,
        damage: Int,
        colorHex: Long,
        coverClear: Boolean,
        sightLocked: Boolean,
        visibilityScore: Float
    ) {
        sendClientPacket(JSONObject().apply {
            put("type", "SHOT")
            targetId?.let { put("targetId", it) }
            put("damage", damage)
            put("colorHex", colorHex)
            put("coverClear", coverClear)
            put("sightLocked", sightLocked)
            put("visibilityScore", visibilityScore.toDouble())
        })
    }

    fun sendPowerUpToHost(powerUp: PowerUpType) {
        sendClientPacket(JSONObject().apply {
            put("type", "POWERUP")
            put("powerUp", powerUp.name)
        })
    }

    fun sendTeamToggleToHost() {
        sendClientPacket(JSONObject().apply { put("type", "TEAM_TOGGLE") })
    }

    fun sendLoadoutToHost(blasterId: String, colorHex: Long) {
        sendClientPacket(JSONObject().apply {
            put("type", "LOADOUT")
            put("blasterId", blasterId)
            put("laserColorHex", colorHex)
        })
    }

    fun sendPoseToHost(x: Float, y: Float, z: Float, headingDeg: Float, trackingModeName: String) {
        sendClientPacket(JSONObject().apply {
            put("type", "POSE")
            put("x", x.toDouble())
            put("y", y.toDouble())
            put("z", z.toDouble())
            put("headingDeg", headingDeg.toDouble())
            put("trackingMode", trackingModeName)
        })
    }

    fun sendOutfitSigToHost(sigCompact: String) {
        if (sigCompact.isBlank()) return
        sendClientPacket(JSONObject().apply {
            put("type", "OUTFIT_SIG")
            put("sig", sigCompact)
        })
    }

    private fun sendClientPacket(json: JSONObject) {
        val w = clientWriter ?: return
        scope.launch(Dispatchers.IO) {
            try {
                synchronized(w) {
                    w.write(json.toString())
                    w.newLine()
                    w.flush()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun acquireMulticastLock() {
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (multicastLock == null) {
                multicastLock = wm?.createMulticastLock("LightWarsExactLock")?.apply {
                    setReferenceCounted(true)
                }
            }
            if (multicastLock?.isHeld == false) multicastLock?.acquire()
        } catch (_: Exception) {
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Exception) {
        }
    }

    private fun registerNsdService(info: BeaconInfo) {
        unregisterNsdService()
        try {
            val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "LP_${info.roomCode}_${info.hostName.take(10)}"
                serviceType = "_laserpulse._tcp."
                port = TCP_PORT
                setAttribute("roomCode", info.roomCode)
                setAttribute("hostName", info.hostName)
                setAttribute("mode", info.mode.name)
                setAttribute("maxPlayers", info.maxPlayers.toString())
            }
            val reg = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {}
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            }
            nsdRegListener = reg
            nsd.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, reg)
        } catch (_: Throwable) {
        }
    }

    private fun unregisterNsdService() {
        val reg = nsdRegListener ?: return
        nsdRegListener = null
        try {
            val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            nsd?.unregisterService(reg)
        } catch (_: Throwable) {
        }
    }

    private fun startNsdDiscovery() {
        stopNsdDiscovery()
        try {
            val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            val disc = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    if (!service.serviceType.contains("_laserpulse._tcp")) return
                    try {
                        @Suppress("DEPRECATION")
                        nsd.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val hostIp = resolved.host?.hostAddress ?: return
                                if (!isPrivateIPv4(hostIp) && hostIp != "127.0.0.1") return
                                val attrs = resolved.attributes
                                fun attrStr(key: String): String? =
                                    attrs[key]?.let { runCatching { String(it, Charsets.UTF_8) }.getOrNull() }
                                val roomCode = attrStr("roomCode") ?: resolved.serviceName.substringAfter("LP_", "----").take(4)
                                val hostName = sanitizePlayerName(attrStr("hostName") ?: resolved.serviceName)
                                val mode = GameMode.entries.find { it.name == attrStr("mode") } ?: GameMode.TEAMS
                                val maxPlayers = attrStr("maxPlayers")?.toIntOrNull() ?: mode.maxPlayers
                                val existing = discoveredMap[hostIp]
                                if (existing == null) {
                                    discoveredMap[hostIp] = DiscoveredRoom(
                                        hostName = hostName,
                                        hostIp = hostIp,
                                        port = resolved.port.takeIf { it > 0 } ?: TCP_PORT,
                                        roomCode = roomCode,
                                        mode = mode,
                                        playerCount = 1,
                                        maxPlayers = maxPlayers,
                                        isStarted = false,
                                        lastSeenMs = System.currentTimeMillis()
                                    )
                                    emitFreshRooms()
                                }
                            }
                        })
                    } catch (_: Throwable) {
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    runCatching { nsd.stopServiceDiscovery(this) }
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            nsdDiscoveryListener = disc
            nsd.discoverServices("_laserpulse._tcp.", NsdManager.PROTOCOL_DNS_SD, disc)
        } catch (_: Throwable) {
        }
    }

    private fun stopNsdDiscovery() {
        val disc = nsdDiscoveryListener ?: return
        nsdDiscoveryListener = null
        try {
            val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            nsd?.stopServiceDiscovery(disc)
        } catch (_: Throwable) {
        }
    }

    fun stopClient() {
        clientSessionGen.incrementAndGet()
        clientReaderJob?.cancel()
        clientReaderJob = null
        clientWriter = null
        try {
            clientSocket?.close()
        } catch (_: Exception) {
        }
        clientSocket = null
    }

    fun stopHost() {
        isHostRunning = false
        unregisterNsdService()
        acceptJob?.cancel()
        beaconJob?.cancel()
        acceptJob = null
        beaconJob = null
        clientHandlers.values.forEach { it.close() }
        clientHandlers.clear()
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
    }

    fun stopAll() {
        stopHost()
        stopClient()
        stopDiscovery()
    }
}

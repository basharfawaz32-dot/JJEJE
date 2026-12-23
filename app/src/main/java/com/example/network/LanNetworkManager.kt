package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.DiscoveredRoom
import com.example.data.GameMode
import com.example.data.MatchConfig
import com.example.data.PlayerState
import com.example.data.PowerUpType
import com.example.data.Team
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
    }

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var beaconJob: Job? = null
    private var discoveryJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientReaderJob: Job? = null
    private var clientWriter: BufferedWriter? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    private val clientHandlers = ConcurrentHashMap<String, ClientConnection>()
    private val discoveredMap = ConcurrentHashMap<String, DiscoveredRoom>()

    @Volatile
    private var isHostRunning = false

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
        @Volatile var playerId: String? = null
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

    fun getLocalIpAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            val candidates = mutableListOf<Pair<String, Int>>()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val priority = when {
                            iface.name.contains("wlan", true) -> 1
                            iface.name.contains("ap", true) || iface.name.contains("softap", true) -> 2
                            ip.startsWith("192.168.") -> 3
                            ip.startsWith("10.") -> 4
                            ip.startsWith("172.") -> 5
                            else -> 6
                        }
                        candidates.add(ip to priority)
                    }
                }
            }
            return candidates.minByOrNull { it.second }?.first ?: "127.0.0.1"
        } catch (_: Exception) {
            return "127.0.0.1"
        }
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
            currentBeaconInfo = initialBeacon
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(TCP_PORT))
            serverSocket = srv
            isHostRunning = true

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
                    val globalBroadcast = InetAddress.getByName("255.255.255.255")
                    while (isActive && isHostRunning) {
                        val info = currentBeaconInfo
                        val payload = JSONObject().apply {
                            put("magic", BEACON_MAGIC)
                            put("hostName", info.hostName)
                            put("hostIp", getLocalIpAddress())
                            put("port", TCP_PORT)
                            put("roomCode", info.roomCode)
                            put("mode", info.mode.name)
                            put("playerCount", info.playerCount)
                            put("maxPlayers", info.maxPlayers)
                            put("isStarted", info.isStarted)
                        }.toString().toByteArray(Charsets.UTF_8)

                        try {
                            socket.send(DatagramPacket(payload, payload.size, globalBroadcast, UDP_PORT))
                            val parts = getLocalIpAddress().split(".")
                            if (parts.size == 4) {
                                val subnet = InetAddress.getByName("${parts[0]}.${parts[1]}.${parts[2]}.255")
                                socket.send(DatagramPacket(payload, payload.size, subnet, UDP_PORT))
                            }
                        } catch (_: Exception) {
                        }
                        delay(1100)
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
                    val line = reader.readLine() ?: break
                    val json = JSONObject(line)
                    when (json.optString("type")) {
                        "JOIN" -> {
                            val id = json.optString("playerId")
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
                                scope.launch(Dispatchers.Main) {
                                    listener.onHostReceiveClientJoin(
                                        clientId = id,
                                        name = json.optString("name", "مقاتل"),
                                        rank = json.optInt("rank", 1),
                                        blasterId = json.optString("blasterId", "viper"),
                                        laserColorHex = json.optLong("laserColorHex", 0xFFFF2A6D)
                                    )
                                }
                            }
                        }
                        "SHOT" -> {
                            val id = conn.playerId ?: json.optString("shooterId")
                            val targetId = json.optString("targetId").takeIf { it.isNotBlank() }
                            val damage = json.optInt("damage", 20).coerceIn(5, 260)
                            val colorHex = json.optLong("colorHex", 0xFF00F0FF)
                            val coverClear = json.optBoolean("coverClear", false)
                            val sightLocked = json.optBoolean("sightLocked", false)
                            val visibilityScore = json.optDouble("visibilityScore", 0.0).toFloat()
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
                            val id = conn.playerId ?: json.optString("senderId")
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
                            scope.launch(Dispatchers.Main) {
                                listener.onHostReceiveClientLoadoutUpdate(
                                    id,
                                    json.optString("blasterId", "viper"),
                                    json.optLong("laserColorHex", 0xFF00F0FF)
                                )
                            }
                        }
                        "POSE" -> {
                            val id = conn.playerId ?: continue
                            val px = json.optDouble("x", 0.0).toFloat()
                            val py = json.optDouble("y", 0.0).toFloat()
                            val pz = json.optDouble("z", 0.0).toFloat()
                            val hdg = json.optDouble("headingDeg", 0.0).toFloat()
                            val mode = json.optString("trackingMode", "")
                            scope.launch(Dispatchers.Main) {
                                listener.onHostReceiveClientPose(id, px, py, pz, hdg, mode)
                            }
                        }
                        "OUTFIT_SIG" -> {
                            val id = conn.playerId ?: continue
                            val sig = json.optString("sig", "")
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
                clientHandlers.remove(tempKey)
                if (disconnectedId != null) {
                    clientHandlers.remove(disconnectedId)
                    scope.launch(Dispatchers.Main) {
                        listener.onHostReceiveClientLeave(disconnectedId)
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
            val failedKeys = mutableListOf<String>()
            clientHandlers.forEach { (key, conn) ->
                if (!conn.sendLine(json)) failedKeys.add(key)
            }
            failedKeys.forEach { clientHandlers.remove(it)?.close() }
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
        discoveryJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(UDP_PORT))
                    soTimeout = 1000
                }
                val buffer = ByteArray(2048)
                while (isActive) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val json = JSONObject(text)
                        if (json.optString("magic") == BEACON_MAGIC) {
                            val ip = json.optString("hostIp").ifBlank { packet.address.hostAddress ?: continue }
                            val room = DiscoveredRoom(
                                hostName = json.optString("hostName", "HOST"),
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
                releaseMulticastLock()
            }
        }
    }

    private fun emitFreshRooms() {
        val now = System.currentTimeMillis()
        discoveredMap.entries.removeIf { now - it.value.lastSeenMs > 5000L }
        val sorted = discoveredMap.values.sortedByDescending { it.lastSeenMs }
        scope.launch(Dispatchers.Main) {
            listener.onRoomsUpdated(sorted)
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        releaseMulticastLock()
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
        val cleanIp = ip.trim()
        if (cleanIp.isEmpty()) {
            listener.onClientConnectionFailed("أدخل عنوان IP الخاص بالمضيف أولاً.")
            return
        }

        clientReaderJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket()
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(cleanIp, port), 4500)
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                clientWriter = writer

                sendClientPacket(JSONObject().apply {
                    put("type", "JOIN")
                    put("playerId", playerId)
                    put("name", playerName)
                    put("rank", rank)
                    put("blasterId", blasterId)
                    put("laserColorHex", laserColorHex)
                })

                scope.launch(Dispatchers.Main) {
                    listener.onClientConnectedToHost(cleanIp)
                }

                while (isActive) {
                    val line = reader.readLine() ?: break
                    val json = JSONObject(line)
                    when (json.optString("type")) {
                        "ERROR" -> {
                            val msg = json.optString("message", "الغرفة ممتلئة")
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
            } catch (_: Exception) {
                scope.launch(Dispatchers.Main) {
                    listener.onClientConnectionFailed("تعذر الاتصال بـ $cleanIp — تأكد من الاتصال بنفس الواي فاي أو نقطة الاتصال.")
                }
            } finally {
                stopClient()
                scope.launch(Dispatchers.Main) {
                    listener.onClientDisconnected()
                }
            }
        }
    }

    private fun parseAndDispatchState(json: JSONObject) {
        val roomCode = json.optString("roomCode", "----")
        val hostName = json.optString("hostName", "HOST")
        val timeRem = json.optInt("timeRemainingSec", 180)
        val matchActive = json.optBoolean("matchActive", false)
        val cfgObj = json.optJSONObject("config")
        val config = if (cfgObj != null) {
            MatchConfig(
                mode = GameMode.entries.find { it.name == cfgObj.optString("mode") } ?: GameMode.TEAMS,
                durationSec = cfgObj.optInt("durationSec", 180),
                maxHp = cfgObj.optInt("maxHp", 100),
                friendlyFire = cfgObj.optBoolean("friendlyFire", false),
                respawnSec = cfgObj.optInt("respawnSec", 4)
            )
        } else MatchConfig()

        val playersList = mutableListOf<PlayerState>()
        val arr = json.optJSONArray("players") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            playersList.add(
                PlayerState(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    rank = o.optInt("rank", 1),
                    team = Team.entries.find { it.name == o.optString("team") } ?: Team.NONE,
                    hp = o.optInt("hp", 100),
                    maxHp = o.optInt("maxHp", 100),
                    score = o.optInt("score", 0),
                    eliminations = o.optInt("eliminations", 0),
                    deaths = o.optInt("deaths", 0),
                    isHost = o.optBoolean("isHost", false),
                    isEliminated = o.optBoolean("isEliminated", false),
                    respawnRemainingSec = o.optInt("respawnRemainingSec", 0),
                    isFlashed = o.optBoolean("isFlashed", false),
                    blasterId = o.optString("blasterId", "viper"),
                    laserColorHex = o.optLong("laserColorHex", 0xFF00F0FF),
                    slotNumber = o.optInt("slotNumber", i + 1),
                    outfitSigCompact = o.optString("outfitSigCompact", ""),
                    poseX = o.optDouble("poseX", 0.0).toFloat(),
                    poseY = o.optDouble("poseY", 0.0).toFloat(),
                    poseZ = o.optDouble("poseZ", 0.0).toFloat(),
                    headingDeg = o.optDouble("headingDeg", 0.0).toFloat(),
                    trackingModeName = o.optString("trackingModeName", "")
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

    fun stopClient() {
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

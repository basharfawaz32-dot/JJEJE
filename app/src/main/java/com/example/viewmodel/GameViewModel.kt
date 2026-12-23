package com.example.viewmodel

import android.app.ActivityManager
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.cloud.CloudRepository
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.GoogleAuthOutcome
import com.example.data.AttachmentSlot
import com.example.data.BlasterCustomization
import com.example.data.BulletProjectile
import com.example.data.DiscoveredRoom
import com.example.data.DroneTarget
import com.example.data.DroneWreck
import com.example.data.FireMode
import com.example.data.FloatingHitText
import com.example.data.FriendItem
import com.example.data.GameMode
import com.example.data.GamePreferences
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.GunsmithCatalog
import com.example.data.ImpactEffect
import com.example.data.KillFeedEntry
import com.example.data.LanRoomMarker
import com.example.data.LightWarsCatalog
import com.example.data.LootBoxReward
import com.example.data.LootRarity
import com.example.data.MatchConfig
import com.example.data.MatchResultSummary
import com.example.data.PersonSightResult
import com.example.data.PlayerState
import com.example.data.BossCorePerk
import com.example.data.DroneClass
import com.example.data.PowerUpType
import com.example.data.ReticleTargetStatus
import com.example.data.RoomDrop
import com.example.data.RoomDropType
import com.example.data.SeasonPassCatalog
import com.example.data.SeasonRewardType
import com.example.data.SoloBossCatalog
import com.example.data.Team
import com.example.network.LanNetworkManager
import com.example.tracking.HitFlashBeacon
import com.example.tracking.HybridTrackingEngine
import com.example.tracking.TrackingMode
import com.example.ui.components.RETICLE_CENTER_X
import com.example.ui.components.RETICLE_CENTER_Y
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application),
    LanNetworkManager.Listener, SensorEventListener {

    private val prefs = GamePreferences(application)
    val soundEngine = SoundEngine(application)
    private val lanManager = LanNetworkManager(application, viewModelScope, this)
    private val cloudRepo: CloudRepository? = try {
        CloudRepository(application)
    } catch (_: Throwable) {
        null
    }
    private val firebaseAuth: FirebaseAuth? = try {
        FirebaseAuth.getInstance()
    } catch (_: Throwable) {
        null
    }
    private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gameRotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val rotationVectorSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val activeOrientationSensor = gameRotationSensor ?: rotationVectorSensor ?: gyroSensor
    private val windowManager = application.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

    private val rawRotMat = FloatArray(9)
    private val remappedRotMat = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private var anchorRawYaw: Float? = null
    private var anchorRawPitch: Float? = null
    private var latestRawYaw = 0f
    private var latestRawPitch = 0f
    private var manualYawOffset = 0f
    private var manualPitchOffset = 0f
    private var lastGyroTimestampNs = 0L
    private var gyroAccumYaw = 0f
    private var gyroAccumPitch = 0f
    private var lastBlockedCoverMs = 0L

    private val idCounter = AtomicLong(1L)
    private var lastShotMs = 0L
    private var soloLoopJob: Job? = null
    private var lanHostTickJob: Job? = null
    private var lanMarkerJob: Job? = null
    private var fxLoopJob: Job? = null
    private var countdownJob: Job? = null
    private var reloadJob: Job? = null
    private var globalBoardJob: Job? = null
    private var friendsJob: Job? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        if (user != null) {
            prefs.hasCompletedAuthChoice = true
            _uiState.update {
                it.copy(
                    hasCompletedAuthChoice = true,
                    isGoogleSignedIn = true,
                    authEmail = user.email,
                    authPhotoUrl = user.photoUrl?.toString(),
                    authErrorMessage = null
                )
            }
            onAuthenticatedUserReady()
        } else {
            friendsJob?.cancel()
            _uiState.update {
                it.copy(
                    isGoogleSignedIn = false,
                    authEmail = null,
                    authPhotoUrl = null,
                    friends = emptyList(),
                    friendsLoading = false
                )
            }
        }
    }

    private fun detectLowEndDevice(): Boolean {
        return try {
            val am = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true || (am?.memoryClass ?: 256) <= 192
        } catch (_: Throwable) {
            false
        }
    }

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private fun loadInitialState(): GameUiState {
        soundEngine.soundEnabled = prefs.soundEnabled
        soundEngine.hapticsEnabled = prefs.hapticsEnabled
        val board = prefs.getLeaderboardEntries()
        val myRank = board.find { it.isLocal }?.rank ?: 1
        val starterBase = LightWarsCatalog.blasterById(prefs.selectedBlasterId)
        val savedCustom = prefs.blasterCustomization
        val starterWeapon = GunsmithCatalog.applyCustomization(starterBase, savedCustom)
        val lowEnd = detectLowEndDevice()
        val effectiveLowPower = if (prefs.hasLowPowerModeOverride()) prefs.lowPowerMode else lowEnd
        val currentUser = try { firebaseAuth?.currentUser } catch (_: Throwable) { null }
        val mode = HybridTrackingEngine.detectDeviceTrackingMode(getApplication())
        return GameUiState(
            playerId = prefs.playerId,
            playerName = prefs.playerName,
            xp = prefs.xp,
            level = prefs.level,
            rank = myRank,
            totalWins = prefs.totalWins,
            totalEliminations = prefs.totalEliminations,
            lBucks = prefs.lBucks,
            selectedBlasterId = starterBase.id,
            unlockedBlasterIds = prefs.unlockedBlasters,
            customization = savedCustom,
            unlockedCosmetics = prefs.unlockedCosmetics,
            claimedSeasonTiers = prefs.claimedSeasonTiers,
            ammoInMag = starterWeapon.magazineSize,
            equipFlashBang = prefs.equipFlashBang,
            equipCooldownDevice = prefs.equipCooldownDevice,
            extraFlashBangCharges = prefs.extraFlashBangCharges,
            extraCooldownCharges = prefs.extraCooldownCharges,
            pendingLootBoxes = prefs.pendingLootBoxes,
            dailyLoginAvailable = prefs.isDailyLoginAvailable(),
            leaderboard = board,
            hasCompletedAuthChoice = prefs.hasCompletedAuthChoice || currentUser != null,
            isGoogleSignedIn = currentUser != null,
            authEmail = currentUser?.email,
            authPhotoUrl = currentUser?.photoUrl?.toString(),
            myFriendCode = prefs.friendCode,
            soundEnabled = prefs.soundEnabled,
            hapticsEnabled = prefs.hapticsEnabled,
            cameraEnabled = prefs.cameraEnabled,
            gyroAimEnabled = prefs.gyroAimEnabled,
            darkModeEnabled = prefs.darkModeEnabled,
            lowPowerMode = effectiveLowPower,
            isLowEndDevice = lowEnd,
            hostIp = lanManager.getLocalIpAddress(),
            trackingModeName = mode.name,
            trackingModeBadgeAr = mode.badgeAr,
            hasRearFlash = HitFlashBeacon.hasBackFlash(getApplication()),
            hitConfirmChannelAr = HitFlashBeacon.detectChannel(getApplication()).labelAr
        )
    }

    init {
        startBallisticFxLoop()
        try {
            firebaseAuth?.addAuthStateListener(authStateListener)
        } catch (_: Throwable) {
        }
        startObservingGlobalLeaderboard()
        if (firebaseAuth?.currentUser != null) {
            onAuthenticatedUserReady()
        }
    }

    private fun buildStartingCharges(): Map<PowerUpType, Int> {
        val s = _uiState.value
        return mapOf(
            PowerUpType.FLASH_BANG to if (s.equipFlashBang) PowerUpType.FLASH_BANG.defaultCharges + s.extraFlashBangCharges else 0,
            PowerUpType.COOLDOWN to if (s.equipCooldownDevice) PowerUpType.COOLDOWN.defaultCharges + s.extraCooldownCharges else 0
        )
    }

    // ========================== التنقل ==========================

    fun navigateTo(screen: GameScreen) {
        soundEngine.playUiClick()
        if (screen == GameScreen.JOIN_LOBBY) {
            startSearchingRooms()
        } else if (screen != GameScreen.LAN_BATTLE) {
            lanManager.stopDiscovery()
        }
        if (screen == GameScreen.LEADERBOARD) {
            val board = prefs.getLeaderboardEntries()
            _uiState.update { it.copy(screen = screen, leaderboard = board, rank = board.find { e -> e.isLocal }?.rank ?: 1) }
            refreshGlobalLeaderboard()
            return
        }
        if (screen == GameScreen.FRIENDS && _uiState.value.isGoogleSignedIn) {
            startObservingFriends()
        }
        _uiState.update { it.copy(screen = screen, toastMessage = null) }
    }

    fun navigateHome() {
        soundEngine.playUiClick()
        stopSoloGame()
        stopLanHostLoop()
        stopLanMarkerLoop()
        reloadJob?.cancel()
        countdownJob?.cancel()
        unregisterGyro()
        lanManager.stopAll()
        val board = prefs.getLeaderboardEntries()
        val w = _uiState.value.selectedBlaster
        _uiState.update {
            it.copy(
                screen = GameScreen.HOME,
                isHosting = false,
                isConnectedToHost = false,
                lanPlayers = emptyList(),
                lanRoomMarkers = emptyList(),
                discoveredRooms = emptyList(),
                connectionStatusMessage = null,
                countdownValue = 0,
                aimedDroneId = null,
                aimedLanEnemyId = null,
                activeBullets = emptyList(),
                activeImpacts = emptyList(),
                ammoInMag = w.magazineSize,
                isReloading = false,
                reloadProgress = 0f,
                heat = 0f,
                isOverheated = false,
                muzzleFlashAlpha = 0f,
                roomYaw = 0f,
                roomPitch = 0f,
                leaderboard = board,
                rank = board.find { e -> e.isLocal }?.rank ?: 1
            )
        }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2600)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }

    // ========================== محرك حركة الرصاص والمؤثرات ==========================

    private fun startBallisticFxLoop() {
        fxLoopJob?.cancel()
        fxLoopJob = viewModelScope.launch {
            val dtSec = 0.033f
            while (true) {
                delay(33L)
                val now = System.currentTimeMillis()
                var playExplosion = false
                var playTakeHit = false

                _uiState.update { state ->
                    val blaster = state.selectedBlaster
                    val hasRapidCool = BossCorePerk.RAPID_COOL in state.activeBossCorePerks
                    val coolBoost = if (hasRapidCool) 1.28f else 1f
                    val coolStep = blaster.coolRatePerSec * coolBoost * dtSec * (if (state.isOverheated) 1.35f else 1f)
                    val newHeat = (state.heat - coolStep).coerceAtLeast(0f)
                    val stillOverheated = state.isOverheated && newHeat > 0.08f
                    val newRecoil = (state.recoilKick - 0.16f).coerceAtLeast(0f)
                    val newMuzzle = (state.muzzleFlashAlpha - 0.34f).coerceAtLeast(0f)
                    var newDamageFlash = (state.damageFlashAlpha - 0.055f).coerceAtLeast(0f)
                    val newHitBeacon = (state.hitBeaconAlpha - 0.14f).coerceAtLeast(0f)
                    val newHitMarker = (state.hitMarkerAlpha - 0.095f).coerceAtLeast(0f)
                    var newSoloHp = state.soloHp
                    var newVisorShield = state.visorShield
                    var newLastHitMs = state.lastHitTakenMs

                    // تحريك الرصاص الفيزيائي ومقذوفات الدرونات القادمة نحو اللاعب (درع الواجهة يمتص الضرر أولاً!)
                    val newImpacts = mutableListOf<ImpactEffect>()
                    val activeBullets = ArrayList<BulletProjectile>(state.activeBullets.size)
                    for (b in state.activeBullets) {
                        val nextP = b.progress + b.speedPerSec * dtSec
                        if (nextP >= 1f) {
                            if (b.isEnemy && state.screen == GameScreen.SOLO_BATTLE && state.pendingBossCoreChoices.isEmpty()) {
                                val absorbed = newVisorShield.coerceAtMost(b.enemyDamage)
                                newVisorShield -= absorbed
                                val overflow = (b.enemyDamage - absorbed).coerceAtLeast(0)
                                newSoloHp = (newSoloHp - overflow).coerceAtLeast(0)
                                newLastHitMs = now
                                newDamageFlash = if (overflow > 0) 0.78f else 0.38f
                                playTakeHit = true
                            }
                            newImpacts.add(
                                ImpactEffect(
                                    id = idCounter.incrementAndGet(),
                                    xNorm = b.targetXNorm,
                                    yNorm = b.targetYNorm,
                                    isExplosion = b.isRocket,
                                    isHitTarget = b.didHit || b.isEnemy,
                                    colorHex = b.colorHex,
                                    createdAtMs = now
                                )
                            )
                            if (b.isRocket) playExplosion = true
                        } else {
                            activeBullets.add(b.copy(progress = nextP))
                        }
                    }

                    // إعادة شحن درع الواجهة تلقائياً بعد 2.6 ثانية من تجنب الإصابات
                    if (state.screen == GameScreen.SOLO_BATTLE &&
                        newVisorShield < state.visorShieldMax &&
                        now - newLastHitMs >= 2600L
                    ) {
                        val regenPerSec = if (BossCorePerk.VISOR_SHIELD in state.activeBossCorePerks) 28f else 18f
                        newVisorShield = (newVisorShield + (regenPerSec * dtSec).coerceAtLeast(0.7f)).toInt().coerceAtMost(state.visorShieldMax)
                    }

                    val maxImpacts = if (state.lowPowerMode) 10 else 28
                    val maxBullets = if (state.lowPowerMode) 18 else 42
                    val maxTexts = if (state.lowPowerMode) 6 else 16
                    val keptImpacts = ((state.activeImpacts.filter {
                        now - it.createdAtMs < if (it.isExplosion) 520L else 240L
                    }) + newImpacts).takeLast(maxImpacts)
                    val freshTexts = state.floatingTexts.filter { now - it.createdAtMs < 820L }.takeLast(maxTexts)
                    val freshFeed = state.killFeed.filter { now - it.timestampMs < 6000L }
                    val cappedBullets = if (activeBullets.size > maxBullets) activeBullets.takeLast(maxBullets) else activeBullets

                    if (newHeat == state.heat &&
                        stillOverheated == state.isOverheated &&
                        newRecoil == state.recoilKick &&
                        newMuzzle == state.muzzleFlashAlpha &&
                        newDamageFlash == state.damageFlashAlpha &&
                        newHitBeacon == state.hitBeaconAlpha &&
                        newHitMarker == state.hitMarkerAlpha &&
                        newSoloHp == state.soloHp &&
                        newVisorShield == state.visorShield &&
                        newLastHitMs == state.lastHitTakenMs &&
                        activeBullets.size == state.activeBullets.size &&
                        newImpacts.isEmpty() &&
                        keptImpacts.size == state.activeImpacts.size &&
                        freshTexts.size == state.floatingTexts.size &&
                        freshFeed.size == state.killFeed.size &&
                        activeBullets.isEmpty()
                    ) state else state.copy(
                        heat = newHeat,
                        isOverheated = stillOverheated,
                        recoilKick = newRecoil,
                        muzzleFlashAlpha = newMuzzle,
                        damageFlashAlpha = newDamageFlash,
                        hitBeaconAlpha = newHitBeacon,
                        hitMarkerAlpha = newHitMarker,
                        soloHp = newSoloHp,
                        visorShield = newVisorShield,
                        lastHitTakenMs = newLastHitMs,
                        activeBullets = cappedBullets,
                        activeImpacts = keptImpacts,
                        floatingTexts = freshTexts,
                        killFeed = freshFeed
                    )
                }

                if (playExplosion) soundEngine.playExplosion()
                if (playTakeHit) soundEngine.playTakeDamage()
            }
        }
    }

    // ========================== مستشعر الدوران الأفقي الحقيقي للغرفة ==========================

    private fun registerGyro() {
        anchorRawYaw = null
        anchorRawPitch = null
        manualYawOffset = 0f
        manualPitchOffset = 0f
        gyroAccumYaw = 0f
        gyroAccumPitch = 0f
        lastGyroTimestampNs = 0L
        if (_uiState.value.gyroAimEnabled && activeOrientationSensor != null) {
            sensorManager?.registerListener(this, activeOrientationSensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    private fun unregisterGyro() {
        sensorManager?.unregisterListener(this)
        anchorRawYaw = null
        anchorRawPitch = null
        manualYawOffset = 0f
        manualPitchOffset = 0f
        lastGyroTimestampNs = 0L
        _uiState.update { it.copy(roomYaw = 0f, roomPitch = 0f, personSight = PersonSightResult()) }
    }

    /**
     * إعادة توسيط منظور الغرفة فوراً نحو الاتجاه الذي يمسك به اللاعب الجهاز الآن.
     */
    fun recenterRoomView() {
        anchorRawYaw = latestRawYaw
        anchorRawPitch = latestRawPitch
        manualYawOffset = 0f
        manualPitchOffset = 0f
        gyroAccumYaw = 0f
        gyroAccumPitch = 0f
        soundEngine.playUiClick()
        _uiState.update { state ->
            val updatedDrones = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectDrones(state.soloDrones, 0f, 0f)
            } else state.soloDrones
            val updatedDrops = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectDrops(state.soloDrops, 0f, 0f)
            } else state.soloDrops
            state.copy(
                roomYaw = 0f,
                roomPitch = 0f,
                soloDrones = updatedDrones,
                soloDrops = updatedDrops,
                aimedDroneId = if (state.screen == GameScreen.SOLO_BATTLE) findAimedDrone(updatedDrones)?.id else null
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayRotation(): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_90
            } else {
                windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_90
            }
        } catch (_: Throwable) {
            Surface.ROTATION_90
        }
    }

    private fun wrapAngleRad(angle: Float): Float {
        var a = angle
        val twoPi = (2.0 * PI).toFloat()
        while (a > PI.toFloat()) a -= twoPi
        while (a < -PI.toFloat()) a += twoPi
        return a
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !_uiState.value.gyroAimEnabled) return
        val s = _uiState.value
        if (s.screen != GameScreen.SOLO_BATTLE && s.screen != GameScreen.LAN_BATTLE) return

        val (newYaw, newPitch) = when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rawRotMat, event.values)
                // إعادة ضبط المحاور لمحور الكاميرا الخلفية في الوضع الأفقي لمنع أي خلط بين المحاور أو Gimbal Lock
                val (axisX, axisY) = when (currentDisplayRotation()) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_Z
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_Z
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_Z
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Z
                }
                SensorManager.remapCoordinateSystem(rawRotMat, axisX, axisY, remappedRotMat)
                SensorManager.getOrientation(remappedRotMat, orientationAngles)

                val rawYaw = orientationAngles[0]
                val rawPitch = -orientationAngles[1]
                latestRawYaw = rawYaw
                latestRawPitch = rawPitch

                if (anchorRawYaw == null || anchorRawPitch == null) {
                    anchorRawYaw = rawYaw
                    anchorRawPitch = rawPitch
                }
                val relYaw = wrapAngleRad((rawYaw - (anchorRawYaw ?: rawYaw)) + manualYawOffset)
                val relPitch = ((rawPitch - (anchorRawPitch ?: rawPitch)) + manualPitchOffset).coerceIn(-0.85f, 0.85f)
                relYaw to relPitch
            }
            Sensor.TYPE_GYROSCOPE -> {
                val ts = event.timestamp
                val dt = if (lastGyroTimestampNs == 0L) 0.016f
                else ((ts - lastGyroTimestampNs) * 1e-9f).coerceIn(0.001f, 0.08f)
                lastGyroTimestampNs = ts
                val (omegaYaw, omegaPitch) = when (currentDisplayRotation()) {
                    Surface.ROTATION_90 -> -event.values[0] to event.values[1]
                    Surface.ROTATION_270 -> event.values[0] to -event.values[1]
                    else -> -event.values[1] to event.values[0]
                }
                gyroAccumYaw = wrapAngleRad(gyroAccumYaw + omegaYaw * dt * 1.1f)
                gyroAccumPitch = (gyroAccumPitch + omegaPitch * dt * 1.0f).coerceIn(-0.85f, 0.85f)
                latestRawYaw = gyroAccumYaw
                latestRawPitch = gyroAccumPitch
                wrapAngleRad(gyroAccumYaw + manualYawOffset) to (gyroAccumPitch + manualPitchOffset).coerceIn(-0.85f, 0.85f)
            }
            else -> return
        }

        _uiState.update { state ->
            val updatedDrones = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectDrones(state.soloDrones, newYaw, newPitch)
            } else state.soloDrones
            val updatedWrecks = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectWrecks(state.activeWrecks, newYaw, newPitch)
            } else state.activeWrecks
            val updatedDrops = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectDrops(state.soloDrops, newYaw, newPitch)
            } else state.soloDrops
            state.copy(
                roomYaw = newYaw,
                roomPitch = newPitch,
                soloDrones = updatedDrones,
                activeWrecks = updatedWrecks,
                soloDrops = updatedDrops,
                aimedDroneId = if (state.screen == GameScreen.SOLO_BATTLE) findAimedDrone(updatedDrones)?.id else state.aimedDroneId
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun adjustCameraLookByDrag(dxNorm: Float, dyNorm: Float) {
        manualYawOffset = wrapAngleRad(manualYawOffset - dxNorm * 1.45f)
        manualPitchOffset = (manualPitchOffset - dyNorm * 1.05f).coerceIn(-0.75f, 0.75f)
        val newYaw = wrapAngleRad((latestRawYaw - (anchorRawYaw ?: latestRawYaw)) + manualYawOffset)
        val newPitch = ((latestRawPitch - (anchorRawPitch ?: latestRawPitch)) + manualPitchOffset).coerceIn(-0.85f, 0.85f)
        _uiState.update { state ->
            val updatedDrones = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectDrones(state.soloDrones, newYaw, newPitch)
            } else state.soloDrones
            val updatedWrecks = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectWrecks(state.activeWrecks, newYaw, newPitch)
            } else state.activeWrecks
            val updatedDrops = if (state.screen == GameScreen.SOLO_BATTLE) {
                projectDrops(state.soloDrops, newYaw, newPitch)
            } else state.soloDrops
            state.copy(
                roomYaw = newYaw,
                roomPitch = newPitch,
                soloDrones = updatedDrones,
                activeWrecks = updatedWrecks,
                soloDrops = updatedDrops,
                aimedDroneId = if (state.screen == GameScreen.SOLO_BATTLE) findAimedDrone(updatedDrones)?.id else state.aimedDroneId
            )
        }
    }

    fun updateCameraDetectedTeam(team: Team?) {
        _uiState.update { if (it.cameraColorDetectedTeam == team) it else it.copy(cameraColorDetectedTeam = team) }
    }

    fun updatePersonSight(result: PersonSightResult) {
        if (result.status == ReticleTargetStatus.BLOCKED_COVER || (result.hasBox && result.visibilityScore < 0.45f)) {
            lastBlockedCoverMs = System.currentTimeMillis()
        }
        _uiState.update { state ->
            val freshLiveSig = result.liveOutfitSigCompact.ifBlank { state.latestLiveOutfitSig }
            if (state.screen != GameScreen.LAN_BATTLE) {
                return@update state.copy(latestLiveOutfitSig = freshLiveSig)
            }
            val match = resolveRealCameraTarget(state, result)
            val updatedSight = result.copy(matchedSlotNumber = match?.second ?: 0)
            state.copy(
                personSight = updatedSight,
                latestLiveOutfitSig = freshLiveSig,
                cameraColorDetectedTeam = result.detectedTeamColor ?: state.cameraColorDetectedTeam,
                aimedLanEnemyId = match?.first,
                aimedLanSlotNumber = match?.second ?: 0
            )
        }
    }

    /**
     * اختبار النبضة التكتيكية لمعايرة رقم اللاعب ولونه ومستشعر الوميض/الصوت في الغرفة
     * (بديل عملي وسريع عن وضع تصوير الملابس القديم).
     */
    fun triggerIdentityPulseTest() {
        val s = _uiState.value
        val mySlot = s.localLanPlayer?.slotNumber ?: 1
        soundEngine.playPhysicalRoomBeacon()
        HitFlashBeacon.pulse(getApplication(), viewModelScope)
        _uiState.update { it.copy(hitBeaconAlpha = 1f, pulseTestActive = true) }
        showToast("نبضة التعريف التكتيكية للاعب #$mySlot جاهزة!")
        viewModelScope.launch {
            delay(900L)
            _uiState.update { it.copy(pulseTestActive = false) }
        }
    }

    fun captureOutfitSignature(explicitSig: String? = null) {
        triggerIdentityPulseTest()
    }

    /**
     * محرك تحديد الهوية والمانع الصارم لاختراق الجدران أو إصابة أشخاص غير لاعبين:
     * 1) يرفض أي هدف إذا كان الحاجز مرفوعاً أو وضوح الشخص أقل من 0.45.
     * 2) في أنماط الفرق (2 ضد 2 / 3 ضد 3) يستبعد الزملاء تماماً.
     * 3) يتأكد أن الهدف لاعب مسجّل وحي داخل القائمة الحالية للغرفة فقط.
     */
    private fun resolveRealCameraTarget(state: GameUiState, sight: PersonSightResult): Pair<String, Int>? {
        val localTeam = state.localLanPlayer?.team
        val enemies = state.lanPlayers.filter {
            it.id != state.playerId && !it.isEliminated &&
                (!state.matchConfig.mode.isTeamMode || (localTeam != null && it.team != localTeam))
        }
        if (enemies.isEmpty()) return null

        // منع اختراق الجدران أو إصابة هدف خلف حاجز
        if (sight.status == ReticleTargetStatus.BLOCKED_COVER || sight.visibilityScore < 0.45f) {
            return null
        }

        // مسار ARCore المكاني عند توفر إحداثيات مكانية حقيقية للأعداء
        val isArDevice = state.trackingModeName == TrackingMode.AR_SPATIAL_DEPTH.name ||
            state.trackingModeName == TrackingMode.AR_SPATIAL.name
        val hasArEnemies = enemies.any { it.trackingModeName.startsWith("AR_SPATIAL") }
        val localP = state.localLanPlayer
        if (isArDevice && hasArEnemies && localP != null) {
            val ray = HybridTrackingEngine.castArRayAgainstPlayers(
                originX = localP.poseX,
                originY = localP.poseY,
                originZ = localP.poseZ,
                yawRad = state.roomYaw,
                pitchRad = state.roomPitch,
                depthMetersAtCenter = null,
                enemies = enemies
            )
            if (ray.blockedByDepth) return null
            if (ray.targetPlayerId != null) {
                val hitEnemy = enemies.find { it.id == ray.targetPlayerId }
                if (hitEnemy != null) return hitEnemy.id to hitEnemy.slotNumber
            }
        }

        // يتطلب قفل شخص حقيقي مرئي (BODY_LOCKED / HEAD_LOCKED) لمنع استغلال المارة غير المشاركين
        if (sight.status != ReticleTargetStatus.BODY_LOCKED && sight.status != ReticleTargetStatus.HEAD_LOCKED) {
            return null
        }

        val colorFiltered = sight.detectedTeamColor?.let { t ->
            if (state.matchConfig.mode.isTeamMode) enemies.filter { it.team == t } else emptyList()
        }.orEmpty()
        val pool = if (colorFiltered.isNotEmpty()) colorFiltered else enemies

        val liveSig = com.example.tracking.OutfitSignature.fromCompactString(sight.liveOutfitSigCompact)
        val myHeadingDeg = ((Math.toDegrees(state.roomYaw.toDouble()).toFloat() % 360f) + 360f) % 360f
        val matched = HybridTrackingEngine.matchSpectrumAndBearing(
            liveTorsoSignature = liveSig,
            myHeadingDeg = myHeadingDeg,
            candidates = pool
        ) ?: return null
        return matched.targetPlayerId to matched.slotNumber
    }

    // ========================== إعادة التلقيم (Reload) ==========================

    fun reloadWeapon() {
        val state = _uiState.value
        val blaster = state.selectedBlaster
        if (state.isReloading || state.ammoInMag >= blaster.magazineSize) return
        if (state.screen != GameScreen.SOLO_BATTLE && state.screen != GameScreen.LAN_BATTLE) return

        soundEngine.playReload()
        _uiState.update { it.copy(isReloading = true, reloadProgress = 0f) }

        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            val rapidMul = if (BossCorePerk.RAPID_COOL in _uiState.value.activeBossCorePerks) 0.75f else 1.0f
            val totalMs = (blaster.reloadMs * rapidMul).toLong().coerceAtLeast(420L)
            var elapsed = 0L
            val step = 40L
            while (elapsed < totalMs) {
                delay(step)
                elapsed += step
                val prog = (elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
                _uiState.update { if (it.isReloading) it.copy(reloadProgress = prog) else it }
            }
            _uiState.update {
                it.copy(
                    isReloading = false,
                    reloadProgress = 0f,
                    ammoInMag = blaster.magazineSize
                )
            }
        }
    }

    // ========================== نقاط الخبرة والمستوى والصناديق ==========================

    private fun awardXpAndCheckLevel(earnedXp: Int): Pair<Boolean, LootRarity?> {
        var newXp = prefs.xp + earnedXp
        var newLevel = prefs.level
        var leveledUp = false
        var awardedRarity: LootRarity? = null

        var needed = 150 + (newLevel - 1) * 100
        while (newXp >= needed) {
            newXp -= needed
            newLevel += 1
            leveledUp = true
            awardedRarity = LightWarsCatalog.rollRarity()
            prefs.pendingLootBoxes = prefs.pendingLootBoxes + awardedRarity
            needed = 150 + (newLevel - 1) * 100
        }
        prefs.xp = newXp
        prefs.level = newLevel

        val board = prefs.getLeaderboardEntries()
        _uiState.update {
            it.copy(
                xp = newXp,
                level = newLevel,
                pendingLootBoxes = prefs.pendingLootBoxes,
                leaderboard = board,
                rank = board.find { e -> e.isLocal }?.rank ?: 1
            )
        }
        if (_uiState.value.isGoogleSignedIn) syncCloudProgressNow()
        return leveledUp to awardedRarity
    }

    // ========================== الطور الفردي (درونات ثلاثية الأبعاد داخل الغرفة) ==========================

    fun startSoloMatch() {
        soundEngine.playUiClick()
        stopSoloGame()
        reloadJob?.cancel()
        registerGyro()
        val weapon = _uiState.value.selectedBlaster
        val drones = projectDrones(spawnWaveDrones(1), 0f, 0f)
        _uiState.update {
            it.copy(
                screen = GameScreen.SOLO_BATTLE,
                soloWave = 1,
                soloScore = 0,
                soloHp = 250,
                soloMaxHp = 250,
                visorShield = 100,
                visorShieldMax = 100,
                soloDrops = emptyList(),
                pendingBossCoreChoices = emptyList(),
                activeBossCorePerks = emptyList(),
                soloOverchargeWave = false,
                helperDroneActive = false,
                lastHitTakenMs = 0L,
                soloTimeRemainingSec = 360,
                soloDrones = drones,
                activeWrecks = emptyList(),
                soloBossActive = false,
                ammoInMag = weapon.magazineSize,
                isReloading = false,
                reloadProgress = 0f,
                heat = 0f,
                isOverheated = false,
                muzzleFlashAlpha = 0f,
                roomYaw = 0f,
                roomPitch = 0f,
                aimedDroneId = findAimedDrone(drones)?.id,
                powerUpCharges = buildStartingCharges(),
                powerUpCooldownUntil = emptyMap(),
                activeBullets = emptyList(),
                activeImpacts = emptyList(),
                floatingTexts = emptyList(),
                killFeed = emptyList(),
                countdownValue = 3
            )
        }

        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (c in 3 downTo 1) {
                soundEngine.playCountdown(false)
                _uiState.update { it.copy(countdownValue = c) }
                delay(820)
            }
            soundEngine.playCountdown(true)
            _uiState.update { it.copy(countdownValue = 0) }
            runSoloLoop()
        }
    }

    private fun projectDrones(drones: List<DroneTarget>, roomYaw: Float, roomPitch: Float): List<DroneTarget> {
        val roomFloorY = 0.48f
        val tanHalfHori = tan(0.56f) // ~64° مجال رؤية أفقي مطابق لكاميرا التابلت والهاتف
        val tanHalfVert = tan(0.38f) // ~43° مجال رؤية عمودي
        return drones.map { d ->
            val relYaw = wrapAngleRad(d.worldX - roomYaw)
            val relPitch = (d.worldY - roomPitch)
            val frontFacing = abs(relYaw) < 1.25f

            val sxRaw = if (frontFacing) {
                RETICLE_CENTER_X + (tan(relYaw.coerceIn(-1.18f, 1.18f)) / tanHalfHori) * 0.50f
            } else {
                if (relYaw > 0f) 1.35f else -0.35f
            }
            val syRaw = RETICLE_CENTER_Y + (tan(relPitch.coerceIn(-0.95f, 0.95f)) / tanHalfVert) * 0.50f
            val floorRelPitch = (roomFloorY - roomPitch).coerceIn(-0.95f, 0.95f)
            val fy = (RETICLE_CENTER_Y + (tan(floorRelPitch) / tanHalfVert) * 0.48f).coerceIn(0.54f, 0.96f)
            val alt = ((roomFloorY - d.worldY) / 0.85f).coerceIn(0.10f, 1.0f)
            val scale = (0.44f + d.zDepth * 0.88f).coerceIn(0.38f, 1.42f)
            val inView = frontFacing && sxRaw in -0.06f..1.06f && syRaw in -0.05f..1.05f
            d.copy(
                screenXNorm = if (inView) sxRaw else relYaw.coerceIn(-1f, 1f).let { if (it >= 0f) 0.96f else 0.04f },
                screenYNorm = if (inView) syRaw else syRaw.coerceIn(0.18f, 0.82f),
                floorScreenXNorm = sxRaw.coerceIn(-0.1f, 1.1f),
                floorScreenYNorm = fy,
                altitudeRatio = alt,
                screenScale = scale,
                inView = inView
            )
        }
    }

    private fun projectWrecks(wrecks: List<DroneWreck>, roomYaw: Float, roomPitch: Float): List<DroneWreck> {
        val roomFloorY = 0.48f
        val tanHalfHori = tan(0.56f)
        val tanHalfVert = tan(0.38f)
        return wrecks.map { w ->
            val relYaw = wrapAngleRad(w.worldX - roomYaw)
            val relPitch = (w.worldY - roomPitch)
            val frontFacing = abs(relYaw) < 1.25f
            val sx = if (frontFacing) RETICLE_CENTER_X + (tan(relYaw.coerceIn(-1.18f, 1.18f)) / tanHalfHori) * 0.50f else -1f
            val sy = RETICLE_CENTER_Y + (tan(relPitch.coerceIn(-0.95f, 0.95f)) / tanHalfVert) * 0.50f
            val fy = (RETICLE_CENTER_Y + (tan((roomFloorY - roomPitch).coerceIn(-0.95f, 0.95f)) / tanHalfVert) * 0.48f).coerceIn(0.54f, 0.96f)
            val scale = (0.44f + w.zDepth * 0.88f).coerceIn(0.38f, 1.42f)
            w.copy(
                screenXNorm = sx,
                screenYNorm = sy,
                floorScreenXNorm = sx,
                floorScreenYNorm = fy,
                screenScale = scale,
                inView = frontFacing && sx in -0.15f..1.15f && sy in -0.10f..1.10f
            )
        }
    }

    private fun projectDrops(drops: List<RoomDrop>, roomYaw: Float, roomPitch: Float): List<RoomDrop> {
        val tanHalfHori = tan(0.56f)
        val tanHalfVert = tan(0.38f)
        return drops.map { d ->
            val relYaw = wrapAngleRad(d.worldX - roomYaw)
            val relPitch = d.worldY - roomPitch
            val frontFacing = abs(relYaw) < 1.25f
            val sx = if (frontFacing) RETICLE_CENTER_X + (tan(relYaw.coerceIn(-1.18f, 1.18f)) / tanHalfHori) * 0.50f else -1f
            val sy = RETICLE_CENTER_Y + (tan(relPitch.coerceIn(-0.95f, 0.95f)) / tanHalfVert) * 0.50f
            val scale = (0.55f + d.zDepth * 0.65f).coerceIn(0.5f, 1.25f)
            d.copy(
                screenXNorm = if (frontFacing) sx else if (relYaw >= 0f) 0.96f else 0.04f,
                screenYNorm = sy.coerceIn(0.16f, 0.84f),
                screenScale = scale,
                inView = frontFacing && sx in 0.02f..0.98f && sy in 0.08f..0.92f
            )
        }
    }

    fun collectRoomDrop(dropId: Long) {
        val state = _uiState.value
        val drop = state.soloDrops.find { it.id == dropId } ?: return
        val remaining = state.soloDrops.filterNot { it.id == dropId }
        when (drop.type) {
            RoomDropType.PATCH -> {
                val nextHp = (state.soloHp + drop.amount).coerceAtMost(state.soloMaxHp)
                val nextShield = (state.visorShield + 45).coerceAtMost(state.visorShieldMax)
                soundEngine.playCooldown()
                _uiState.update {
                    it.copy(
                        soloDrops = remaining,
                        soloHp = nextHp,
                        visorShield = nextShield,
                        floatingTexts = it.floatingTexts + FloatingHitText(
                            idCounter.incrementAndGet(),
                            "+${drop.amount} PATCH",
                            drop.screenXNorm.coerceIn(0.15f, 0.85f),
                            drop.screenYNorm.coerceIn(0.18f, 0.78f),
                            0xFF22C574
                        ),
                        killFeed = (listOf(KillFeedEntry(idCounter.incrementAndGet(), "تم التقاط PATCH (+${drop.amount} صحة ودرع)", 0xFF22C574)) + it.killFeed).take(4)
                    )
                }
            }
            RoomDropType.L_BUCKS -> {
                prefs.lBucks += drop.amount
                soundEngine.playHitConfirm()
                _uiState.update {
                    it.copy(
                        soloDrops = remaining,
                        lBucks = prefs.lBucks,
                        floatingTexts = it.floatingTexts + FloatingHitText(
                            idCounter.incrementAndGet(),
                            "+${drop.amount} L-Bucks",
                            drop.screenXNorm.coerceIn(0.15f, 0.85f),
                            drop.screenYNorm.coerceIn(0.18f, 0.78f),
                            0xFFFFC83D
                        )
                    )
                }
            }
        }
    }

    fun selectBossCorePerk(perk: BossCorePerk) {
        val state = _uiState.value
        if (perk !in state.pendingBossCoreChoices) return
        soundEngine.playUiClick()
        var nextShieldMax = state.visorShieldMax
        var nextShield = state.visorShield
        var helperOn = state.helperDroneActive
        when (perk) {
            BossCorePerk.VISOR_SHIELD -> {
                nextShieldMax += 40
                nextShield = nextShieldMax
            }
            BossCorePerk.COMPANION_DRONE -> helperOn = true
            else -> Unit
        }
        _uiState.update {
            it.copy(
                pendingBossCoreChoices = emptyList(),
                activeBossCorePerks = it.activeBossCorePerks + perk,
                visorShieldMax = nextShieldMax,
                visorShield = nextShield,
                helperDroneActive = helperOn,
                killFeed = (listOf(KillFeedEntry(idCounter.incrementAndGet(), "تم تفعيل نواة الزعيم: ${perk.titleAr}", perk.colorHex)) + it.killFeed).take(4)
            )
        }
    }

    private fun findAimedDrone(drones: List<DroneTarget>): DroneTarget? {
        // تصويب صارم مع حجم إصابة عادل لملاحقة الدرونات المتحركة في الغرفة
        return drones
            .filter { it.inView }
            .filter { d ->
                val hitR = (if (d.isBoss) 0.132f else 0.088f) * d.screenScale
                hypot(d.screenXNorm - RETICLE_CENTER_X, d.screenYNorm - RETICLE_CENTER_Y) <= hitR
            }
            .maxByOrNull { it.zDepth }
    }

    private fun runSoloLoop() {
        soloLoopJob?.cancel()
        soloLoopJob = viewModelScope.launch {
            var tickAccumMs = 0L
            var secAccumMs = 0L
            var droneFireAccumMs = 0L
            var helperFireAccumMs = 0L
            val dtMs = 36L
            val dtSec = dtMs / 1000f
            val roomFloorY = 0.46f

            while (true) {
                delay(dtMs)
                tickAccumMs += dtMs
                val now = System.currentTimeMillis()
                val s = _uiState.value
                if (s.screen != GameScreen.SOLO_BATTLE) break
                // إيقاف تقدم الموجات وإطلاق الأعداء أثناء اختيار ميزة نواة الزعيم
                if (s.pendingBossCoreChoices.isNotEmpty()) continue

                secAccumMs += dtMs
                droneFireAccumMs += dtMs
                helperFireAccumMs += dtMs

                val wallImpacts = mutableListOf<ImpactEffect>()
                val prevAimedId = s.aimedDroneId

                // 1) حركة الدرونات داخل فضاء الغرفة الكامل 360° (بدون حبسها أمام الكاميرا فقط!)
                val stepList = s.soloDrones.map { d ->
                    val stunned = now < d.stunnedUntilMs
                    val speedMul = (if (stunned) 0.22f else if (now < d.dodgingUntilMs) 1.65f else 1f) * d.droneClass.speedFactor
                    var vx = d.vx
                    var vy = d.vy
                    var vz = d.vz
                    var wallFlash = d.hitWallFlashUntilMs
                    var dodgeUntil = d.dodgingUntilMs
                    var aimedHold = if (prevAimedId == d.id && !stunned) d.aimedHoldMs + dtMs else (d.aimedHoldMs - dtMs * 2).coerceAtLeast(0L)

                    if (stunned) {
                        vy = (vy + 0.35f * dtSec).coerceAtMost(0.28f)
                    } else if (aimedHold >= (if (d.droneClass == DroneClass.SCOUT || d.droneClass == DroneClass.HUNTER) 320L else 440L) && now >= dodgeUntil) {
                        val dodgeSign = if (Random.nextBoolean()) 1f else -1f
                        vx = dodgeSign * (if (d.isBoss) 0.34f else 0.56f)
                        vz = (Random.nextFloat() * 0.24f - 0.12f)
                        dodgeUntil = now + 480L
                        aimedHold = 0L
                    } else if (now >= dodgeUntil) {
                        val maxSpeed = (if (d.isBoss) 0.24f else 0.36f) * d.droneClass.speedFactor
                        if (kotlin.math.abs(vx) > maxSpeed) vx *= 0.96f
                        if (kotlin.math.abs(vy) > 0.12f) vy *= 0.95f
                    }

                    // التفاف كامل 360° حول اللاعب في الغرفة الحقيقية (-π .. +π)
                    val wx = wrapAngleRad(d.worldX + vx * dtSec * speedMul)
                    var wy = d.worldY + vy * dtSec * speedMul + sin((tickAccumMs / 520.0) + d.phase).toFloat() * (if (stunned) 0.0005f else 0.0020f)
                    var wz = d.zDepth + vz * dtSec * speedMul

                    var bounced = false
                    val floorLimit = if (stunned) 0.36f else 0.24f
                    if (wy < -0.34f || wy > floorLimit) {
                        vy = -vy * (if (stunned) 0.4f else 0.9f)
                        wy = wy.coerceIn(-0.34f, floorLimit)
                        bounced = true
                    }
                    if (wz < 0.34f || wz > 0.98f) {
                        vz = -vz * 0.92f
                        wz = wz.coerceIn(0.34f, 0.98f)
                        bounced = true
                    }
                    if (bounced && d.inView) {
                        wallFlash = now + 180L
                        wallImpacts.add(
                            ImpactEffect(
                                id = idCounter.incrementAndGet(),
                                xNorm = d.screenXNorm.coerceIn(0.05f, 0.95f),
                                yNorm = d.screenYNorm.coerceIn(0.10f, 0.88f),
                                isExplosion = false,
                                isHitTarget = false,
                                colorHex = 0xFFFFD166,
                                createdAtMs = now
                            )
                        )
                    }

                    val targetBank = (vx * 60f).coerceIn(-22f, 22f)
                    val targetPitch = ((vz * 42f) + (vy * 35f)).coerceIn(-16f, 16f)
                    d.copy(
                        worldX = wx,
                        worldY = wy,
                        zDepth = wz,
                        vx = vx,
                        vy = vy,
                        vz = vz,
                        bankAngle = d.bankAngle + (targetBank - d.bankAngle) * 0.16f,
                        pitchAngle = d.pitchAngle + (targetPitch - d.pitchAngle) * 0.15f,
                        hitWallFlashUntilMs = wallFlash,
                        dodgingUntilMs = dodgeUntil,
                        aimedHoldMs = aimedHold
                    )
                }.toMutableList()

                // 2) تباعد ومنع تداخل الدرونات عبر التفاف زاوية 360° الصحيح
                for (i in 0 until stepList.size) {
                    for (j in i + 1 until stepList.size) {
                        val a = stepList[i]
                        val b = stepList[j]
                        val dx = wrapAngleRad(b.worldX - a.worldX)
                        val dy = b.worldY - a.worldY
                        val dz = (b.zDepth - a.zDepth) * 0.75f
                        val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
                        val minDist = if (a.isBoss || b.isBoss) 0.44f else 0.31f
                        if (dist < minDist) {
                            val nx = dx / dist
                            val ny = dy / dist
                            val push = (minDist - dist) * 0.55f
                            stepList[i] = a.copy(
                                worldX = wrapAngleRad(a.worldX - nx * push * 0.45f),
                                worldY = (a.worldY - ny * push * 0.35f).coerceIn(-0.34f, 0.28f),
                                vx = (a.vx - nx * 0.22f).coerceIn(-0.55f, 0.55f)
                            )
                            stepList[j] = b.copy(
                                worldX = wrapAngleRad(b.worldX + nx * push * 0.45f),
                                worldY = (b.worldY + ny * push * 0.35f).coerceIn(-0.34f, 0.28f),
                                vx = (b.vx + nx * 0.22f).coerceIn(-0.55f, 0.55f)
                            )
                        }
                    }
                }

                // 3) فيزياء سقوط حطام الدرونات المدمرة بالجاذبية وانفجارها على الأرضية
                val nextWrecks = mutableListOf<DroneWreck>()
                var wreckExploded = false
                for (w in s.activeWrecks) {
                    val wy = w.worldY + w.vy * dtSec
                    val wx = wrapAngleRad(w.worldX + w.vx * dtSec)
                    val wz = (w.zDepth + w.vz * dtSec).coerceIn(0.32f, 0.98f)
                    val nextVy = w.vy + 1.55f * dtSec
                    if (wy >= roomFloorY) {
                        wreckExploded = true
                        wallImpacts.add(
                            ImpactEffect(
                                id = idCounter.incrementAndGet(),
                                xNorm = w.floorScreenXNorm.coerceIn(0.06f, 0.94f),
                                yNorm = w.floorScreenYNorm.coerceIn(0.45f, 0.95f),
                                isExplosion = true,
                                isHitTarget = true,
                                colorHex = 0xFFFF6B00,
                                createdAtMs = now
                            )
                        )
                    } else {
                        nextWrecks.add(
                            w.copy(
                                worldX = wx,
                                worldY = wy,
                                zDepth = wz,
                                vy = nextVy,
                                rotationDeg = w.rotationDeg + w.spinSpeedDeg * dtSec
                            )
                        )
                    }
                }
                if (wreckExploded) soundEngine.playExplosion()

                // 4) الدرون الحليف (Companion Drone) يدور حول اللاعب ويطلق النار تلقائياً
                var helperWx = s.helperDroneWorldX
                var helperWy = s.helperDroneWorldY
                var helperSx = s.helperDroneScreenX
                var helperSy = s.helperDroneScreenY
                var helperInView = false
                val newHelperBullets = mutableListOf<BulletProjectile>()
                var nextScore = s.soloScore
                var waveFeed = s.killFeed
                var activeDrops = s.soloDrops.filter { now < it.expiresAtMs }

                if (s.helperDroneActive) {
                    helperWx = wrapAngleRad(s.roomYaw - 0.36f + sin(tickAccumMs / 950.0).toFloat() * 0.14f)
                    helperWy = -0.11f + sin(tickAccumMs / 650.0).toFloat() * 0.04f
                    val relYaw = wrapAngleRad(helperWx - s.roomYaw)
                    helperSx = (RETICLE_CENTER_X + (tan(relYaw.coerceIn(-1.1f, 1.1f)) / tan(0.56f)) * 0.50f).coerceIn(0.08f, 0.92f)
                    helperSy = (RETICLE_CENTER_Y + (tan((helperWy - s.roomPitch).coerceIn(-0.8f, 0.8f)) / tan(0.38f)) * 0.50f).coerceIn(0.18f, 0.72f)
                    helperInView = true

                    if (helperFireAccumMs >= 1100L && stepList.isNotEmpty()) {
                        helperFireAccumMs = 0L
                        val targetIdx = stepList.indices.minByOrNull { abs(wrapAngleRad(stepList[it].worldX - s.roomYaw)) }
                        if (targetIdx != null) {
                            val target = stepList[targetIdx]
                            val dmg = 18
                            newHelperBullets.add(
                                BulletProjectile(
                                    id = idCounter.incrementAndGet(),
                                    startXNorm = helperSx,
                                    startYNorm = helperSy,
                                    targetXNorm = target.screenXNorm.coerceIn(0.06f, 0.94f),
                                    targetYNorm = target.screenYNorm.coerceIn(0.12f, 0.86f),
                                    speedPerSec = 5.5f,
                                    colorHex = 0xFFFFC83D,
                                    sizeDp = 4f,
                                    didHit = true
                                )
                            )
                            val remShield = (target.shieldHp - dmg).coerceAtLeast(0)
                            val hpDmg = (dmg - target.shieldHp).coerceAtLeast(0)
                            val remHp = target.hp - hpDmg
                            if (remHp <= 0) {
                                stepList.removeAt(targetIdx)
                                nextScore += target.droneClass.scoreValue
                                activeDrops = activeDrops + spawnDropsForDrone(target, now)
                                nextWrecks.add(createWreckFromDrone(target))
                            } else {
                                stepList[targetIdx] = target.copy(shieldHp = remShield, hp = remHp, hitFlashUntilMs = now + 110L)
                            }
                        }
                    }
                }

                var projected = projectDrones(stepList, s.roomYaw, s.roomPitch)
                val projectedWrecks = projectWrecks(nextWrecks, s.roomYaw, s.roomPitch)
                val newEnemyBullets = mutableListOf<BulletProjectile>()

                // 5) إطلاق مقذوف بلازما/رصاص من الدرونات المرئية أو القريبة
                val activeUnstunned = projected.filter { now >= it.stunnedUntilMs && it.inView }
                val fireInterval = if (s.soloBossActive) 1500L else (2450L - s.soloWave * 30L).coerceAtLeast(980L)

                if (droneFireAccumMs >= fireInterval && activeUnstunned.isNotEmpty()) {
                    droneFireAccumMs = 0L
                    val attacker = activeUnstunned.random()
                    val dmg = if (attacker.isBoss) (18 + s.soloWave / 4).coerceAtMost(36) else (attacker.droneClass.fireDamage + s.soloWave / 5).coerceAtMost(30)
                    newEnemyBullets.add(
                        BulletProjectile(
                            id = idCounter.incrementAndGet(),
                            startXNorm = attacker.screenXNorm.coerceIn(0.05f, 0.95f),
                            startYNorm = (attacker.screenYNorm + 0.04f).coerceIn(0.10f, 0.80f),
                            targetXNorm = 0.50f,
                            targetYNorm = 0.90f,
                            speedPerSec = if (attacker.droneClass == DroneClass.STRIKER) 2.35f else if (attacker.isBoss) 1.65f else 1.85f,
                            isRocket = false,
                            isPellet = false,
                            isEnemy = true,
                            enemyDamage = dmg,
                            colorHex = if (attacker.isBoss) 0xFFFF3B30 else attacker.droneClass.accentColorHex,
                            sizeDp = if (attacker.isBoss) 10f else 7.5f,
                            didHit = true
                        )
                    )
                    projected = projected.map {
                        if (it.id == attacker.id) it.copy(attackingUntilMs = now + 420L) else it
                    }
                }

                var newTime = s.soloTimeRemainingSec
                if (secAccumMs >= 1000L) {
                    secAccumMs = 0L
                    newTime = (newTime - 1).coerceAtLeast(0)
                }

                var nextWave = s.soloWave
                var bossActive = projected.any { it.isBoss }
                var newHp = s.soloHp
                var newShield = s.visorShield
                var overcharge = s.soloOverchargeWave
                var victoryReached = false

                if (projected.isEmpty() && projectedWrecks.isEmpty()) {
                    if (nextWave >= SoloBossCatalog.OVERCHARGE_MAX_WAVE) {
                        victoryReached = true
                    } else {
                        nextWave += 1
                        overcharge = nextWave > SoloBossCatalog.STANDARD_MAX_WAVE
                        projected = projectDrones(spawnWaveDrones(nextWave), s.roomYaw, s.roomPitch)
                        bossActive = projected.any { it.isBoss }
                        newHp = (newHp + 35).coerceAtMost(s.soloMaxHp)
                        newShield = s.visorShieldMax
                        val bossObj = projected.firstOrNull { it.isBoss }
                        val msg = when {
                            bossObj != null -> "تحذير الزعيم #${bossObj.bossIndex}: ${bossObj.bossNameAr}! (الموجة $nextWave)"
                            nextWave == SoloBossCatalog.STANDARD_MAX_WAVE + 1 -> "بدأت موجات الشحن الفائق (${nextWave}/100)!"
                            else -> "بدأت الموجة $nextWave/${if (overcharge) 100 else 50}!"
                        }
                        waveFeed = (listOf(KillFeedEntry(idCounter.incrementAndGet(), msg, if (bossObj != null) 0xFFFF2A6D else 0xFFFFD166)) + waveFeed).take(4)
                        soundEngine.playCountdown(true)
                    }
                }

                val projectedDrops = projectDrops(activeDrops, s.roomYaw, s.roomPitch)
                val aimed = findAimedDrone(projected)

                _uiState.update {
                    it.copy(
                        soloDrones = projected,
                        activeWrecks = projectedWrecks,
                        soloDrops = projectedDrops,
                        soloBossActive = bossActive,
                        soloWave = nextWave,
                        soloOverchargeWave = overcharge,
                        soloScore = nextScore,
                        soloHp = newHp,
                        visorShield = newShield,
                        soloTimeRemainingSec = newTime,
                        helperDroneWorldX = helperWx,
                        helperDroneWorldY = helperWy,
                        helperDroneScreenX = helperSx,
                        helperDroneScreenY = helperSy,
                        helperDroneInView = helperInView,
                        activeBullets = if (newEnemyBullets.isEmpty() && newHelperBullets.isEmpty()) it.activeBullets else it.activeBullets + newEnemyBullets + newHelperBullets,
                        activeImpacts = if (wallImpacts.isEmpty()) it.activeImpacts else it.activeImpacts + wallImpacts,
                        killFeed = waveFeed,
                        aimedDroneId = aimed?.id
                    )
                }

                if (victoryReached || newHp <= 0 || newTime <= 0) {
                    finishSoloMatch(victory = victoryReached || newHp > 0)
                    break
                }
            }
        }
    }

    private fun spawnDropsForDrone(drone: DroneTarget, now: Long): List<RoomDrop> {
        val list = mutableListOf<RoomDrop>()
        // L-Bucks drop frequently inside the 3D room
        list.add(
            RoomDrop(
                id = idCounter.incrementAndGet(),
                type = RoomDropType.L_BUCKS,
                amount = if (drone.isBoss) SoloBossCatalog.bossForWave(_uiState.value.soloWave).lBucksReward else drone.droneClass.lBucksDrop,
                worldX = wrapAngleRad(drone.worldX + 0.08f),
                worldY = drone.worldY.coerceIn(-0.22f, 0.22f),
                zDepth = drone.zDepth,
                createdAtMs = now,
                expiresAtMs = now + 15_000L
            )
        )
        // PATCH health/shield drop guaranteed on bosses or 42% chance on normal drones
        if (drone.isBoss || Random.nextFloat() < 0.42f) {
            list.add(
                RoomDrop(
                    id = idCounter.incrementAndGet(),
                    type = RoomDropType.PATCH,
                    amount = if (drone.isBoss) 90 else 45,
                    worldX = wrapAngleRad(drone.worldX - 0.10f),
                    worldY = (drone.worldY + 0.04f).coerceIn(-0.20f, 0.24f),
                    zDepth = drone.zDepth,
                    createdAtMs = now,
                    expiresAtMs = now + 16_000L
                )
            )
        }
        return list
    }

    private fun createWreckFromDrone(target: DroneTarget): DroneWreck = DroneWreck(
        id = target.id,
        worldX = target.worldX,
        worldY = target.worldY,
        zDepth = target.zDepth,
        vx = target.vx * 0.9f + (Random.nextFloat() * 0.30f - 0.15f),
        vy = -0.22f,
        vz = -0.14f,
        rotationDeg = target.bankAngle,
        spinSpeedDeg = (if (Random.nextBoolean()) 1f else -1f) * (240f + Random.nextFloat() * 180f),
        isBoss = target.isBoss,
        screenXNorm = target.screenXNorm,
        screenYNorm = target.screenYNorm,
        floorScreenXNorm = target.floorScreenXNorm,
        floorScreenYNorm = target.floorScreenYNorm,
        screenScale = target.screenScale,
        inView = target.inView
    )

    private fun pickDroneClassForWave(wave: Int, idx: Int): DroneClass {
        return when {
            wave == 1 -> if (idx % 2 == 0) DroneClass.SCOUT else DroneClass.ASSAULT
            wave <= 3 -> listOf(DroneClass.SCOUT, DroneClass.ASSAULT, DroneClass.STRIKER)[idx % 3]
            wave <= 7 -> listOf(DroneClass.SCOUT, DroneClass.ASSAULT, DroneClass.STRIKER, DroneClass.BULWARK)[idx % 4]
            else -> DroneClass.entries[(wave + idx) % DroneClass.entries.size]
        }
    }

    private fun spawnWaveDrones(wave: Int): List<DroneTarget> {
        // الزعماء الـ 11 يبدؤون رسمياً من الموجة 5 (5, 10, 15, ... 50 + شحن فائق)
        if (SoloBossCatalog.isBossWave(wave)) {
            val spec = SoloBossCatalog.bossForWave(wave)
            val overchargeMul = if (wave > SoloBossCatalog.STANDARD_MAX_WAVE) 1f + (wave - 50) * 0.04f else 1f
            val bossHp = (spec.hpBase * overchargeMul).toInt()
            val bossShield = (spec.shieldBase * overchargeMul).toInt()
            val escorts = (1 + (wave / 15)).coerceAtMost(3)
            val bossDrone = DroneTarget(
                id = idCounter.incrementAndGet(),
                worldX = 0f,
                worldY = -0.06f,
                zDepth = 0.72f,
                vx = 0.20f,
                vy = 0.04f,
                vz = 0.07f,
                hp = bossHp,
                maxHp = bossHp,
                isBoss = true,
                phase = 0f,
                droneClass = DroneClass.BULWARK,
                bossIndex = spec.index,
                bossNameAr = spec.nameAr,
                shieldHp = bossShield,
                maxShieldHp = bossShield
            )
            val escortList = List(escorts) { idx ->
                val dc = pickDroneClassForWave(wave, idx + 1)
                val angle = wrapAngleRad((idx + 1) * (2f * PI.toFloat() / (escorts + 1)))
                val hp = (dc.baseHp + wave * 10)
                DroneTarget(
                    id = idCounter.incrementAndGet(),
                    worldX = angle,
                    worldY = (Random.nextFloat() * 0.26f - 0.14f),
                    zDepth = 0.56f + Random.nextFloat() * 0.24f,
                    vx = (if (idx % 2 == 0) 1f else -1f) * 0.24f * dc.speedFactor,
                    vy = -0.05f,
                    vz = 0.08f,
                    hp = hp,
                    maxHp = hp,
                    isBoss = false,
                    phase = idx * 1.4f,
                    droneClass = dc,
                    shieldHp = dc.baseShieldHp,
                    maxShieldHp = dc.baseShieldHp
                )
            }
            return listOf(bossDrone) + escortList
        }

        // توزيع الدرونات بزاوية 360° كاملة حول اللاعب داخل الغرفة!
        val count = (3 + (wave / 4)).coerceAtMost(6)
        val hpScale = 1f + (wave - 1) * 0.065f
        return List(count) { idx ->
            val dc = pickDroneClassForWave(wave, idx)
            val baseAngle = wrapAngleRad(idx * (2f * PI.toFloat() / count) + (Random.nextFloat() - 0.5f) * 0.35f)
            val hp = (dc.baseHp * hpScale).toInt()
            val sh = (dc.baseShieldHp * (1f + (wave - 1) * 0.04f)).toInt()
            DroneTarget(
                id = idCounter.incrementAndGet(),
                worldX = baseAngle,
                worldY = Random.nextFloat() * 0.30f - 0.18f,
                zDepth = Random.nextFloat() * 0.48f + 0.40f,
                vx = (if (Random.nextBoolean()) 1f else -1f) * (0.18f + Random.nextFloat() * 0.12f) * dc.speedFactor,
                vy = (if (Random.nextBoolean()) 1f else -1f) * (0.04f + Random.nextFloat() * 0.04f) * dc.speedFactor,
                vz = (if (Random.nextBoolean()) 1f else -1f) * (0.06f + Random.nextFloat() * 0.06f) * dc.speedFactor,
                hp = hp,
                maxHp = hp,
                isBoss = false,
                phase = Random.nextFloat() * 6.28f,
                droneClass = dc,
                shieldHp = sh,
                maxShieldHp = sh
            )
        }
    }

    /**
     * إطلاق النار في الطور الفردي: يطلق الرصاص حصراً نحو النقطة المركزية (RETICLE_CENTER_X/Y).
     * لا توجد أي إصابة عشوائية — يجب وضع النقطة فوق الدرون لإصابته!
     */
    fun fireSoloWeapon() {
        val state = _uiState.value
        if (state.screen != GameScreen.SOLO_BATTLE || state.countdownValue > 0) return
        val blaster = state.selectedBlaster

        if (state.isReloading) return
        if (state.ammoInMag <= 0) {
            soundEngine.playEmptyClick()
            reloadWeapon()
            return
        }
        if (state.isOverheated) {
            soundEngine.playOverheat()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastShotMs < blaster.fireRateMs) return
        lastShotMs = now

        if (blaster.fireMode == FireMode.BURST) {
            viewModelScope.launch {
                repeat(3) { idx ->
                    val s = _uiState.value
                    if (s.screen != GameScreen.SOLO_BATTLE || s.ammoInMag <= 0 || s.isOverheated) return@launch
                    executeSingleSoloShot()
                    if (idx < 2) delay(75L)
                }
            }
        } else {
            executeSingleSoloShot()
        }
    }

    private fun executeSingleSoloShot() {
        val state = _uiState.value
        val blaster = state.selectedBlaster
        val now = System.currentTimeMillis()
        val newAmmo = (state.ammoInMag - 1).coerceAtLeast(0)
        val newHeat = (state.heat + blaster.heatPerShot).coerceAtMost(1f)
        val triggeredOverheat = newHeat >= 0.99f
        if (triggeredOverheat) soundEngine.playOverheat() else soundEngine.playShot(blaster.soundType)

        // السماح بجمع إسقاطات PATCH وL-Bucks بالتصويب وإطلاق النار عليها أيضاً!
        val aimedDrop = state.soloDrops.firstOrNull {
            it.inView && hypot(it.screenXNorm - RETICLE_CENTER_X, it.screenYNorm - RETICLE_CENTER_Y) <= 0.09f
        }
        if (aimedDrop != null) {
            collectRoomDrop(aimedDrop.id)
        }

        // التحقق الصارم من وجود الدرون تحت النقطة المركزية
        val aimedDrone = findAimedDrone(state.soloDrones)
        val isRocket = blaster.fireMode == FireMode.ROCKET
        val perkDmgMul = if (BossCorePerk.FIREPOWER in state.activeBossCorePerks) 1.20f else 1.0f
        val effectiveDmg = (blaster.damage * perkDmgMul).toInt().coerceAtLeast(1)

        // إطلاق رصاصة (أو كريات شوتقن أو صاروخ) من فوهة مسكة السلاح الأولى نحو النقطة المركزية تماماً
        val projectiles = List(blaster.pelletCount) {
            val sx = (Random.nextFloat() * 2f - 1f) * blaster.spreadNorm
            val sy = (Random.nextFloat() * 2f - 1f) * blaster.spreadNorm
            BulletProjectile(
                id = idCounter.incrementAndGet(),
                startXNorm = 0.72f,
                startYNorm = 0.80f,
                targetXNorm = (RETICLE_CENTER_X + sx).coerceIn(0.05f, 0.95f),
                targetYNorm = (RETICLE_CENTER_Y + sy).coerceIn(0.05f, 0.95f),
                speedPerSec = if (isRocket) 2.2f else if (blaster.pelletCount > 1) 5.5f else 6.2f,
                isRocket = isRocket,
                isPellet = blaster.pelletCount > 1,
                colorHex = blaster.bulletColorHex,
                sizeDp = if (isRocket) 9f else if (blaster.pelletCount > 1) 3.8f else 4.8f,
                didHit = aimedDrone != null
            )
        }

        var drones = state.soloDrones
        var wrecks = state.activeWrecks
        var drops = state.soloDrops
        var score = state.soloScore
        var hitAlpha = 0f
        var isKill = false
        var newTexts = state.floatingTexts
        var newFeed = state.killFeed
        var nextBossChoices = state.pendingBossCoreChoices

        // صاروخ Havoc يُلحق ضرراً بمنطقة الانفجار حول النقطة المركزية
        val hitTargets = if (isRocket) {
            drones.filter { it.inView && hypot(it.screenXNorm - RETICLE_CENTER_X, it.screenYNorm - RETICLE_CENTER_Y) <= 0.24f }
        } else {
            listOfNotNull(aimedDrone)
        }

        if (hitTargets.isNotEmpty()) {
            hitAlpha = 1f
            hitTargets.forEach { target ->
                val shieldAbsorb = target.shieldHp.coerceAtMost(effectiveDmg)
                val remainingShield = (target.shieldHp - shieldAbsorb).coerceAtLeast(0)
                val hpDmg = (effectiveDmg - shieldAbsorb).coerceAtLeast(0)
                val remainingHp = target.hp - hpDmg
                val label = when {
                    remainingHp <= 0 -> if (target.isBoss) "سقط ${target.bossNameAr}!" else "تم التدمير!"
                    shieldAbsorb > 0 && remainingShield == 0 -> "تحطّم الدرع!"
                    shieldAbsorb > 0 -> "درع -$shieldAbsorb"
                    else -> "-$hpDmg"
                }
                val txtColor = when {
                    remainingHp <= 0 -> 0xFFFFB800
                    shieldAbsorb > 0 -> 0xFF00F5D4
                    else -> 0xFFFFD166
                }
                newTexts = newTexts + FloatingHitText(
                    id = idCounter.incrementAndGet(),
                    text = label,
                    xNorm = target.screenXNorm,
                    yNorm = (target.screenYNorm - 0.06f).coerceAtLeast(0.12f),
                    colorHex = txtColor
                )
                if (remainingHp <= 0) {
                    isKill = true
                    val pts = if (target.isBoss) 350 + target.bossIndex * 40 else target.droneClass.scoreValue
                    score += pts
                    wrecks = wrecks + createWreckFromDrone(target)
                    drops = drops + spawnDropsForDrone(target, now)
                    drones = drones.filter { it.id != target.id }
                    soundEngine.playElimination()
                    prefs.totalEliminations += 1
                    newFeed = (listOf(
                        KillFeedEntry(
                            idCounter.incrementAndGet(),
                            if (target.isBoss) "سقط الزعيم ${target.bossNameAr}! +$pts" else "تم تدمير ${target.droneClass.labelAr} +$pts",
                            if (target.isBoss) 0xFFFFB800 else target.droneClass.accentColorHex
                        )
                    ) + newFeed).take(4)
                    if (target.isBoss) {
                        val remainingPerks = BossCorePerk.entries.filterNot { it == BossCorePerk.COMPANION_DRONE && state.helperDroneActive }
                        nextBossChoices = remainingPerks.shuffled().take(3)
                    }
                } else {
                    val knockZ = (if (isRocket) -0.14f else -0.045f).coerceAtMost(-0.02f)
                    val knockX = (Random.nextFloat() * 2f - 1f) * (if (isRocket) 0.24f else 0.11f)
                    drones = drones.map {
                        if (it.id == target.id) it.copy(
                            hp = remainingHp,
                            shieldHp = remainingShield,
                            zDepth = (it.zDepth + knockZ * 0.55f).coerceIn(0.34f, 0.98f),
                            vx = (it.vx + knockX).coerceIn(-0.52f, 0.52f),
                            vy = (it.vy - 0.08f).coerceIn(-0.28f, 0.24f),
                            bankAngle = (it.bankAngle + knockX * 85f).coerceIn(-24f, 24f),
                            pitchAngle = -14f,
                            hitFlashUntilMs = now + 140L
                        ) else it
                    }
                    soundEngine.playHitConfirm()
                }
            }
        }

        _uiState.update {
            it.copy(
                ammoInMag = newAmmo,
                heat = newHeat,
                isOverheated = triggeredOverheat || it.isOverheated,
                recoilKick = blaster.recoilKickAmount.coerceIn(0.35f, 1.35f),
                muzzleFlashAlpha = 1f,
                activeBullets = it.activeBullets + projectiles,
                soloDrones = drones,
                activeWrecks = wrecks,
                soloDrops = projectDrops(drops, it.roomYaw, it.roomPitch),
                pendingBossCoreChoices = nextBossChoices,
                soloScore = score,
                aimedDroneId = findAimedDrone(drones)?.id,
                hitMarkerAlpha = if (hitAlpha > 0f) 1f else it.hitMarkerAlpha,
                hitMarkerIsKill = if (hitAlpha > 0f) isKill else it.hitMarkerIsKill,
                floatingTexts = newTexts,
                killFeed = newFeed,
                totalEliminations = prefs.totalEliminations
            )
        }

        if (newAmmo <= 0) reloadWeapon()
    }

    private fun finishSoloMatch(victory: Boolean) {
        stopSoloGame()
        reloadJob?.cancel()
        unregisterGyro()
        val s = _uiState.value
        val earnedXp = (40 + s.soloScore / 10 + s.soloWave * 15).coerceAtMost(360)
        if (victory) prefs.totalWins += 1
        val (leveledUp, boxRarity) = awardXpAndCheckLevel(earnedXp)
        soundEngine.playMatchEnd(victory)

        val localP = PlayerState(
            id = s.playerId,
            name = s.playerName,
            rank = _uiState.value.rank,
            team = Team.ALPHA,
            hp = s.soloHp,
            maxHp = s.soloMaxHp,
            score = s.soloScore,
            eliminations = (s.soloScore / 90).coerceAtLeast(0),
            deaths = if (victory) 0 else 1,
            blasterId = s.selectedBlasterId,
            laserColorHex = s.selectedBlaster.bulletColorHex
        )

        _uiState.update {
            it.copy(
                screen = GameScreen.MATCH_RESULT,
                totalWins = prefs.totalWins,
                lastMatchResult = MatchResultSummary(
                    mode = GameMode.SOLO,
                    victory = victory,
                    winningLabelAr = if (victory) "انتصار!" else "انتهت الجولة",
                    players = listOf(localP),
                    localPlayerId = s.playerId,
                    xpEarned = earnedXp,
                    lootBoxEarnedRarity = boxRarity,
                    soloWaveReached = s.soloWave,
                    soloScore = s.soloScore,
                    leveledUp = leveledUp
                )
            )
        }
    }

    private fun stopSoloGame() {
        soloLoopJob?.cancel()
        soloLoopJob = null
    }

    // ========================== الأدوات التكتيكية الرسمية ==========================

    fun usePowerUp(type: PowerUpType) {
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val charges = state.powerUpCharges[type] ?: 0
        val cdUntil = state.powerUpCooldownUntil[type] ?: 0L
        if (charges <= 0 || now < cdUntil) return

        val updatedCharges = state.powerUpCharges.toMutableMap().apply { put(type, charges - 1) }
        val updatedCooldowns = state.powerUpCooldownUntil.toMutableMap().apply { put(type, now + type.cooldownMs) }

        when (type) {
            PowerUpType.COOLDOWN -> {
                soundEngine.playCooldown()
                reloadJob?.cancel()
                val mag = state.selectedBlaster.magazineSize
                _uiState.update {
                    it.copy(
                        heat = 0f,
                        isOverheated = false,
                        isReloading = false,
                        reloadProgress = 0f,
                        ammoInMag = mag,
                        powerUpCharges = updatedCharges,
                        powerUpCooldownUntil = updatedCooldowns
                    )
                }
            }
            PowerUpType.FLASH_BANG -> {
                soundEngine.playFlashBang()
                _uiState.update { it.copy(powerUpCharges = updatedCharges, powerUpCooldownUntil = updatedCooldowns) }
                if (state.screen == GameScreen.SOLO_BATTLE) {
                    val blasted = state.soloDrones.map {
                        it.copy(
                            hp = (it.hp - 45).coerceAtLeast(1),
                            hitFlashUntilMs = now + 900L,
                            stunnedUntilMs = now + 2600L
                        )
                    }
                    _uiState.update {
                        it.copy(
                            soloDrones = blasted,
                            killFeed = (listOf(KillFeedEntry(idCounter.incrementAndGet(), "قنبلة صاعقة! تم شل الدرونات مؤقتاً", 0xFFFFFFFF)) + it.killFeed).take(4)
                        )
                    }
                } else if (state.screen == GameScreen.LAN_BATTLE) {
                    if (state.isHosting) applyHostPowerUp(state.playerId, PowerUpType.FLASH_BANG)
                    else lanManager.sendPowerUpToHost(PowerUpType.FLASH_BANG)
                }
            }
        }
    }

    // ========================== السيرفر المحلي (المضيف) ==========================

    fun hostLocalRoom() {
        soundEngine.playUiClick()
        lanManager.stopAll()
        val ip = lanManager.getLocalIpAddress()
        val code = lanManager.generateRoomCode()
        val cfg = _uiState.value.matchConfig.let {
            if (it.mode.isTeamMode) it.copy(friendlyFire = false) else it
        }
        val hostPlayer = PlayerState(
            id = _uiState.value.playerId,
            name = _uiState.value.playerName,
            rank = _uiState.value.rank,
            team = if (cfg.mode.isTeamMode) Team.ALPHA else Team.NONE,
            hp = cfg.maxHp,
            maxHp = cfg.maxHp,
            isHost = true,
            blasterId = _uiState.value.selectedBlasterId,
            laserColorHex = _uiState.value.selectedBlaster.bulletColorHex,
            slotNumber = 1,
            trackingModeName = _uiState.value.trackingModeName
        )

        val res = lanManager.startHostServer(
            LanNetworkManager.BeaconInfo(
                hostName = _uiState.value.playerName,
                roomCode = code,
                mode = cfg.mode,
                playerCount = 1,
                maxPlayers = cfg.maxPlayers,
                isStarted = false
            )
        )

        if (res.isSuccess) {
            _uiState.update {
                it.copy(
                    screen = GameScreen.HOST_LOBBY,
                    isHosting = true,
                    isConnectedToHost = true,
                    hostIp = res.getOrDefault(ip),
                    roomCode = code,
                    lanPlayers = listOf(hostPlayer),
                    lanTimeRemainingSec = cfg.durationSec
                )
            }
            broadcastCurrentHostState(matchActive = false)
        } else {
            showToast("تعذر إنشاء الغرفة المحلية.")
        }
    }

    fun updateMatchConfig(transform: (MatchConfig) -> MatchConfig) {
        if (!_uiState.value.isHosting) return
        soundEngine.playUiClick()
        val rawCfg = transform(_uiState.value.matchConfig)
        val newCfg = if (rawCfg.mode.isTeamMode) rawCfg.copy(friendlyFire = false) else rawCfg
        val sortedExisting = _uiState.value.lanPlayers.take(newCfg.maxPlayers)
        val updatedPlayers = assignBalancedTeamsAndSlots(sortedExisting, newCfg)

        _uiState.update {
            it.copy(
                matchConfig = newCfg,
                lanPlayers = updatedPlayers,
                lanTimeRemainingSec = newCfg.durationSec
            )
        }
        updateBeacon(matchActive = false)
        broadcastCurrentHostState(matchActive = false)
    }

    private fun assignBalancedTeamsAndSlots(players: List<PlayerState>, cfg: MatchConfig): List<PlayerState> {
        var alphaCount = 0
        var bravoCount = 0
        val maxPerTeam = (cfg.maxPlayers / 2).coerceAtLeast(1)
        val usedSlots = mutableSetOf<Int>()
        return players.mapIndexed { idx, p ->
            val slot = if (p.slotNumber in 1..8 && p.slotNumber !in usedSlots) {
                p.slotNumber
            } else {
                (1..8).firstOrNull { it !in usedSlots } ?: (idx + 1)
            }
            usedSlots.add(slot)
            val team = if (cfg.mode.isTeamMode) {
                when {
                    p.team == Team.ALPHA && alphaCount < maxPerTeam -> {
                        alphaCount++; Team.ALPHA
                    }
                    p.team == Team.BRAVO && bravoCount < maxPerTeam -> {
                        bravoCount++; Team.BRAVO
                    }
                    alphaCount <= bravoCount -> {
                        alphaCount++; Team.ALPHA
                    }
                    else -> {
                        bravoCount++; Team.BRAVO
                    }
                }
            } else {
                Team.NONE
            }
            p.copy(team = team, slotNumber = slot, maxHp = cfg.maxHp, hp = cfg.maxHp)
        }
    }

    fun togglePlayerTeam(targetId: String) {
        soundEngine.playUiClick()
        val s = _uiState.value
        if (!s.isHosting) {
            if (targetId == s.playerId) lanManager.sendTeamToggleToHost()
            return
        }
        if (!s.matchConfig.mode.isTeamMode) return
        val maxPerTeam = (s.matchConfig.maxPlayers / 2).coerceAtLeast(1)
        val targetPlayer = s.lanPlayers.find { it.id == targetId } ?: return
        val desiredTeam = if (targetPlayer.team == Team.ALPHA) Team.BRAVO else Team.ALPHA
        val countOnDesired = s.lanPlayers.count { it.team == desiredTeam }
        if (countOnDesired >= maxPerTeam) {
            showToast("فريق ${desiredTeam.labelAr} مكتمل ($maxPerTeam/$maxPerTeam)")
            return
        }
        val updated = s.lanPlayers.map { p ->
            if (p.id == targetId) p.copy(team = desiredTeam) else p
        }
        _uiState.update { it.copy(lanPlayers = updated) }
        broadcastCurrentHostState(matchActive = false)
    }

    fun startLanMatchFromHost() {
        val s = _uiState.value
        if (!s.isHosting) return
        if (s.lanPlayers.size < 2) {
            showToast("يلزم انضمام لاعب واحد على الأقل لبدء الجولة.")
            return
        }
        val weapon = s.selectedBlaster
        val resetPlayers = s.lanPlayers.map {
            it.copy(
                hp = s.matchConfig.maxHp,
                maxHp = s.matchConfig.maxHp,
                score = 0,
                eliminations = 0,
                deaths = 0,
                isEliminated = false,
                respawnRemainingSec = 0,
                isFlashed = false,
                flashUntilMs = 0L
            )
        }
        registerGyro()
        _uiState.update {
            it.copy(
                screen = GameScreen.LAN_BATTLE,
                lanPlayers = resetPlayers,
                lanTimeRemainingSec = s.matchConfig.durationSec,
                ammoInMag = weapon.magazineSize,
                isReloading = false,
                reloadProgress = 0f,
                roomYaw = 0f,
                roomPitch = 0f,
                activeBullets = emptyList(),
                activeImpacts = emptyList(),
                powerUpCharges = buildStartingCharges(),
                powerUpCooldownUntil = emptyMap(),
                heat = 0f,
                isOverheated = false,
                killFeed = emptyList(),
                countdownValue = 3
            )
        }
        startLanMarkerLoop()
        updateBeacon(matchActive = true)
        broadcastCurrentHostState(matchActive = true)
        lanManager.broadcastMatchStart(3)

        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (c in 3 downTo 1) {
                soundEngine.playCountdown(false)
                _uiState.update { it.copy(countdownValue = c) }
                delay(820)
            }
            soundEngine.playCountdown(true)
            _uiState.update { it.copy(countdownValue = 0) }
            runLanHostLoop()
        }
    }

    private fun startLanMarkerLoop() {
        // تم حذف علامات الأسماء الوهمية بالكامل — يُستخدم هذا المؤقت فقط لبث زاوية اتجاه/موقع الجهاز
        // لباقي اللاعبين لدعم المسار المكاني ARCore ومسار البوصلة النسبية الإبداعي!
        lanMarkerJob?.cancel()
        lanMarkerJob = viewModelScope.launch {
            while (true) {
                delay(180L)
                val s = _uiState.value
                if (s.screen != GameScreen.LAN_BATTLE) break
                val headingDeg = ((Math.toDegrees(s.roomYaw.toDouble()).toFloat() % 360f) + 360f) % 360f
                val localP = s.localLanPlayer
                if (s.isHosting) {
                    val updated = s.lanPlayers.map { p ->
                        if (p.id == s.playerId) p.copy(headingDeg = headingDeg, trackingModeName = s.trackingModeName) else p
                    }
                    _uiState.update { it.copy(lanPlayers = updated, lanRoomMarkers = emptyList()) }
                    broadcastCurrentHostState(matchActive = true)
                } else if (s.isConnectedToHost && localP != null) {
                    lanManager.sendPoseToHost(localP.poseX, localP.poseY, localP.poseZ, headingDeg, s.trackingModeName)
                }
            }
        }
        _uiState.update { it.copy(lanRoomMarkers = emptyList(), aimedLanEnemyId = null, aimedLanSlotNumber = 0, personSight = PersonSightResult()) }
    }

    private fun stopLanMarkerLoop() {
        lanMarkerJob?.cancel()
        lanMarkerJob = null
    }

    private fun runLanHostLoop() {
        lanHostTickJob?.cancel()
        lanHostTickJob = viewModelScope.launch {
            var secAccum = 0L
            while (true) {
                delay(250L)
                secAccum += 250L
                val now = System.currentTimeMillis()
                val s = _uiState.value
                if (!s.isHosting || s.screen != GameScreen.LAN_BATTLE) break

                var timeRem = s.lanTimeRemainingSec
                val isOneSecond = secAccum >= 1000L
                if (isOneSecond) {
                    secAccum = 0L
                    timeRem = (timeRem - 1).coerceAtLeast(0)
                }

                var changed = isOneSecond
                val updated = s.lanPlayers.map { p ->
                    val flashed = now < p.flashUntilMs
                    var isElim = p.isEliminated
                    var respawnRem = p.respawnRemainingSec
                    var hp = p.hp
                    if (isElim && isOneSecond) {
                        respawnRem = (respawnRem - 1).coerceAtLeast(0)
                        if (respawnRem == 0) {
                            isElim = false
                            hp = p.maxHp
                        }
                        changed = true
                    }
                    if (flashed != p.isFlashed) changed = true
                    p.copy(isFlashed = flashed, isEliminated = isElim, respawnRemainingSec = respawnRem, hp = hp)
                }

                _uiState.update { it.copy(lanPlayers = updated, lanTimeRemainingSec = timeRem) }
                if (changed) broadcastCurrentHostState(matchActive = true)
                if (timeRem <= 0) {
                    endLanMatchFromHost()
                    break
                }
            }
        }
    }

    private fun processHostHit(
        shooterId: String,
        targetId: String?,
        damage: Int,
        colorHex: Long,
        coverClear: Boolean = true,
        sightLocked: Boolean = true,
        visibilityScore: Float = 1f
    ) {
        val s = _uiState.value
        if (targetId == null || shooterId == targetId) return
        // تحقق السيرفر المضيف الصارم: منع اختراق الجدران ومنع إصابة أشخاص غير لاعبين أو بدون قفل واضح
        if (!coverClear || !sightLocked || visibilityScore < 0.45f) return

        val shooter = s.lanPlayers.find { it.id == shooterId } ?: return
        val victim = s.lanPlayers.find { it.id == targetId } ?: return
        if (shooter.isEliminated || victim.isEliminated) return
        if (s.matchConfig.mode.isTeamMode && shooter.team == victim.team) return

        val newHp = (victim.hp - damage).coerceAtLeast(0)
        val killed = newHp <= 0
        val updatedPlayers = s.lanPlayers.map { p ->
            when (p.id) {
                victim.id -> if (killed) p.copy(
                    hp = 0,
                    isEliminated = true,
                    respawnRemainingSec = s.matchConfig.respawnSec,
                    deaths = p.deaths + 1,
                    lastHitTimeMs = System.currentTimeMillis()
                ) else p.copy(hp = newHp, lastHitTimeMs = System.currentTimeMillis())
                shooter.id -> if (killed) p.copy(eliminations = p.eliminations + 1, score = p.score + 100) else p.copy(score = p.score + 15)
                else -> p
            }
        }

        _uiState.update { it.copy(lanPlayers = updatedPlayers) }
        emitCombatEvent(
            JSONObject().apply {
                put("type", "EVENT")
                put("event", if (killed) "KILL" else "HIT")
                put("shooterId", shooterId)
                put("shooterName", shooter.name)
                put("targetId", targetId)
                put("targetName", victim.name)
                put("damage", damage)
                put("colorHex", colorHex)
            }
        )
        broadcastCurrentHostState(matchActive = true)
    }

    private fun applyHostPowerUp(senderId: String, type: PowerUpType) {
        if (type != PowerUpType.FLASH_BANG) return
        val s = _uiState.value
        val sender = s.lanPlayers.find { it.id == senderId } ?: return
        val now = System.currentTimeMillis()
        val updated = s.lanPlayers.map { p ->
            val isEnemy = p.id != senderId && (!s.matchConfig.mode.isTeamMode || p.team != sender.team)
            if (isEnemy) p.copy(isFlashed = true, flashUntilMs = now + 3000L) else p
        }
        _uiState.update { it.copy(lanPlayers = updated) }
        emitCombatEvent(
            JSONObject().apply {
                put("type", "EVENT")
                put("event", "POWERUP")
                put("senderName", sender.name)
                put("senderId", senderId)
                put("powerUp", type.name)
            }
        )
        broadcastCurrentHostState(matchActive = true)
    }

    private fun emitCombatEvent(event: JSONObject) {
        lanManager.broadcastCombatEvent(event)
        handleLocalCombatEvent(event)
    }

    private fun endLanMatchFromHost() {
        stopLanHostLoop()
        stopLanMarkerLoop()
        unregisterGyro()
        val s = _uiState.value
        val winnerLabel = when {
            s.matchConfig.mode.isTeamMode -> when {
                s.alphaScore > s.bravoScore -> "فوز فريق ألفا!"
                s.bravoScore > s.alphaScore -> "فوز فريق برافو!"
                else -> "تعادل!"
            }
            else -> {
                val top = s.lanPlayers.maxByOrNull { it.eliminations }
                if (top != null) "فوز ${top.name}!" else "انتهت الجولة"
            }
        }
        updateBeacon(matchActive = false)
        lanManager.broadcastMatchEnd(winnerLabel)
        presentLanResult(winnerLabel)
    }

    private fun stopLanHostLoop() {
        lanHostTickJob?.cancel()
        lanHostTickJob = null
    }

    private fun updateBeacon(matchActive: Boolean) {
        val s = _uiState.value
        lanManager.updateBeaconInfo(
            LanNetworkManager.BeaconInfo(
                hostName = s.playerName,
                roomCode = s.roomCode,
                mode = s.matchConfig.mode,
                playerCount = s.lanPlayers.size,
                maxPlayers = s.matchConfig.maxPlayers,
                isStarted = matchActive
            )
        )
    }

    private fun broadcastCurrentHostState(matchActive: Boolean) {
        val s = _uiState.value
        lanManager.broadcastStateSnapshot(
            players = s.lanPlayers,
            config = s.matchConfig,
            timeRemainingSec = s.lanTimeRemainingSec,
            matchActive = matchActive,
            roomCode = s.roomCode,
            hostName = s.playerName
        )
    }

    // ========================== إجراءات اللاعب ==========================

    fun startSearchingRooms() {
        _uiState.update { it.copy(connectionStatusMessage = "جاري البحث عن غرف على نفس الواي فاي / الهوتسبوت...") }
        lanManager.startRoomDiscovery()
    }

    fun joinRoom(ip: String, port: Int = LanNetworkManager.TCP_PORT) {
        soundEngine.playUiClick()
        _uiState.update { it.copy(connectionStatusMessage = "جاري الاتصال بـ $ip...") }
        val s = _uiState.value
        lanManager.joinRoomByIp(
            ip = ip,
            port = port,
            playerId = s.playerId,
            playerName = s.playerName,
            rank = s.rank,
            blasterId = s.selectedBlasterId,
            laserColorHex = s.selectedBlaster.bulletColorHex
        )
    }

    /**
     * إطلاق النار في اللعب الجماعي: الرصاص يتجه للنقطة المركزية فقط ولا يُصيب الخصم
     * إلا إذا كانت النقطة المركزية موجّهة مباشرة نحو لونه أو علامته في الغرفة.
     */
    fun fireLanWeapon() {
        val state = _uiState.value
        if (state.screen != GameScreen.LAN_BATTLE || state.countdownValue > 0) return
        val local = state.localLanPlayer
        if (local?.isEliminated == true) return
        val blaster = state.selectedBlaster

        if (state.isReloading) return
        if (state.ammoInMag <= 0) {
            soundEngine.playEmptyClick()
            reloadWeapon()
            return
        }
        if (state.isOverheated) {
            soundEngine.playOverheat()
            return
        }

        val now = System.currentTimeMillis()
        if (now - lastShotMs < blaster.fireRateMs) return
        lastShotMs = now

        if (blaster.fireMode == FireMode.BURST) {
            viewModelScope.launch {
                repeat(3) { idx ->
                    val s = _uiState.value
                    if (s.screen != GameScreen.LAN_BATTLE || s.ammoInMag <= 0 || s.isOverheated) return@launch
                    executeSingleLanShot()
                    if (idx < 2) delay(75L)
                }
            }
        } else {
            executeSingleLanShot()
        }
    }

    private fun executeSingleLanShot() {
        val state = _uiState.value
        val blaster = state.selectedBlaster
        val now = System.currentTimeMillis()
        val newAmmo = (state.ammoInMag - 1).coerceAtLeast(0)
        val newHeat = (state.heat + blaster.heatPerShot).coerceAtMost(1f)
        val triggeredOverheat = newHeat >= 0.99f
        if (triggeredOverheat) soundEngine.playOverheat() else soundEngine.playShot(blaster.soundType)

        // منع صارم لاختراق الجدران + فترة سماح 260ms بعد الاختباء خلف جدار + منع استغلال الأشخاص غير المشاركين
        val sight = state.personSight
        val recentlyBehindCover = (now - lastBlockedCoverMs) < 260L
        val blockedByCover = sight.status == ReticleTargetStatus.BLOCKED_COVER ||
            recentlyBehindCover ||
            (sight.hasBox && sight.visibilityScore < 0.45f)
        val sightLocked = sight.status == ReticleTargetStatus.BODY_LOCKED || sight.status == ReticleTargetStatus.HEAD_LOCKED
        val candidateEnemy = state.lanPlayers.find { it.id == state.aimedLanEnemyId }
        val localTeam = state.localLanPlayer?.team
        val validRegisteredOpponent = candidateEnemy != null &&
            candidateEnemy.id != state.playerId &&
            !candidateEnemy.isEliminated &&
            (!state.matchConfig.mode.isTeamMode || (localTeam != null && candidateEnemy.team != localTeam))
        val targetId = if (!blockedByCover && sightLocked && sight.visibilityScore >= 0.45f && validRegisteredOpponent) {
            candidateEnemy?.id
        } else null
        val isHeadshot = sight.status == ReticleTargetStatus.HEAD_LOCKED && targetId != null
        val appliedDamage = if (isHeadshot) (blaster.damage * 1.35f).toInt() else blaster.damage
        val isRocket = blaster.fireMode == FireMode.ROCKET

        val projectiles = List(blaster.pelletCount) {
            val sx = (Random.nextFloat() * 2f - 1f) * blaster.spreadNorm
            val sy = (Random.nextFloat() * 2f - 1f) * blaster.spreadNorm
            BulletProjectile(
                id = idCounter.incrementAndGet(),
                startXNorm = 0.54f,
                startYNorm = 0.80f,
                targetXNorm = (RETICLE_CENTER_X + sx).coerceIn(0.05f, 0.95f),
                targetYNorm = (RETICLE_CENTER_Y + sy).coerceIn(0.05f, 0.95f),
                speedPerSec = if (isRocket) 2.2f else if (blaster.pelletCount > 1) 5.5f else 6.2f,
                isRocket = isRocket,
                isPellet = blaster.pelletCount > 1,
                colorHex = if (blockedByCover) 0xFFFFB800 else blaster.bulletColorHex,
                sizeDp = if (isRocket) 9f else if (blaster.pelletCount > 1) 3.8f else 4.8f,
                didHit = targetId != null
            )
        }

        val extraTexts = when {
            blockedByCover -> listOf(
                FloatingHitText(
                    id = idCounter.incrementAndGet(),
                    text = "محجوب بحاجز!",
                    xNorm = RETICLE_CENTER_X,
                    yNorm = RETICLE_CENTER_Y - 0.08f,
                    colorHex = 0xFFFFB800
                )
            )
            isHeadshot -> listOf(
                FloatingHitText(
                    id = idCounter.incrementAndGet(),
                    text = "رأس! -$appliedDamage",
                    xNorm = RETICLE_CENTER_X,
                    yNorm = RETICLE_CENTER_Y - 0.08f,
                    colorHex = 0xFFFF3B30
                )
            )
            else -> emptyList()
        }

        _uiState.update {
            it.copy(
                ammoInMag = newAmmo,
                heat = newHeat,
                isOverheated = triggeredOverheat || it.isOverheated,
                recoilKick = blaster.recoilKickAmount.coerceIn(0.35f, 1.35f),
                muzzleFlashAlpha = 1f,
                activeBullets = it.activeBullets + projectiles,
                floatingTexts = if (extraTexts.isEmpty()) it.floatingTexts else it.floatingTexts + extraTexts
            )
        }

        if (targetId != null) {
            if (state.isHosting) {
                processHostHit(
                    shooterId = state.playerId,
                    targetId = targetId,
                    damage = appliedDamage,
                    colorHex = blaster.bulletColorHex,
                    coverClear = !blockedByCover,
                    sightLocked = sightLocked,
                    visibilityScore = sight.visibilityScore
                )
            } else {
                lanManager.sendShotToHost(
                    targetId = targetId,
                    damage = appliedDamage,
                    colorHex = blaster.bulletColorHex,
                    coverClear = !blockedByCover,
                    sightLocked = sightLocked,
                    visibilityScore = sight.visibilityScore
                )
            }
        }

        if (newAmmo <= 0) reloadWeapon()
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        soundEngine.playUiClick()
        showToast("تم نسخ: $text")
    }

    // ========================== استجابات الشبكة المحلية ==========================

    override fun onRoomsUpdated(rooms: List<DiscoveredRoom>) {
        _uiState.update { it.copy(discoveredRooms = rooms) }
    }

    override fun onClientConnectedToHost(hostIp: String) {
        _uiState.update {
            it.copy(
                isConnectedToHost = true,
                isHosting = false,
                hostIp = hostIp,
                connectionStatusMessage = "متصل بالغرفة ($hostIp)"
            )
        }
        soundEngine.playUiClick()
    }

    override fun onClientConnectionFailed(reasonAr: String) {
        _uiState.update { it.copy(isConnectedToHost = false, connectionStatusMessage = reasonAr) }
    }

    override fun onClientDisconnected() {
        _uiState.update { state ->
            if (state.screen == GameScreen.LAN_BATTLE || state.screen == GameScreen.JOIN_LOBBY) {
                state.copy(isConnectedToHost = false, connectionStatusMessage = "انقطع الاتصال بالمضيف.")
            } else state
        }
    }

    override fun onServerStateReceived(
        players: List<PlayerState>,
        config: MatchConfig,
        timeRemainingSec: Int,
        matchActive: Boolean,
        roomCode: String,
        hostName: String
    ) {
        _uiState.update {
            it.copy(
                lanPlayers = players,
                matchConfig = config,
                lanTimeRemainingSec = timeRemainingSec,
                roomCode = roomCode,
                lanStatusBanner = hostName
            )
        }
    }

    override fun onMatchStartedFromHost(countdownSec: Int) {
        registerGyro()
        val weapon = _uiState.value.selectedBlaster
        _uiState.update {
            it.copy(
                screen = GameScreen.LAN_BATTLE,
                ammoInMag = weapon.magazineSize,
                isReloading = false,
                reloadProgress = 0f,
                roomYaw = 0f,
                roomPitch = 0f,
                activeBullets = emptyList(),
                activeImpacts = emptyList(),
                powerUpCharges = buildStartingCharges(),
                powerUpCooldownUntil = emptyMap(),
                heat = 0f,
                isOverheated = false,
                killFeed = emptyList(),
                countdownValue = countdownSec
            )
        }
        startLanMarkerLoop()
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (c in countdownSec downTo 1) {
                soundEngine.playCountdown(false)
                _uiState.update { it.copy(countdownValue = c) }
                delay(820)
            }
            soundEngine.playCountdown(true)
            _uiState.update { it.copy(countdownValue = 0) }
        }
    }

    override fun onMatchEndedFromHost(winnerLabelAr: String) {
        stopLanMarkerLoop()
        unregisterGyro()
        presentLanResult(winnerLabelAr)
    }

    override fun onCombatEventReceived(event: JSONObject) {
        handleLocalCombatEvent(event)
    }

    private fun handleLocalCombatEvent(event: JSONObject) {
        val state = _uiState.value
        val myId = state.playerId
        when (event.optString("event")) {
            "HIT" -> {
                val shooterId = event.optString("shooterId")
                val targetId = event.optString("targetId")
                val dmg = event.optInt("damage", 15)
                if (shooterId == myId) {
                    soundEngine.playHitConfirm()
                    _uiState.update {
                        it.copy(
                            hitMarkerAlpha = 1f,
                            hitMarkerIsKill = false,
                            floatingTexts = it.floatingTexts + FloatingHitText(
                                idCounter.incrementAndGet(), "-$dmg", RETICLE_CENTER_X, RETICLE_CENTER_Y - 0.06f, 0xFFFFD166
                            )
                        )
                    }
                } else if (targetId == myId) {
                    soundEngine.playTakeDamage()
                    // تأكيد الإصابة الفيزيائي متعدد القنوات (فلاش إن وجد + وميض شاشة بلون اللاعب + نبضة صوتية في الغرفة للأجهزة بدون مصباح!)
                    HitFlashBeacon.pulse(getApplication(), viewModelScope)
                    soundEngine.playPhysicalRoomBeacon()
                    _uiState.update { it.copy(damageFlashAlpha = 0.8f, hitBeaconAlpha = 1f) }
                }
            }
            "KILL" -> {
                val shooterId = event.optString("shooterId")
                val targetId = event.optString("targetId")
                val entry = KillFeedEntry(
                    idCounter.incrementAndGet(),
                    "${event.optString("shooterName")} → ${event.optString("targetName")}",
                    0xFFFF9F1C
                )
                if (shooterId == myId) {
                    soundEngine.playElimination()
                    prefs.totalEliminations += 1
                    _uiState.update {
                        it.copy(
                            hitMarkerAlpha = 1f,
                            hitMarkerIsKill = true,
                            totalEliminations = prefs.totalEliminations,
                            killFeed = (listOf(entry) + it.killFeed).take(5)
                        )
                    }
                } else if (targetId == myId) {
                    soundEngine.playTakeDamage()
                    HitFlashBeacon.pulse(getApplication(), viewModelScope)
                    soundEngine.playPhysicalRoomBeacon()
                    _uiState.update {
                        it.copy(
                            damageFlashAlpha = 0.95f,
                            hitBeaconAlpha = 1f,
                            killFeed = (listOf(entry) + it.killFeed).take(5)
                        )
                    }
                } else {
                    _uiState.update { it.copy(killFeed = (listOf(entry) + it.killFeed).take(5)) }
                }
            }
            "POWERUP" -> {
                if (event.optString("senderId") != myId) soundEngine.playFlashBang()
                val entry = KillFeedEntry(
                    idCounter.incrementAndGet(),
                    "${event.optString("senderName")} استخدم قنبلة صاعقة!",
                    0xFFFFFFFF
                )
                _uiState.update { it.copy(killFeed = (listOf(entry) + it.killFeed).take(5)) }
            }
        }
    }

    private fun presentLanResult(winnerLabelAr: String) {
        val s = _uiState.value
        val local = s.localLanPlayer
        val won = when {
            s.matchConfig.mode.isTeamMode -> (local?.team == Team.ALPHA && s.alphaScore >= s.bravoScore) ||
                (local?.team == Team.BRAVO && s.bravoScore >= s.alphaScore)
            else -> s.lanPlayers.maxByOrNull { it.eliminations }?.id == s.playerId
        }
        if (won) prefs.totalWins += 1

        s.lanPlayers.filter { it.id != s.playerId }.forEach { opp ->
            val oppWon = when {
                s.matchConfig.mode.isTeamMode -> (opp.team == Team.ALPHA && s.alphaScore > s.bravoScore) ||
                    (opp.team == Team.BRAVO && s.bravoScore > s.alphaScore)
                else -> s.lanPlayers.maxByOrNull { it.eliminations }?.id == opp.id
            }
            prefs.recordLanOpponent(opp.id, opp.name, if (oppWon) 1 else 0, opp.eliminations)
        }

        val xpEarned = (if (won) 120 else 65) + ((local?.eliminations ?: 0) * 20)
        val (leveledUp, boxRarity) = awardXpAndCheckLevel(xpEarned)
        soundEngine.playMatchEnd(won)

        _uiState.update {
            it.copy(
                screen = GameScreen.MATCH_RESULT,
                totalWins = prefs.totalWins,
                lastMatchResult = MatchResultSummary(
                    mode = s.matchConfig.mode,
                    victory = won,
                    winningLabelAr = winnerLabelAr,
                    players = s.lanPlayers.sortedByDescending { p -> p.eliminations },
                    localPlayerId = s.playerId,
                    xpEarned = xpEarned,
                    lootBoxEarnedRarity = boxRarity,
                    leveledUp = leveledUp
                )
            )
        }
    }

    fun returnToLobbyAfterMatch() {
        val s = _uiState.value
        if (s.isHosting) _uiState.update { it.copy(screen = GameScreen.HOST_LOBBY) }
        else if (s.isConnectedToHost) _uiState.update { it.copy(screen = GameScreen.JOIN_LOBBY) }
        else navigateHome()
    }

    override fun onHostReceiveClientJoin(clientId: String, name: String, rank: Int, blasterId: String, laserColorHex: Long) {
        val s = _uiState.value
        val previous = s.lanPlayers.find { it.id == clientId }
        val existing = s.lanPlayers.filter { it.id != clientId }
        if (previous == null && existing.size >= s.matchConfig.maxPlayers) return

        val team = if (s.matchConfig.mode.isTeamMode) {
            val maxPerTeam = (s.matchConfig.maxPlayers / 2).coerceAtLeast(1)
            val alpha = existing.count { it.team == Team.ALPHA }
            val bravo = existing.count { it.team == Team.BRAVO }
            when {
                previous != null && previous.team != Team.NONE -> previous.team
                bravo < alpha && bravo < maxPerTeam -> Team.BRAVO
                alpha < maxPerTeam -> Team.ALPHA
                else -> Team.BRAVO
            }
        } else Team.NONE

        val usedSlots = existing.map { it.slotNumber }.toSet()
        val nextSlot = if (previous != null && previous.slotNumber in 1..8 && previous.slotNumber !in usedSlots) {
            previous.slotNumber
        } else {
            (1..8).firstOrNull { it !in usedSlots } ?: (existing.size + 1)
        }

        val newPlayer = PlayerState(
            id = clientId,
            name = name,
            rank = rank,
            team = team,
            hp = s.matchConfig.maxHp,
            maxHp = s.matchConfig.maxHp,
            blasterId = blasterId,
            laserColorHex = laserColorHex,
            slotNumber = nextSlot
        )
        _uiState.update { it.copy(lanPlayers = (existing + newPlayer).sortedBy { p -> p.slotNumber }) }
        updateBeacon(matchActive = s.screen == GameScreen.LAN_BATTLE)
        broadcastCurrentHostState(matchActive = s.screen == GameScreen.LAN_BATTLE)
        showToast(if (previous != null) "عاد $name إلى الغرفة (#$nextSlot)" else "انضم $name (#$nextSlot) إلى الغرفة")
    }

    override fun onHostReceiveClientLeave(clientId: String) {
        val s = _uiState.value
        _uiState.update { it.copy(lanPlayers = s.lanPlayers.filter { p -> p.id != clientId }) }
        updateBeacon(matchActive = s.screen == GameScreen.LAN_BATTLE)
        broadcastCurrentHostState(matchActive = s.screen == GameScreen.LAN_BATTLE)
    }

    override fun onHostReceiveClientShot(
        shooterId: String,
        targetId: String?,
        damage: Int,
        colorHex: Long,
        coverClear: Boolean,
        sightLocked: Boolean,
        visibilityScore: Float
    ) {
        processHostHit(shooterId, targetId, damage, colorHex, coverClear, sightLocked, visibilityScore)
    }

    override fun onHostReceiveClientPowerUp(senderId: String, powerUp: PowerUpType) {
        applyHostPowerUp(senderId, powerUp)
    }

    override fun onHostReceiveClientTeamToggle(clientId: String) {
        togglePlayerTeam(clientId)
    }

    override fun onHostReceiveClientLoadoutUpdate(clientId: String, blasterId: String, laserColorHex: Long) {
        val updated = _uiState.value.lanPlayers.map {
            if (it.id == clientId) it.copy(blasterId = blasterId, laserColorHex = laserColorHex) else it
        }
        _uiState.update { it.copy(lanPlayers = updated) }
        broadcastCurrentHostState(matchActive = _uiState.value.screen == GameScreen.LAN_BATTLE)
    }

    override fun onHostReceiveClientPose(
        clientId: String,
        x: Float,
        y: Float,
        z: Float,
        headingDeg: Float,
        trackingModeName: String
    ) {
        val updated = _uiState.value.lanPlayers.map {
            if (it.id == clientId) it.copy(
                poseX = x,
                poseY = y,
                poseZ = z,
                headingDeg = headingDeg,
                trackingModeName = trackingModeName
            ) else it
        }
        _uiState.update { it.copy(lanPlayers = updated) }
    }

    override fun onHostReceiveClientOutfitSig(clientId: String, outfitSigCompact: String) {
        val updated = _uiState.value.lanPlayers.map {
            if (it.id == clientId) it.copy(outfitSigCompact = outfitSigCompact) else it
        }
        _uiState.update { it.copy(lanPlayers = updated) }
        broadcastCurrentHostState(matchActive = _uiState.value.screen == GameScreen.LAN_BATTLE)
    }

    // ========================== اختيار السلاح والتجهيزات ==========================

    fun selectBlaster(blasterId: String) {
        val s = _uiState.value
        if (blasterId !in s.unlockedBlasterIds) {
            soundEngine.playUiDenied()
            showToast("يُفتح هذا السلاح من صناديق الغنائم")
            return
        }
        val base = LightWarsCatalog.blasterById(blasterId)
        val effective = GunsmithCatalog.applyCustomization(base, s.customization)
        prefs.selectedBlasterId = blasterId
        soundEngine.playShot(effective.soundType)
        reloadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedBlasterId = blasterId,
                ammoInMag = effective.magazineSize,
                isReloading = false,
                reloadProgress = 0f
            )
        }
        if (s.isConnectedToHost && !s.isHosting) lanManager.sendLoadoutToHost(blasterId, effective.bulletColorHex)
    }

    fun equipGunsmithItem(slot: AttachmentSlot, itemId: String) {
        val s = _uiState.value
        val item = GunsmithCatalog.itemById(itemId) ?: return
        if (item.slot != slot) return
        if (!GunsmithCatalog.isUnlocked(item, s.unlockedCosmetics, s.level)) {
            soundEngine.playUiDenied()
            showToast("يُفتح عند المستوى ${item.requiredLevel} أو من تذكرة الموسم")
            return
        }
        val updatedCustom = s.customization.withSlot(slot, itemId)
        prefs.blasterCustomization = updatedCustom
        val effective = GunsmithCatalog.applyCustomization(LightWarsCatalog.blasterById(s.selectedBlasterId), updatedCustom)
        soundEngine.playUiConfirm()
        _uiState.update {
            it.copy(
                customization = updatedCustom,
                ammoInMag = effective.magazineSize,
                isReloading = false,
                reloadProgress = 0f
            )
        }
        if (s.isConnectedToHost && !s.isHosting) {
            lanManager.sendLoadoutToHost(s.selectedBlasterId, effective.bulletColorHex)
        }
        showToast("تم تركيب: ${item.nameAr}")
    }

    fun resetGunsmithToFactory() {
        val s = _uiState.value
        val defaultCustom = BlasterCustomization()
        prefs.blasterCustomization = defaultCustom
        val effective = GunsmithCatalog.applyCustomization(LightWarsCatalog.blasterById(s.selectedBlasterId), defaultCustom)
        soundEngine.playUiClick()
        _uiState.update {
            it.copy(
                customization = defaultCustom,
                ammoInMag = effective.magazineSize,
                isReloading = false,
                reloadProgress = 0f
            )
        }
        showToast("تمت استعادة إعدادات المصنع للسلاح")
    }

    fun claimSeasonTier(tierNumber: Int) {
        val s = _uiState.value
        val tier = SeasonPassCatalog.tiers.find { it.tier == tierNumber } ?: return
        if (tierNumber in s.claimedSeasonTiers) return
        if (s.level < tier.requiredLevel) {
            soundEngine.playUiDenied()
            showToast("يتطلب الوصول للمستوى ${tier.requiredLevel}")
            return
        }

        val updatedClaimed = s.claimedSeasonTiers + tierNumber
        prefs.claimedSeasonTiers = updatedClaimed

        var newBoxes = prefs.pendingLootBoxes
        var newCosmetics = prefs.unlockedCosmetics
        var newBlasters = prefs.unlockedBlasters
        var newFlash = prefs.extraFlashBangCharges
        var newCooldown = prefs.extraCooldownCharges
        var newXp = prefs.xp
        var newLevel = prefs.level

        tier.lootRarity?.let { newBoxes = newBoxes + it }
        tier.cosmeticItemId?.let { newCosmetics = newCosmetics + it }
        tier.blasterId?.let { newBlasters = newBlasters + it }
        if (tier.flashChargesAdd > 0) newFlash += tier.flashChargesAdd
        if (tier.cooldownChargesAdd > 0) newCooldown += tier.cooldownChargesAdd
        if (tier.xpBonus > 0) {
            newXp += tier.xpBonus
            while (newXp >= 150 + (newLevel - 1) * 100) {
                newXp -= 150 + (newLevel - 1) * 100
                newLevel += 1
            }
        }

        prefs.pendingLootBoxes = newBoxes
        prefs.unlockedCosmetics = newCosmetics
        prefs.unlockedBlasters = newBlasters
        prefs.extraFlashBangCharges = newFlash
        prefs.extraCooldownCharges = newCooldown
        prefs.xp = newXp
        prefs.level = newLevel

        val board = prefs.getLeaderboardEntries()
        soundEngine.playCrateOpen()
        _uiState.update {
            it.copy(
                claimedSeasonTiers = updatedClaimed,
                pendingLootBoxes = newBoxes,
                unlockedCosmetics = newCosmetics,
                unlockedBlasterIds = newBlasters,
                extraFlashBangCharges = prefs.extraFlashBangCharges,
                extraCooldownCharges = prefs.extraCooldownCharges,
                xp = newXp,
                level = newLevel,
                leaderboard = board,
                rank = board.find { e -> e.isLocal }?.rank ?: it.rank
            )
        }
        showToast("تم استلام: ${tier.titleAr}!")
    }

    fun toggleEquipFlashBang(enabled: Boolean) {
        prefs.equipFlashBang = enabled
        soundEngine.playUiClick()
        _uiState.update { it.copy(equipFlashBang = enabled) }
    }

    fun toggleEquipCooldown(enabled: Boolean) {
        prefs.equipCooldownDevice = enabled
        soundEngine.playUiClick()
        _uiState.update { it.copy(equipCooldownDevice = enabled) }
    }

    // ========================== صناديق الغنائم ==========================

    fun claimDailyLoginBox() {
        if (!prefs.isDailyLoginAvailable()) return
        prefs.lastDailyClaimMs = System.currentTimeMillis()
        val rarity = LightWarsCatalog.rollRarity()
        val updated = prefs.pendingLootBoxes + rarity
        prefs.pendingLootBoxes = updated
        soundEngine.playCrateOpen()
        _uiState.update { it.copy(pendingLootBoxes = updated, dailyLoginAvailable = false) }
        showToast("مكافأة اليوم: صندوق ${rarity.labelAr}!")
    }

    fun openLootBox(rarity: LootRarity) {
        val s = _uiState.value
        if (s.isOpeningLootBox || rarity !in s.pendingLootBoxes) return
        val remaining = s.pendingLootBoxes.toMutableList().apply { remove(rarity) }
        prefs.pendingLootBoxes = remaining
        _uiState.update {
            it.copy(
                pendingLootBoxes = remaining,
                isOpeningLootBox = true,
                openingBoxRarity = rarity,
                lastLootReward = null
            )
        }
        soundEngine.playCountdown(false)

        viewModelScope.launch {
            delay(1100L)
            val lockedMatching = LightWarsCatalog.blasters.filter {
                it.id !in prefs.unlockedBlasters && it.rarity.ordinal <= rarity.ordinal
            }
            val reward = when {
                lockedMatching.isNotEmpty() && (rarity == LootRarity.LEGENDARY || rarity == LootRarity.EPIC || Random.nextInt(100) < 55) -> {
                    val b = lockedMatching.last()
                    prefs.unlockedBlasters = prefs.unlockedBlasters + b.id
                    LootBoxReward(
                        rarity = b.rarity,
                        titleAr = "سلاح جديد: ${b.nameAr}",
                        subtitleAr = "${b.category.labelAr} • ${b.featureAr}",
                        unlockedBlasterId = b.id
                    )
                }
                Random.nextBoolean() -> {
                    val extra = if (rarity == LootRarity.LEGENDARY || rarity == LootRarity.EPIC) 2 else 1
                    prefs.extraFlashBangCharges += extra
                    LootBoxReward(
                        rarity = rarity,
                        titleAr = "تعزيز قنبلة صاعقة (+$extra)",
                        subtitleAr = "صندوق ${rarity.labelAr}",
                        flashBangBonus = extra
                    )
                }
                else -> {
                    val extra = if (rarity == LootRarity.LEGENDARY || rarity == LootRarity.EPIC) 2 else 1
                    prefs.extraCooldownCharges += extra
                    LootBoxReward(
                        rarity = rarity,
                        titleAr = "تعزيز مبرد السلاح (+$extra)",
                        subtitleAr = "صندوق ${rarity.labelAr}",
                        cooldownBonus = extra
                    )
                }
            }
            soundEngine.playCrateOpen()
            _uiState.update {
                it.copy(
                    isOpeningLootBox = false,
                    lastLootReward = reward,
                    unlockedBlasterIds = prefs.unlockedBlasters,
                    extraFlashBangCharges = prefs.extraFlashBangCharges,
                    extraCooldownCharges = prefs.extraCooldownCharges
                )
            }
        }
    }

    fun dismissLootReward() {
        _uiState.update { it.copy(lastLootReward = null) }
    }

    // ========================== الإعدادات ==========================

    // ========================== الحساب السحابي (قوقل / الضيف / المتصدرون / الأصدقاء) ==========================

    fun continueAsGuest(chosenName: String) {
        val clean = chosenName.trim().ifEmpty { "ضيف-${prefs.playerId.take(3).uppercase()}" }.take(16)
        prefs.playerName = clean
        prefs.hasCompletedAuthChoice = true
        val board = prefs.getLeaderboardEntries()
        soundEngine.playUiConfirm()
        _uiState.update {
            it.copy(
                playerName = prefs.playerName,
                hasCompletedAuthChoice = true,
                authErrorMessage = null,
                leaderboard = board
            )
        }
        refreshGlobalLeaderboard()
        showToast("أهلاً بك يا ${prefs.playerName}! (وضع الضيف)")
    }

    fun signInWithGoogle(context: Context) {
        if (_uiState.value.authLoading) return
        _uiState.update { it.copy(authLoading = true, authErrorMessage = null) }
        viewModelScope.launch {
            when (val outcome = GoogleAuthHelper.signInWithGoogleButton(context)) {
                is GoogleAuthOutcome.Success -> {
                    val user = outcome.user
                    val displayName = prefs.playerName.ifBlank { user.displayName ?: "مقاتل" }
                    prefs.playerName = if (prefs.playerName.startsWith("مقاتل-") && !user.displayName.isNullOrBlank()) {
                        user.displayName!!.take(16)
                    } else displayName
                    prefs.hasCompletedAuthChoice = true
                    _uiState.update {
                        it.copy(
                            playerName = prefs.playerName,
                            hasCompletedAuthChoice = true,
                            isGoogleSignedIn = true,
                            authLoading = false,
                            authEmail = user.email,
                            authPhotoUrl = user.photoUrl?.toString(),
                            authErrorMessage = null
                        )
                    }
                    soundEngine.playUiConfirm()
                    showToast("تم ربط حساب قوقل بنجاح وحفظ تقدمك!")
                    onAuthenticatedUserReady()
                }
                GoogleAuthOutcome.Cancelled -> {
                    _uiState.update { it.copy(authLoading = false) }
                }
                is GoogleAuthOutcome.Error -> {
                    _uiState.update { it.copy(authLoading = false, authErrorMessage = outcome.messageAr) }
                    showToast(outcome.messageAr)
                }
            }
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            GoogleAuthHelper.signOut(context)
            friendsJob?.cancel()
            _uiState.update {
                it.copy(
                    isGoogleSignedIn = false,
                    authEmail = null,
                    authPhotoUrl = null,
                    friends = emptyList()
                )
            }
            showToast("تم تسجيل الخروج — تم التحويل لوضع الضيف المحلي")
        }
    }

    private fun onAuthenticatedUserReady() {
        val repo = cloudRepo ?: return
        viewModelScope.launch {
            val remoteRes = repo.loadMyCloudProfile()
            val remote = remoteRes.getOrNull()
            if (remote != null) {
                if (remote.friendCode.length == 6) prefs.friendCode = remote.friendCode
                // دمج أعلى تقدم حتى لا يفقد الضيف تقدمه عند الترقية لقوقل
                if (remote.level > prefs.level || (remote.level == prefs.level.toLong() && remote.xp > prefs.xp)) {
                    prefs.level = remote.level.toInt()
                    prefs.xp = remote.xp.toInt()
                }
                if (remote.wins > prefs.totalWins) prefs.totalWins = remote.wins.toInt()
                if (remote.eliminations > prefs.totalEliminations) prefs.totalEliminations = remote.eliminations.toInt()
                _uiState.update {
                    it.copy(
                        myFriendCode = prefs.friendCode,
                        level = prefs.level,
                        xp = prefs.xp,
                        totalWins = prefs.totalWins,
                        totalEliminations = prefs.totalEliminations
                    )
                }
            }
            syncCloudProgressNow()
            startObservingFriends()
            startObservingGlobalLeaderboard()
        }
    }

    fun syncCloudProgressNow() {
        val repo = cloudRepo ?: return
        val s = _uiState.value
        if (!s.isGoogleSignedIn) return
        viewModelScope.launch {
            repo.syncMyProfileAndLeaderboard(
                displayName = prefs.playerName,
                friendCode = prefs.friendCode,
                level = prefs.level,
                xp = prefs.xp,
                wins = prefs.totalWins,
                eliminations = prefs.totalEliminations,
                unlockedBlastersCount = prefs.unlockedBlasters.size,
                tagCardId = s.customization.tagCardId,
                photoUrl = s.authPhotoUrl
            )
        }
    }

    private fun startObservingGlobalLeaderboard() {
        val repo = cloudRepo ?: return
        globalBoardJob?.cancel()
        val myUid = try { firebaseAuth?.currentUser?.uid } catch (_: Throwable) { null }
        globalBoardJob = viewModelScope.launch {
            _uiState.update { it.copy(globalLeaderboardLoading = true, globalLeaderboardError = null) }
            repo.observeGlobalLeaderboard(localUserId = myUid)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            globalLeaderboardLoading = false,
                            globalLeaderboardError = "تعذر تحميل قائمة المتصدرين الآن (تحقق من الاتصال بالإنترنت)."
                        )
                    }
                }
                .collect { entries ->
                    val localRank = entries.find { it.isLocal }?.rank ?: _uiState.value.rank
                    _uiState.update {
                        it.copy(
                            globalLeaderboard = entries,
                            globalLeaderboardLoading = false,
                            globalLeaderboardError = null,
                            rank = if (entries.any { e -> e.isLocal }) localRank else it.rank
                        )
                    }
                }
        }
    }

    fun refreshGlobalLeaderboard() {
        val repo = cloudRepo ?: return
        val myUid = try { firebaseAuth?.currentUser?.uid } catch (_: Throwable) { null }
        viewModelScope.launch {
            _uiState.update { it.copy(globalLeaderboardLoading = true, globalLeaderboardError = null) }
            repo.fetchGlobalLeaderboardOnce(localUserId = myUid)
                .onSuccess { entries ->
                    _uiState.update {
                        it.copy(
                            globalLeaderboard = entries,
                            globalLeaderboardLoading = false,
                            globalLeaderboardError = null
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            globalLeaderboardLoading = false,
                            globalLeaderboardError = "تعذر تحديث المتصدرين — تحقق من الاتصال بالإنترنت."
                        )
                    }
                }
        }
    }

    private fun startObservingFriends() {
        val repo = cloudRepo ?: return
        if (!_uiState.value.isGoogleSignedIn) return
        friendsJob?.cancel()
        friendsJob = viewModelScope.launch {
            _uiState.update { it.copy(friendsLoading = true) }
            repo.observeFriends()
                .catch {
                    _uiState.update { it.copy(friendsLoading = false) }
                }
                .collect { records ->
                    val items = records.map {
                        FriendItem(
                            friendUid = it.friendUid,
                            displayName = it.displayName,
                            friendCode = it.friendCode,
                            level = it.level.toInt(),
                            wins = it.wins.toInt()
                        )
                    }
                    _uiState.update { it.copy(friends = items, friendsLoading = false) }
                }
        }
    }

    fun addFriendByCode(code: String) {
        val repo = cloudRepo ?: return
        if (!_uiState.value.isGoogleSignedIn) {
            showToast("سجّل الدخول بحساب قوقل لإضافة الأصدقاء.")
            return
        }
        viewModelScope.launch {
            repo.lookupAndAddFriendByCode(code)
                .onSuccess { friendName ->
                    soundEngine.playUiConfirm()
                    showToast("تمت إضافة $friendName إلى أصدقائك!")
                }
                .onFailure { err ->
                    soundEngine.playUiDenied()
                    showToast(err.message ?: "تعذر إضافة الصديق.")
                }
        }
    }

    fun addFriendFromLeaderboard(entry: com.example.data.LeaderboardEntry) {
        val repo = cloudRepo ?: return
        if (!_uiState.value.isGoogleSignedIn) {
            showToast("سجّل الدخول بحساب قوقل لإضافة الأصدقاء.")
            return
        }
        viewModelScope.launch {
            repo.addFriendFromLeaderboard(entry)
                .onSuccess { friendName ->
                    soundEngine.playUiConfirm()
                    showToast("تمت إضافة $friendName إلى أصدقائك!")
                }
                .onFailure { err ->
                    soundEngine.playUiDenied()
                    showToast(err.message ?: "تعذر إضافة الصديق.")
                }
        }
    }

    fun removeFriend(friendUid: String) {
        val repo = cloudRepo ?: return
        viewModelScope.launch {
            repo.removeFriend(friendUid)
                .onSuccess { showToast("تم حذف الصديق من القائمة") }
                .onFailure { showToast("تعذر حذف الصديق") }
        }
    }

    // ========================== الإعدادات والأداء ==========================

    fun updatePlayerName(name: String) {
        prefs.playerName = name
        val board = prefs.getLeaderboardEntries()
        _uiState.update { it.copy(playerName = prefs.playerName, leaderboard = board) }
        if (_uiState.value.isGoogleSignedIn) syncCloudProgressNow()
        showToast("تم الحفظ: ${prefs.playerName}")
    }

    fun toggleSound(enabled: Boolean) {
        prefs.soundEnabled = enabled
        soundEngine.soundEnabled = enabled
        _uiState.update { it.copy(soundEnabled = enabled) }
        if (enabled) soundEngine.playUiClick()
    }

    fun toggleHaptics(enabled: Boolean) {
        prefs.hapticsEnabled = enabled
        soundEngine.hapticsEnabled = enabled
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        soundEngine.playUiClick()
    }

    fun toggleCamera(enabled: Boolean) {
        prefs.cameraEnabled = enabled
        _uiState.update { it.copy(cameraEnabled = enabled) }
        soundEngine.playUiClick()
    }

    fun toggleGyro(enabled: Boolean) {
        prefs.gyroAimEnabled = enabled
        _uiState.update { it.copy(gyroAimEnabled = enabled) }
        soundEngine.playUiClick()
    }

    fun toggleDarkMode(enabled: Boolean) {
        prefs.darkModeEnabled = enabled
        _uiState.update { it.copy(darkModeEnabled = enabled) }
        soundEngine.playUiConfirm()
    }

    fun toggleLowPowerMode(enabled: Boolean) {
        prefs.lowPowerMode = enabled
        _uiState.update { it.copy(lowPowerMode = enabled) }
        soundEngine.playUiClick()
        showToast(if (enabled) "تم تفعيل وضع الأداء الخفيف للأجهزة الضعيفة" else "تم تفعيل الرسوم الكاملة")
    }

    fun resetStats() {
        prefs.resetStats()
        val board = prefs.getLeaderboardEntries()
        _uiState.update {
            it.copy(
                xp = 0,
                level = 1,
                rank = 1,
                totalWins = 0,
                totalEliminations = 0,
                leaderboard = board
            )
        }
        showToast("تم تصفير الترتيب والإحصائيات المحلية")
    }

    override fun onCleared() {
        super.onCleared()
        try {
            firebaseAuth?.removeAuthStateListener(authStateListener)
        } catch (_: Throwable) {
        }
        globalBoardJob?.cancel()
        friendsJob?.cancel()
        stopSoloGame()
        stopLanHostLoop()
        stopLanMarkerLoop()
        reloadJob?.cancel()
        unregisterGyro()
        lanManager.stopAll()
    }
}

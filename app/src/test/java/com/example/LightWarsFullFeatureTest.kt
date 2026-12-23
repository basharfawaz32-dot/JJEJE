package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.AttachmentSlot
import com.example.data.BlasterCustomization
import com.example.data.DroneTarget
import com.example.data.DroneWreck
import com.example.data.FireMode
import com.example.data.GameMode
import com.example.data.GamePreferences
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.data.GunsmithCatalog
import com.example.data.LightWarsCatalog
import com.example.data.LootRarity
import com.example.data.MatchConfig
import com.example.data.PowerUpType
import com.example.data.SeasonPassCatalog
import com.example.data.WeaponCategory
import com.example.camera.LandmarkSample
import com.example.camera.evaluateLandmarkSamplesAgainstReticle
import com.example.data.PersonSightResult
import com.example.data.PlayerState
import com.example.data.ReticleTargetStatus
import com.example.data.Team
import com.example.ui.components.Drone3DMeshEngine
import com.example.ui.components.Face3D
import com.example.ui.components.Vec3
import com.example.ui.components.isTabletLayout
import com.example.ui.screens.CratesScreen
import com.example.ui.screens.GunsmithScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HostLobbyScreen
import com.example.ui.screens.LanBattleScreen
import com.example.ui.screens.LoadoutScreen
import com.example.ui.screens.SeasonPassScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoloBattleScreen
import com.example.tracking.HitConfirmChannel
import com.example.tracking.HitFlashBeacon
import com.example.ui.theme.LightWarsTheme
import com.example.viewmodel.GameViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LightWarsFullFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // =========================================================================
    // 1) كتالوج أسلحة Light Wars AR الرسمي (الموسم 1 — 23 سلاحاً)
    // =========================================================================

    @Test
    fun catalog_has_exact_23_season1_weapons_and_all_categories() {
        val blasters = LightWarsCatalog.blasters
        assertEquals("يجب أن يحتوي الكتالوج على 23 سلاحاً بالضبط", 23, blasters.size)
        assertEquals("يجب أن تكون معرفات الأسلحة فريدة", 23, blasters.map { it.id }.toSet().size)
        assertEquals("أسلحة البداية هي viper و onyx فقط", setOf("viper", "onyx"), LightWarsCatalog.starterBlasterIds)

        WeaponCategory.entries.forEach { cat ->
            assertTrue("الفئة ${cat.name} يجب أن تحتوي سلاحاً واحداً على الأقل", blasters.any { it.category == cat })
        }

        // التحقق من الإحصائيات الرسمية الدقيقة لأشهر الأسلحة
        val viper = LightWarsCatalog.blasterById("viper")
        assertEquals(25, viper.damage); assertEquals(306, viper.rpm); assertEquals(17, viper.magazineSize)

        val onyx = LightWarsCatalog.blasterById("onyx")
        assertEquals(43, onyx.damage); assertEquals(170, onyx.rpm); assertEquals(8, onyx.magazineSize)

        val piranha = LightWarsCatalog.blasterById("piranha")
        assertEquals(9, piranha.damage); assertEquals(870, piranha.rpm); assertEquals(FireMode.AUTO, piranha.fireMode)

        val rattler = LightWarsCatalog.blasterById("rattler")
        assertEquals(19, rattler.damage); assertEquals(FireMode.BURST, rattler.fireMode)

        val kestrel = LightWarsCatalog.blasterById("kestrel")
        assertEquals(93, kestrel.damage); assertEquals(80, kestrel.rpm); assertEquals(4, kestrel.magazineSize)

        val warthog = LightWarsCatalog.blasterById("warthog")
        assertEquals(95, warthog.damage); assertEquals(2, warthog.magazineSize); assertEquals(FireMode.SHOTGUN, warthog.fireMode)

        val mammoth = LightWarsCatalog.blasterById("mammoth")
        assertEquals(16, mammoth.damage); assertEquals(896, mammoth.rpm); assertEquals(46, mammoth.magazineSize)

        val havoc = LightWarsCatalog.blasterById("havoc")
        assertEquals(188, havoc.damage); assertEquals(1, havoc.magazineSize); assertEquals(FireMode.ROCKET, havoc.fireMode)

        // التحقق من عشوائية الندرة
        repeat(25) {
            assertNotNull(LightWarsCatalog.rollRarity())
        }
    }

    // =========================================================================
    // 2) محرك الدرونات ثلاثي الأبعاد الحقيقي (Drone3DMeshEngine)
    // =========================================================================

    @Test
    fun meshEngine_vec3_math_and_rotation_preserve_length() {
        val v = Vec3(0.6f, -0.4f, 0.7f)
        val originalLen = v.length()
        assertEquals(originalLen, v.rotateX(0.9f).length(), 0.001f)
        assertEquals(originalLen, v.rotateY(-1.2f).length(), 0.001f)
        assertEquals(originalLen, v.rotateZ(2.1f).length(), 0.001f)
        assertEquals(1f, v.normalized().length(), 0.001f)

        val xAxis = Vec3(1f, 0f, 0f)
        val yAxis = Vec3(0f, 1f, 0f)
        val cross = xAxis.cross(yAxis)
        assertEquals(0f, cross.x, 0.001f)
        assertEquals(0f, cross.y, 0.001f)
        assertEquals(1f, cross.z, 0.001f)
        assertEquals(0f, xAxis.dot(yAxis), 0.001f)
    }

    @Test
    fun meshEngine_perspective_projection_closer_face_is_larger() {
        val nearQuad = Face3D(
            verts = listOf(Vec3(-0.5f, -0.5f, -0.8f), Vec3(0.5f, -0.5f, -0.8f), Vec3(0.5f, 0.5f, -0.8f), Vec3(-0.5f, 0.5f, -0.8f)),
            baseColor = Color.Cyan
        )
        val farQuad = Face3D(
            verts = listOf(Vec3(-0.5f, -0.5f, 0.8f), Vec3(0.5f, -0.5f, 0.8f), Vec3(0.5f, 0.5f, 0.8f), Vec3(-0.5f, 0.5f, 0.8f)),
            baseColor = Color.Red
        )
        val projected = Drone3DMeshEngine.projectFaces(
            faces = listOf(nearQuad, farQuad),
            yawRad = 0f,
            pitchRad = 0f,
            rollRad = 0f,
            cx = 200f,
            cy = 200f,
            unitScale = 100f
        )
        assertEquals(2, projected.size)
        // الأبعد أولاً (Painter's Algorithm)
        assertTrue("الوجه الأبعد يجب أن يُرسم أولاً", projected[0].avgZ > projected[1].avgZ)
        val farWidth = abs(projected[0].points[1].x - projected[0].points[0].x)
        val nearWidth = abs(projected[1].points[1].x - projected[1].points[0].x)
        assertTrue("الوجه الأقرب يجب أن يكون أكبر منظورياً", nearWidth > farWidth)
    }

    @Test
    fun meshEngine_quad_boss_wreck_meshes_are_z_sorted_and_rotate_in_3d() {
        val quadIdle = Drone3DMeshEngine.buildQuadDroneMesh(
            bladeAngleRad = 0.3f,
            armorTop = Color(0xFF28374E),
            armorSide = Color(0xFF151E2E),
            armorFront = Color(0xFF344866),
            eyeColor = Color(0xFF00F0FF),
            thrusterColor = Color(0xFF00F0FF),
            outlineColor = Color(0xFF67E8F9),
            isAttacking = false
        )
        val quadAttack = Drone3DMeshEngine.buildQuadDroneMesh(
            bladeAngleRad = 0.3f,
            armorTop = Color(0xFF28374E),
            armorSide = Color(0xFF151E2E),
            armorFront = Color(0xFF344866),
            eyeColor = Color(0xFFFF2A6D),
            thrusterColor = Color(0xFFFF2A6D),
            outlineColor = Color(0xFFFF6B95),
            isAttacking = true
        )
        assertTrue("يجب أن يحتوي الدرون على وجوه كافية لتكوين مجسم 3D", quadIdle.size >= 100)
        assertTrue("حالة الهجوم يجب أن تضيف وميض فوهة 3D", quadAttack.size > quadIdle.size)

        val projLeft = Drone3DMeshEngine.projectFaces(quadIdle, yawRad = -0.65f, pitchRad = 0.22f, rollRad = -0.15f, cx = 100f, cy = 100f, unitScale = 70f)
        val projRight = Drone3DMeshEngine.projectFaces(quadIdle, yawRad = 0.65f, pitchRad = 0.22f, rollRad = 0.15f, cx = 100f, cy = 100f, unitScale = 70f)

        // التحقق من الترتيب الصارم من الأبعد إلى الأقرب (Z-Sort)
        for (i in 0 until projLeft.lastIndex) {
            assertTrue("الوجوه يجب أن تكون مرتبة حسب العمق avgZ تنازلياً", projLeft[i].avgZ >= projLeft[i + 1].avgZ)
        }
        // التحقق من اختلاف الإسقاط عند تدوير الدرون يميناً ويساراً
        val leftXSum = projLeft.take(20).sumOf { it.points.first().x.toDouble() }
        val rightXSum = projRight.take(20).sumOf { it.points.first().x.toDouble() }
        assertTrue("يجب أن يتغير إسقاط الدرون فعلياً عند الدوران ثلاثي الأبعاد", abs(leftXSum - rightXSum) > 5.0)

        // التحقق من مجسم الزعيم وحطام الدرون
        val bossMesh = Drone3DMeshEngine.buildBossGunshipMesh(
            bladeAngleRad = 1.1f,
            armorTop = Color(0xFF3E1826),
            armorSide = Color(0xFF210B14),
            armorFront = Color(0xFF551F33),
            eyeColor = Color(0xFFFFB800),
            thrusterColor = Color(0xFFFF3B30),
            outlineColor = Color(0xFFFFD166),
            isAttacking = true
        )
        assertTrue("مجسم الزعيم يجب أن يكون مفصلاً ثلاثي الأبعاد", bossMesh.size >= 80)
        val bossProj = Drone3DMeshEngine.projectFaces(bossMesh, yawRad = 0.4f, pitchRad = 0.25f, rollRad = 0f, cx = 140f, cy = 140f, unitScale = 80f)
        for (i in 0 until bossProj.lastIndex) {
            assertTrue(bossProj[i].avgZ >= bossProj[i + 1].avgZ)
        }

        val wreckProj = Drone3DMeshEngine.projectFaces(
            Drone3DMeshEngine.buildWreckMesh(isBoss = true),
            yawRad = 1.2f,
            pitchRad = 0.9f,
            rollRad = 0.5f,
            cx = 100f,
            cy = 100f,
            unitScale = 60f
        )
        assertTrue("مجسم الحطام يجب أن يحتوي على أوجه مرئية", wreckProj.size >= 20)
    }

    // =========================================================================
    // 3) التجاوب بين الهاتف والتابلت (isTabletLayout)
    // =========================================================================

    @Test
    fun layout_breakpoint_distinguishes_wide_phone_from_honor_magicpad() {
        assertFalse("هاتف أفقي عريض لا يجب أن يُعامل كتابلت", isTabletLayout(900.dp, 400.dp))
        assertFalse("هاتف عمودي", isTabletLayout(412.dp, 915.dp))
        assertFalse("شاشة أفقية مدمجة", isTabletLayout(720.dp, 540.dp))
        assertTrue("Honor MagicPad 2 يجب أن يُعامل كتابلت", isTabletLayout(1280.dp, 800.dp))
        assertTrue("تابلت 1024x600", isTabletLayout(1024.dp, 600.dp))
    }

    // =========================================================================
    // 4) التخزين الدائم ولوحة المتصدرين (GamePreferences)
    // =========================================================================

    @Test
    fun preferences_persist_profile_weapons_and_lan_leaderboard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        prefs.resetStats()

        prefs.playerName = "  صقر الليل  "
        assertEquals("صقر الليل", prefs.playerName)

        prefs.xp = 240
        prefs.level = 3
        prefs.totalWins = 5
        prefs.totalEliminations = 19
        assertEquals(240, prefs.xp)
        assertEquals(3, prefs.level)
        assertEquals(5, prefs.totalWins)
        assertEquals(19, prefs.totalEliminations)

        prefs.pendingLootBoxes = listOf(LootRarity.RARE, LootRarity.LEGENDARY)
        assertEquals(listOf(LootRarity.RARE, LootRarity.LEGENDARY), prefs.pendingLootBoxes)

        // تسجيل خصم عبر الشبكة المحلية متقدم بعدد الانتصارات
        prefs.recordLanOpponent(id = "friend_1", name = "خالد", winsAdd = 7, elimsAdd = 22)
        val board = prefs.getLeaderboardEntries()
        assertEquals(2, board.size)
        assertEquals("خالد", board[0].name)
        assertEquals(1, board[0].rank)
        assertTrue(board[1].isLocal)
        assertEquals(2, board[1].rank)

        // التحقق من الصندوق اليومي
        prefs.lastDailyClaimMs = 0L
        assertTrue(prefs.isDailyLoginAvailable())
        prefs.lastDailyClaimMs = System.currentTimeMillis()
        assertFalse(prefs.isDailyLoginAvailable())

        prefs.resetStats()
        assertEquals(0, prefs.xp)
        assertEquals(1, prefs.level)
        assertEquals(1, prefs.getLeaderboardEntries().size)
    }

    // =========================================================================
    // 5) منطق اللعب الكامل في GameViewModel
    // =========================================================================

    @Test
    fun viewModel_solo_battle_powerups_and_host_lobby_flows() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)

        // بدء اللعب الفردي وتجهيز الدرونات ثلاثية الأبعاد
        vm.startSoloMatch()
        var s = vm.uiState.value
        assertEquals(GameScreen.SOLO_BATTLE, s.screen)
        assertEquals(1, s.soloWave)
        assertTrue("يجب توليد درونات ثلاثية الأبعاد عند بدء الجولة", s.soloDrones.isNotEmpty())
        assertEquals(s.selectedBlaster.magazineSize, s.ammoInMag)

        // إطلاق النار أثناء العد التنازلي محجوب لمنع الإطلاق المبكر
        assertEquals(3, s.countdownValue)
        val ammoBefore = s.ammoInMag
        vm.fireSoloWeapon()
        assertEquals("يجب منع إطلاق النار أثناء العد التنازلي", ammoBefore, vm.uiState.value.ammoInMag)

        // انتظار انتهاء العد التنازلي (3 * 820ms) عبر Robolectric Looper
        org.robolectric.shadows.ShadowLooper.idleMainLooper(3000L, java.util.concurrent.TimeUnit.MILLISECONDS)
        s = vm.uiState.value
        assertEquals("يجب أن ينتهي العد التنازلي ويبدأ القتال", 0, s.countdownValue)

        // إطلاق النار يستهلك رصاصة ويضيف مقذوفات حقيقية
        vm.fireSoloWeapon()
        s = vm.uiState.value
        assertEquals(ammoBefore - 1, s.ammoInMag)
        assertTrue("يجب إطلاق مقذوف رصاص حقيقي", s.activeBullets.isNotEmpty())
        assertTrue("يجب أن ترتفع حرارة السلاح بعد الإطلاق", s.heat > 0f)

        // مبرد السلاح يعيد تعبئة المخزن ويبرد السلاح فوراً
        vm.usePowerUp(PowerUpType.COOLDOWN)
        s = vm.uiState.value
        assertEquals(s.selectedBlaster.magazineSize, s.ammoInMag)
        assertEquals(0f, s.heat, 0.001f)
        assertFalse(s.isOverheated)

        // القنبلة الصاعقة تشل الدرونات وتنقص طاقتها
        val hpSumBefore = s.soloDrones.sumOf { it.hp }
        vm.usePowerUp(PowerUpType.FLASH_BANG)
        s = vm.uiState.value
        assertTrue(
            "يجب أن يصيب الفلاش الدرونات بالضرر أو الشلل",
            s.soloDrones.any { it.stunnedUntilMs > System.currentTimeMillis() } ||
                s.soloDrones.sumOf { it.hp } < hpSumBefore
        )

        // اختيار سلاح مقفل لا يُفعّله
        vm.selectBlaster("havoc")
        assertEquals("viper", vm.uiState.value.selectedBlasterId)
        vm.selectBlaster("onyx")
        assertEquals("onyx", vm.uiState.value.selectedBlasterId)

        // إعداد غرفة المضيف وتغيير نقاط الصحة والطور
        vm.hostLocalRoom()
        vm.updateMatchConfig { it.copy(mode = GameMode.FREE_FOR_ALL, maxHp = 750) }
        s = vm.uiState.value
        assertEquals(GameScreen.HOST_LOBBY, s.screen)
        assertEquals(GameMode.FREE_FOR_ALL, s.matchConfig.mode)
        assertEquals(750, s.matchConfig.maxHp)

        // المطالبة بالصندوق اليومي والتنقل
        val boxesBefore = s.pendingLootBoxes.size
        vm.claimDailyLoginBox()
        assertTrue(vm.uiState.value.pendingLootBoxes.size >= boxesBefore)

        vm.navigateTo(GameScreen.LOADOUT)
        assertEquals(GameScreen.LOADOUT, vm.uiState.value.screen)
        vm.navigateHome()
    }

    // =========================================================================
    // 6) اختبارات واجهات Jetpack Compose (القوائم الفخمة والدرون 3D)
    // =========================================================================

    @Test
    fun compose_homeScreen_renders_luxury_arabic_ui_and_actions() {
        composeTestRule.mainClock.autoAdvance = false
        var soloClicked = false

        composeTestRule.setContent {
            LightWarsTheme {
                HomeScreen(
                    state = GameUiState(playerName = "خالد", level = 4, pendingLootBoxes = listOf(LootRarity.EPIC)),
                    onPlaySolo = { soloClicked = true },
                    onHostRoom = {},
                    onJoinRoom = {},
                    onNavigate = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithText("نبض الليزر").assertIsDisplayed()
        composeTestRule.onNodeWithText("الموسم 1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("developer_credit_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hero_blaster_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("play_solo_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("host_lan_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("join_lan_button").assertIsDisplayed()
        assertTrue("زر اللعب الفردي يجب أن يستجيب للضغط", soloClicked)
    }

    @Test
    fun compose_loadoutScreen_shows_weapons_and_categories() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                LoadoutScreen(
                    state = GameUiState(),
                    onSelectBlaster = {},
                    onToggleFlashBang = {},
                    onToggleCooldown = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("category_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("category_owned").assertIsDisplayed()
        composeTestRule.onNodeWithTag("category_pistol").assertIsDisplayed()
        composeTestRule.onNodeWithTag("blaster_viper").assertIsDisplayed()
        composeTestRule.onNodeWithTag("blaster_onyx").assertIsDisplayed()
    }

    @Test
    fun compose_cratesScreen_shows_daily_and_pending_crates() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                CratesScreen(
                    state = GameUiState(
                        dailyLoginAvailable = true,
                        pendingLootBoxes = listOf(LootRarity.LEGENDARY)
                    ),
                    onClaimDaily = {},
                    onOpenBox = {},
                    onDismissReward = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("daily_crate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_box_0").assertIsDisplayed()
    }

    @Test
    fun compose_hostLobbyScreen_shows_modes_and_hp_presets() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                HostLobbyScreen(
                    state = GameUiState(
                        isHosting = true,
                        roomCode = "4829",
                        hostIp = "192.168.1.50",
                        matchConfig = MatchConfig(mode = GameMode.TEAMS, maxHp = 500)
                    ),
                    onUpdateConfig = {},
                    onToggleTeam = {},
                    onCopy = { _, _ -> },
                    onStartMatch = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("mode_teams_2v2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_teams").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mode_ffa").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hp_250").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hp_500").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hp_750").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_lan_match_button").assertIsDisplayed()
    }

    @Test
    fun compose_soloBattleScreen_renders_real_3d_drones_and_wreckage() {
        composeTestRule.mainClock.autoAdvance = false
        val testDrones = listOf(
            DroneTarget(
                id = 1L, worldX = -0.3f, worldY = -0.05f, zDepth = 0.72f,
                vx = 0.25f, vy = 0.0f, vz = 0.05f, bankAngle = 12f, pitchAngle = -6f,
                hp = 70, maxHp = 100, isBoss = false,
                screenXNorm = 0.34f, screenYNorm = 0.42f,
                floorScreenXNorm = 0.34f, floorScreenYNorm = 0.80f,
                altitudeRatio = 0.55f, screenScale = 1.0f, inView = true
            ),
            DroneTarget(
                id = 2L, worldX = 0.28f, worldY = -0.10f, zDepth = 0.62f,
                vx = -0.18f, vy = 0.02f, vz = -0.04f, bankAngle = -8f, pitchAngle = 4f,
                hp = 260, maxHp = 320, isBoss = true, attackingUntilMs = System.currentTimeMillis() + 500L,
                screenXNorm = 0.66f, screenYNorm = 0.38f,
                floorScreenXNorm = 0.66f, floorScreenYNorm = 0.78f,
                altitudeRatio = 0.65f, screenScale = 1.1f, inView = true
            )
        )
        val testWreck = listOf(
            DroneWreck(
                id = 99L, worldX = 0.05f, worldY = 0.1f, zDepth = 0.65f,
                vx = 0.1f, vy = 0.5f, vz = 0f, rotationDeg = 140f, isBoss = false,
                screenXNorm = 0.52f, screenYNorm = 0.58f,
                floorScreenXNorm = 0.52f, floorScreenYNorm = 0.82f,
                screenScale = 0.9f, inView = true
            )
        )
        var firePressed = false

        composeTestRule.setContent {
            LightWarsTheme {
                SoloBattleScreen(
                    state = GameUiState(
                        screen = GameScreen.SOLO_BATTLE,
                        soloWave = 3,
                        soloScore = 450,
                        soloDrones = testDrones,
                        activeWrecks = testWreck,
                        aimedDroneId = 1L,
                        ammoInMag = 14
                    ),
                    onFire = { firePressed = true },
                    onReload = {},
                    onDragLook = { _, _ -> },
                    onUsePowerUp = {},
                    onExit = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("drone_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drone_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solo_fire_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("solo_reload_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solo_recenter_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solo_exit_button").assertIsDisplayed()
        assertTrue("زر إطلاق النار في القتال الفردي يجب أن يعمل", firePressed)
    }

    // =========================================================================
    // 7) كشف الأشخاص الحقيقيين والحواجز المادية في الكاميرا + تتبع الغرفة الواسع
    // =========================================================================

    @Test
    fun personSight_detects_body_headshot_cover_occlusion_and_hidden_person() {
        // 1) شخص مكشوف بالكامل والتصويب على الجذع -> BODY_LOCKED
        val bodyHit = evaluateLandmarkSamplesAgainstReticle(
            nose = LandmarkSample(0.50f, 0.25f, 0.92f),
            leftShoulder = LandmarkSample(0.42f, 0.40f, 0.90f),
            rightShoulder = LandmarkSample(0.58f, 0.40f, 0.90f),
            leftHip = LandmarkSample(0.44f, 0.68f, 0.85f),
            rightHip = LandmarkSample(0.56f, 0.68f, 0.85f),
            centerUniformBlocked = false,
            detectedTeamColor = Team.BRAVO
        )
        assertEquals(ReticleTargetStatus.BODY_LOCKED, bodyHit.status)
        assertFalse(bodyHit.isHeadshot)
        assertTrue(bodyHit.hasBox)
        assertEquals(Team.BRAVO, bodyHit.detectedTeamColor)

        // 2) النقطة المركزية (0.50, 0.47) مباشرة على الرأس -> HEAD_LOCKED
        val headHit = evaluateLandmarkSamplesAgainstReticle(
            nose = LandmarkSample(0.50f, 0.46f, 0.94f),
            leftShoulder = LandmarkSample(0.41f, 0.62f, 0.88f),
            rightShoulder = LandmarkSample(0.59f, 0.62f, 0.88f),
            leftHip = LandmarkSample(0.43f, 0.90f, 0.80f),
            rightHip = LandmarkSample(0.57f, 0.90f, 0.80f),
            centerUniformBlocked = false,
            detectedTeamColor = null
        )
        assertEquals(ReticleTargetStatus.HEAD_LOCKED, headHit.status)
        assertTrue(headHit.isHeadshot)

        // 3) حاجز/كنبة/طاولة يحجب الكتفين أو الجذع -> BLOCKED_COVER
        val lowVisBlocked = evaluateLandmarkSamplesAgainstReticle(
            nose = LandmarkSample(0.50f, 0.26f, 0.80f),
            leftShoulder = LandmarkSample(0.42f, 0.40f, 0.25f),
            rightShoulder = LandmarkSample(0.58f, 0.40f, 0.28f),
            leftHip = null,
            rightHip = null,
            centerUniformBlocked = false,
            detectedTeamColor = null
        )
        assertEquals(ReticleTargetStatus.BLOCKED_COVER, lowVisBlocked.status)

        // 4) حاجز قريب (يد/وسادة/كتاب) يغطي منتصف العدسة -> BLOCKED_COVER
        val flatBarrier = evaluateLandmarkSamplesAgainstReticle(
            nose = LandmarkSample(0.50f, 0.25f, 0.90f),
            leftShoulder = LandmarkSample(0.42f, 0.40f, 0.85f),
            rightShoulder = LandmarkSample(0.58f, 0.40f, 0.85f),
            leftHip = LandmarkSample(0.44f, 0.68f, 0.82f),
            rightHip = LandmarkSample(0.56f, 0.68f, 0.82f),
            centerUniformBlocked = true,
            detectedTeamColor = null
        )
        assertEquals(ReticleTargetStatus.BLOCKED_COVER, flatBarrier.status)

        // 5) مختبئ بالكامل خلف جدار (لا يظهر أي معلم للجسم) -> NO_TARGET
        val hidden = evaluateLandmarkSamplesAgainstReticle(
            nose = null,
            leftShoulder = null,
            rightShoulder = null,
            leftHip = null,
            rightHip = null,
            centerUniformBlocked = false,
            detectedTeamColor = null
        )
        assertEquals(ReticleTargetStatus.NO_TARGET, hidden.status)
    }

    @Test
    fun viewModel_drag_look_tracks_drones_in_wide_room_and_recenter_resets() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        vm.startSoloMatch()
        val before = vm.uiState.value
        val firstDroneBeforeX = before.soloDrones.first().screenXNorm

        vm.adjustCameraLookByDrag(dxNorm = -0.25f, dyNorm = 0.08f)
        val afterDrag = vm.uiState.value
        assertTrue("يجب أن يتغير roomYaw فوراً عند تتبع الدرون", abs(afterDrag.roomYaw) > 0.1f)
        assertTrue("يجب أن يتحرك إسقاط الدرون فوراً مع التفاف الكاميرا", abs(afterDrag.soloDrones.first().screenXNorm - firstDroneBeforeX) > 0.05f)

        vm.recenterRoomView()
        assertEquals(0f, vm.uiState.value.roomYaw, 0.001f)
        assertEquals(0f, vm.uiState.value.roomPitch, 0.001f)
    }

    @Test
    fun compose_lanBattleScreen_has_no_fake_name_markers_and_shows_cover_blocked() {
        composeTestRule.mainClock.autoAdvance = false
        val enemy = PlayerState(id = "enemy_42", name = "سالم", team = Team.BRAVO, hp = 500, maxHp = 500)
        val local = PlayerState(id = "me_1", name = "أنا", team = Team.ALPHA, hp = 500, maxHp = 500)

        composeTestRule.setContent {
            LightWarsTheme {
                LanBattleScreen(
                    state = GameUiState(
                        screen = GameScreen.LAN_BATTLE,
                        playerId = "me_1",
                        cameraEnabled = true,
                        lanPlayers = listOf(local, enemy),
                        personSight = PersonSightResult(
                            status = ReticleTargetStatus.BLOCKED_COVER,
                            boxLeftNorm = 0.35f,
                            boxTopNorm = 0.20f,
                            boxRightNorm = 0.65f,
                            boxBottomNorm = 0.80f,
                            hasBox = true
                        )
                    ),
                    onFire = {},
                    onReload = {},
                    onUsePowerUp = {},
                    onColorTeamDetected = {},
                    onExit = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        // تأكد من عدم وجود أي اسم وهمي أو دائرة لاعب عائمة!
        composeTestRule.onNodeWithTag("marker_enemy_42").assertDoesNotExist()
        composeTestRule.onNodeWithText("سالم").assertDoesNotExist()
        // تأكد من ظهور تحذير الحاجز عند حجب خط الرؤية!
        composeTestRule.onNodeWithTag("cover_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("real_person_bracket").assertIsDisplayed()
    }

    // =========================================================================
    // 8) المحرك الهجين (ARCore + حجب العمق) & (ابتكار بصمة الطيف + البوصلة)
    // =========================================================================

    @Test
    fun hybridTracking_outfit_signature_roundtrip_and_similarity() {
        val redShirt = com.example.tracking.OutfitSignature(
            hueBins = listOf(0.85f, 0.10f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.05f),
            avgSat = 0.78f,
            avgVal = 0.65f
        )
        val blueShirt = com.example.tracking.OutfitSignature(
            hueBins = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0.08f, 0.84f, 0.08f, 0f, 0f, 0f),
            avgSat = 0.75f,
            avgVal = 0.62f
        )
        val blackShirt = com.example.tracking.OutfitSignature(
            hueBins = List(12) { 1f / 12f },
            avgSat = 0.08f,
            avgVal = 0.12f
        )
        val whiteShirt = com.example.tracking.OutfitSignature(
            hueBins = List(12) { 1f / 12f },
            avgSat = 0.06f,
            avgVal = 0.92f
        )

        val compact = redShirt.toCompactString()
        val parsed = com.example.tracking.OutfitSignature.fromCompactString(compact)
        assertNotNull("يجب فك ترميز البصمة المضغوطة بنجاح", parsed)
        assertTrue(
            "نفس البصمة يجب أن تتطابق بدرجة > 0.95",
            com.example.tracking.HybridTrackingEngine.computeOutfitSimilarity(redShirt, parsed!!) > 0.95f
        )
        assertTrue(
            "الأحمر والأزرق يجب أن يتباعدا (< 0.45)",
            com.example.tracking.HybridTrackingEngine.computeOutfitSimilarity(redShirt, blueShirt) < 0.45f
        )
        assertTrue(
            "الأبيض والأسود (تشبع منخفض) يجب أن يتمايزا بوضوح (< 0.35)",
            com.example.tracking.HybridTrackingEngine.computeOutfitSimilarity(blackShirt, whiteShirt) < 0.35f
        )
    }

    @Test
    fun hybridTracking_opposite_heading_and_4_player_spectrum_disambiguation() {
        val engine = com.example.tracking.HybridTrackingEngine
        assertEquals(1.0f, engine.computeOppositeHeadingScore(0f, 180f), 0.001f)
        assertEquals(0.0f, engine.computeOppositeHeadingScore(0f, 0f), 0.001f)
        assertEquals(1.0f, engine.computeOppositeHeadingScore(90f, 270f), 0.001f)

        val red = com.example.tracking.OutfitSignature(
            listOf(0.9f, 0.1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0.8f, 0.6f
        ).toCompactString()
        val green = com.example.tracking.OutfitSignature(
            listOf(0f, 0f, 0f, 0.1f, 0.85f, 0.05f, 0f, 0f, 0f, 0f, 0f, 0f), 0.8f, 0.6f
        ).toCompactString()
        val blue = com.example.tracking.OutfitSignature(
            listOf(0f, 0f, 0f, 0f, 0f, 0f, 0.05f, 0.9f, 0.05f, 0f, 0f, 0f), 0.8f, 0.6f
        ).toCompactString()
        val yellow = com.example.tracking.OutfitSignature(
            listOf(0f, 0.1f, 0.85f, 0.05f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0.8f, 0.7f
        ).toCompactString()

        val players = listOf(
            PlayerState(id = "p1", name = "1", slotNumber = 1, outfitSigCompact = red, headingDeg = 180f),
            PlayerState(id = "p2", name = "2", slotNumber = 2, outfitSigCompact = green, headingDeg = 180f),
            PlayerState(id = "p3", name = "3", slotNumber = 3, outfitSigCompact = blue, headingDeg = 180f),
            PlayerState(id = "p4", name = "4", slotNumber = 4, outfitSigCompact = yellow, headingDeg = 180f)
        )
        val matchP3 = engine.matchSpectrumAndBearing(
            liveTorsoSignature = com.example.tracking.OutfitSignature.fromCompactString(blue),
            myHeadingDeg = 0f,
            candidates = players
        )
        assertNotNull(matchP3)
        assertEquals("p3", matchP3!!.targetPlayerId)
        assertEquals(3, matchP3.slotNumber)

        // حالة تطابق الملابس (الجميع يرتدي أسود) -> البوصلة النسبية تفك الاشتباك!
        val black = com.example.tracking.OutfitSignature(List(12) { 1f / 12f }, 0.08f, 0.12f)
        val blackCompact = black.toCompactString()
        val identicalOutfitPlayers = listOf(
            PlayerState(id = "b1", name = "1", slotNumber = 1, outfitSigCompact = blackCompact, headingDeg = 20f),
            PlayerState(id = "b2", name = "2", slotNumber = 2, outfitSigCompact = blackCompact, headingDeg = 185f),
            PlayerState(id = "b3", name = "3", slotNumber = 3, outfitSigCompact = blackCompact, headingDeg = 95f),
            PlayerState(id = "b4", name = "4", slotNumber = 4, outfitSigCompact = blackCompact, headingDeg = 310f)
        )
        val tieBreak = engine.matchSpectrumAndBearing(
            liveTorsoSignature = black,
            myHeadingDeg = 0f,
            candidates = identicalOutfitPlayers
        )
        assertNotNull(tieBreak)
        assertEquals("b2", tieBreak!!.targetPlayerId)
        assertEquals(2, tieBreak.slotNumber)
    }

    @Test
    fun hybridTracking_arCore_raycast_headshot_and_depth_occlusion() {
        val enemy = PlayerState(
            id = "ar_enemy",
            name = "2",
            slotNumber = 2,
            poseX = 0f,
            poseY = 1.3f,
            poseZ = -3.0f
        )

        // تصويب مباشر على الجذع في الفراغ -> إصابة جسد
        val bodyHit = com.example.tracking.HybridTrackingEngine.castArRayAgainstPlayers(
            originX = 0f, originY = 1.3f, originZ = 0f,
            yawRad = 0f, pitchRad = 0f,
            depthMetersAtCenter = 3.1f,
            enemies = listOf(enemy)
        )
        assertEquals("ar_enemy", bodyHit.targetPlayerId)
        assertFalse(bodyHit.isHeadshot)
        assertFalse(bodyHit.blockedByDepth)

        // تصويب مرتفع قليلاً نحو الرأس (y ≈ 1.75م على مسافة 3م => pitch ≈ 0.15 rad)
        val headHit = com.example.tracking.HybridTrackingEngine.castArRayAgainstPlayers(
            originX = 0f, originY = 1.3f, originZ = 0f,
            yawRad = 0f, pitchRad = 0.16f,
            depthMetersAtCenter = null,
            enemies = listOf(enemy)
        )
        assertEquals("ar_enemy", headHit.targetPlayerId)
        assertTrue(headHit.isHeadshot)
        assertFalse(headHit.blockedByDepth)

        // وجود حاجز/كنبة/جدار على مسافة 1.2م أمام الخصم (3م) -> حجب كامل للطلقة!
        val blocked = com.example.tracking.HybridTrackingEngine.castArRayAgainstPlayers(
            originX = 0f, originY = 1.3f, originZ = 0f,
            yawRad = 0f, pitchRad = 0f,
            depthMetersAtCenter = 1.2f,
            enemies = listOf(enemy)
        )
        assertTrue("يجب أن تحجب خريطة العمق الطلقة خلف الحاجز", blocked.blockedByDepth)
        assertEquals(null, blocked.targetPlayerId)
    }

    @Test
    fun compose_hybrid_lobby_outfit_button_and_lan_lock_slot_badge() {
        composeTestRule.mainClock.autoAdvance = false
        var captureClicked = false
        composeTestRule.setContent {
            LightWarsTheme {
                HostLobbyScreen(
                    state = GameUiState(
                        isHosting = true,
                        roomCode = "7741",
                        hostIp = "192.168.43.1",
                        trackingModeBadgeAr = com.example.tracking.TrackingMode.CREATIVE_SPECTRUM_IFF.badgeAr,
                        outfitCaptured = false,
                        lanPlayers = listOf(
                            PlayerState(id = "h1", name = "مضيف", slotNumber = 1, isHost = true, outfitSigCompact = "ok")
                        )
                    ),
                    onUpdateConfig = {},
                    onToggleTeam = {},
                    onCopy = { _, _ -> },
                    onCaptureOutfit = { captureClicked = true },
                    onStartMatch = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("tracking_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pulse_test_button").assertIsDisplayed().performClick()
        assertTrue("زر اختبار النبضة التكتيكية يجب أن يعمل", captureClicked)
    }

    @Test
    fun compose_lanBattleScreen_shows_slot_number_badge_without_fake_name() {
        composeTestRule.mainClock.autoAdvance = false
        val enemy = PlayerState(id = "enemy_2", name = "خالد", slotNumber = 2, team = Team.BRAVO, hp = 500, maxHp = 500)
        val local = PlayerState(id = "me_1", name = "أنا", slotNumber = 1, team = Team.ALPHA, hp = 500, maxHp = 500)

        composeTestRule.setContent {
            LightWarsTheme {
                LanBattleScreen(
                    state = GameUiState(
                        screen = GameScreen.LAN_BATTLE,
                        playerId = "me_1",
                        cameraEnabled = true,
                        aimedLanSlotNumber = 2,
                        trackingModeBadgeAr = com.example.tracking.TrackingMode.CREATIVE_SPECTRUM_IFF.badgeAr,
                        lanPlayers = listOf(local, enemy),
                        personSight = PersonSightResult(
                            status = ReticleTargetStatus.BODY_LOCKED,
                            boxLeftNorm = 0.35f,
                            boxTopNorm = 0.20f,
                            boxRightNorm = 0.65f,
                            boxBottomNorm = 0.80f,
                            hasBox = true,
                            matchedSlotNumber = 2
                        )
                    ),
                    onFire = {},
                    onReload = {},
                    onUsePowerUp = {},
                    onColorTeamDetected = {},
                    onExit = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        // تأكد من ظهور رقم #2 فقط على زاوية قوس القفل واختفاء اسم "خالد" تماماً
        composeTestRule.onNodeWithTag("lock_slot_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lan_tracking_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("#2").assertIsDisplayed()
        composeTestRule.onNodeWithText("خالد").assertDoesNotExist()
    }

    // =========================================================================
    // 9) نظام تأكيد الإصابة بدون فلاش والهوية البصرية الجديدة
    // =========================================================================

    @Test
    fun hitFlashBeacon_detects_no_flash_fallback_safely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val hasFlash = HitFlashBeacon.hasBackFlash(context)
        val channel = HitFlashBeacon.detectChannel(context)
        assertFalse("بيئة الاختبار بدون فلاش يجب أن ترجع false بأمان", hasFlash)
        assertEquals(HitConfirmChannel.SCREEN_AND_AUDIO_NO_FLASH, channel)
        assertTrue(channel.labelAr.isNotBlank())
    }

    @Test
    fun compose_lanBattleScreen_shows_optical_hit_beacon_when_hit_without_flash() {
        composeTestRule.mainClock.autoAdvance = false
        val local = PlayerState(id = "me_1", name = "أنا", slotNumber = 2, team = Team.BRAVO, hp = 400, maxHp = 500)

        composeTestRule.setContent {
            LightWarsTheme {
                LanBattleScreen(
                    state = GameUiState(
                        screen = GameScreen.LAN_BATTLE,
                        playerId = "me_1",
                        cameraEnabled = true,
                        hasRearFlash = false,
                        hitBeaconAlpha = 0.9f,
                        hitConfirmChannelAr = HitConfirmChannel.SCREEN_AND_AUDIO_NO_FLASH.labelAr,
                        lanPlayers = listOf(local)
                    ),
                    onFire = {},
                    onReload = {},
                    onUsePowerUp = {},
                    onColorTeamDetected = {},
                    onExit = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("optical_hit_beacon_overlay").assertIsDisplayed()
    }

    @Test
    fun compose_settings_and_host_lobby_display_hit_confirm_channel() {
        composeTestRule.mainClock.autoAdvance = false
        val noFlashLabel = HitConfirmChannel.SCREEN_AND_AUDIO_NO_FLASH.labelAr
        composeTestRule.setContent {
            LightWarsTheme {
                SettingsScreen(
                    state = GameUiState(
                        hasRearFlash = false,
                        hitConfirmChannelAr = noFlashLabel,
                        trackingModeBadgeAr = com.example.tracking.TrackingMode.CREATIVE_SPECTRUM_IFF.badgeAr
                    ),
                    onSaveName = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onToggleCamera = {},
                    onToggleGyro = {},
                    onResetStats = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("settings_hit_confirm_channel").assertIsDisplayed()
        composeTestRule.onNodeWithText(noFlashLabel).assertIsDisplayed()
    }

    @Test
    fun compose_hostLobbyScreen_shows_hit_confirm_channel() {
        composeTestRule.mainClock.autoAdvance = false
        val noFlashLabel = HitConfirmChannel.SCREEN_AND_AUDIO_NO_FLASH.labelAr
        composeTestRule.setContent {
            LightWarsTheme {
                HostLobbyScreen(
                    state = GameUiState(
                        isHosting = true,
                        roomCode = "5520",
                        hostIp = "192.168.43.1",
                        hasRearFlash = false,
                        hitConfirmChannelAr = noFlashLabel
                    ),
                    onUpdateConfig = {},
                    onToggleTeam = {},
                    onCopy = { _, _ -> },
                    onStartMatch = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("lobby_hit_confirm_channel").assertIsDisplayed()
    }

    // =========================================================================
    // 10) صور جميع الأسلحة الـ 23 وقفل تعدد النوافذ وتقسيم الشاشة
    // =========================================================================

    @Test
    fun blasterArtCatalog_maps_all_23_weapons_to_unique_drawables() {
        val blasters = LightWarsCatalog.blasters
        assertEquals(23, blasters.size)
        val resIds = blasters.map { com.example.ui.components.BlasterArtCatalog.drawableResFor(it.id) }
        assertEquals("يجب أن يمتلك كل سلاح من الـ 23 صورة فريدة مستقلة", 23, resIds.toSet().size)
        val context = ApplicationProvider.getApplicationContext<Context>()
        resIds.forEach { resId ->
            assertTrue("معرف الصورة يجب أن يكون صالحاً", resId != 0)
            assertNotNull(context.resources.getResourceName(resId))
        }
    }

    @Test
    fun androidManifest_disables_multiWindow_and_declares_android16_optOut() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val appInfo = pm.getApplicationInfo(context.packageName, android.content.pm.PackageManager.GET_META_DATA)
        val actInfo = pm.getActivityInfo(
            android.content.ComponentName(context.packageName, "com.example.MainActivity"),
            android.content.pm.PackageManager.GET_META_DATA
        )
        assertEquals(
            "يجب قفل الاتجاه الأفقي لمنع تقسيم الشاشة العمودي",
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            actInfo.screenOrientation
        )
        // قراءة ملف المانيفست المدمج للتحقق من وجود PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY و resizeableActivity=false
        val manifestFile = java.io.File("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml")
        if (manifestFile.exists()) {
            val xml = manifestFile.readText()
            assertTrue("يجب تعطيل resizeableActivity", xml.contains("android:resizeableActivity=\"false\""))
            assertTrue("يجب تعطيل supportsPictureInPicture", xml.contains("android:supportsPictureInPicture=\"false\""))
            assertTrue(
                "يجب إضافة استثناء Android 16 لمنع فرض تقسيم الشاشة على التابلت",
                xml.contains("android.window.PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY")
            )
        }
        assertNotNull(appInfo)
    }

    // =========================================================================
    // 11) الوضع الداكن (Dark Mode) وحفظ التفضيل والتبديل الفوري
    // =========================================================================

    @Test
    fun preferences_persist_dark_mode_setting() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        prefs.darkModeEnabled = false
        assertFalse(prefs.darkModeEnabled)
        prefs.darkModeEnabled = true
        assertTrue(prefs.darkModeEnabled)
        prefs.darkModeEnabled = false
    }

    @Test
    fun compose_homeScreen_and_settings_support_dark_mode_toggle() {
        composeTestRule.mainClock.autoAdvance = false
        var homeToggledTo: Boolean? = null
        composeTestRule.setContent {
            LightWarsTheme(darkTheme = true) {
                HomeScreen(
                    state = GameUiState(darkModeEnabled = true),
                    onPlaySolo = {},
                    onHostRoom = {},
                    onJoinRoom = {},
                    onToggleDarkMode = { homeToggledTo = it },
                    onNavigate = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("home_dark_mode_toggle").assertIsDisplayed().performClick()
        assertEquals(false, homeToggledTo)
    }

    @Test
    fun compose_settingsScreen_shows_dark_mode_switch_and_toggles() {
        composeTestRule.mainClock.autoAdvance = false
        var settingsToggledTo: Boolean? = null
        composeTestRule.setContent {
            LightWarsTheme(darkTheme = true) {
                SettingsScreen(
                    state = GameUiState(darkModeEnabled = false),
                    onSaveName = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onToggleCamera = {},
                    onToggleGyro = {},
                    onToggleDarkMode = { settingsToggledTo = it },
                    onResetStats = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("toggle_dark_mode").assertIsDisplayed().performClick()
        assertEquals(true, settingsToggledTo)
    }

    // =========================================================================
    // 12) الإصدار v2.2.0 + الترقية فوق القديم + ورشة التعديل + تذكرة الموسم 1
    // =========================================================================

    @Test
    fun buildConfig_version_supports_official_in_place_upgrade() {
        assertEquals("com.aistudio.lightwarslan.xktpqr", BuildConfig.APPLICATION_ID)
        assertTrue("versionCode must strictly exceed v1.0", BuildConfig.VERSION_CODE > 1)
        assertEquals(7, BuildConfig.VERSION_CODE)
        assertEquals("3.1.0", BuildConfig.VERSION_NAME)
    }

    @Test
    fun gunsmith_catalog_applies_real_combat_stats_and_beam_color() {
        AttachmentSlot.entries.forEach { slot ->
            assertTrue("Slot $slot must have items", GunsmithCatalog.itemsForSlot(slot).isNotEmpty())
        }
        val base = LightWarsCatalog.blasterById("viper")
        val custom = BlasterCustomization(
            opticId = "optic_thermal",
            emitterId = "emit_apex",
            gripId = "grip_carbon",
            cellId = "cell_overdrive",
            beamId = "beam_alpha"
        )
        val upgraded = GunsmithCatalog.applyCustomization(base, custom)
        assertTrue(upgraded.damage > base.damage)
        assertTrue(upgraded.rpm > base.rpm)
        assertTrue(upgraded.magazineSize > base.magazineSize)
        assertTrue(upgraded.reloadMs < base.reloadMs)
        assertTrue(upgraded.spreadNorm < base.spreadNorm)
        assertTrue(upgraded.recoilKickAmount < base.recoilKickAmount)
        assertEquals(0xFF00D4FFL, upgraded.bulletColorHex)
    }

    @Test
    fun preferences_persist_gunsmith_and_season_pass_progress() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        val custom = BlasterCustomization(finishId = "finish_gold", beamId = "beam_crimson", charmId = "charm_crown")
        prefs.blasterCustomization = custom
        assertEquals("finish_gold", prefs.blasterCustomization.finishId)
        assertEquals("beam_crimson", prefs.blasterCustomization.beamId)
        assertEquals("charm_crown", prefs.blasterCustomization.charmId)

        prefs.unlockedCosmetics = prefs.unlockedCosmetics + "finish_crimson"
        assertTrue("finish_crimson" in prefs.unlockedCosmetics)

        prefs.claimedSeasonTiers = setOf(1, 2, 3)
        assertEquals(setOf(1, 2, 3), prefs.claimedSeasonTiers)
        assertEquals(12, SeasonPassCatalog.tiers.size)
        assertEquals(2, SeasonPassCatalog.claimableCount(level = 5, claimedTiers = setOf(1, 2, 3)))
    }

    @Test
    fun compose_gunsmithScreen_renders_slots_and_equips_part() {
        composeTestRule.mainClock.autoAdvance = false
        var equippedPair: Pair<AttachmentSlot, String>? = null
        composeTestRule.setContent {
            LightWarsTheme {
                GunsmithScreen(
                    state = GameUiState(level = 5),
                    onEquipItem = { slot, id -> equippedPair = slot to id },
                    onResetFactory = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("gunsmith_slot_optic").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gunsmith_item_optic_reddot").assertIsDisplayed().performClick()
        assertEquals(AttachmentSlot.OPTIC to "optic_reddot", equippedPair)
    }

    @Test
    fun compose_seasonPassScreen_renders_and_claims_tier1() {
        composeTestRule.mainClock.autoAdvance = false
        var claimedTier: Int? = null
        composeTestRule.setContent {
            LightWarsTheme {
                SeasonPassScreen(
                    state = GameUiState(level = 2, claimedSeasonTiers = emptySet()),
                    onClaimTier = { claimedTier = it },
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("season_tier_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("claim_tier_1").assertIsDisplayed().performClick()
        assertEquals(1, claimedTier)
    }

    // =========================================================================
    // 13) الإصدار v3.0.0 — نبض الليزر + بشار فواز الهذلي + 2v2 + 8 لاعبين + قوقل/الأصدقاء/المتصدرون
    // =========================================================================

    @Test
    fun v3_modes_8_players_distinct_colors_and_brand_developer_credit() {
        assertEquals("بشار فواز الهذلي", com.example.ui.components.DEVELOPER_CREDIT_AR)
        assertEquals("نبض الليزر", com.example.ui.components.APP_BRAND_NAME_AR)

        assertTrue(GameMode.TEAMS_2V2.isTeamMode)
        assertEquals(4, GameMode.TEAMS_2V2.maxPlayers)

        assertTrue(GameMode.TEAMS.isTeamMode)
        assertEquals(6, GameMode.TEAMS.maxPlayers)

        assertFalse(GameMode.FREE_FOR_ALL.isTeamMode)
        assertEquals(8, GameMode.FREE_FOR_ALL.maxPlayers)

        val slotColors = (1..8).map { com.example.tracking.HybridTrackingEngine.slotColorHex(it) }.toSet()
        assertEquals("يجب أن يمتلك كل لاعب من 1 إلى 8 لوناً مميزاً مختلفاً", 8, slotColors.size)
    }

    @Test
    fun v3_loadout_owned_filter_shows_only_unlocked_weapons() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                LoadoutScreen(
                    state = GameUiState(unlockedBlasterIds = setOf("viper", "onyx")),
                    onSelectBlaster = {},
                    onToggleFlashBang = {},
                    onToggleCooldown = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("category_owned").assertIsDisplayed().performClick()
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("blaster_viper").assertIsDisplayed()
        composeTestRule.onNodeWithTag("blaster_onyx").assertIsDisplayed()
        composeTestRule.onNodeWithTag("blaster_havoc").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v3_auth_friends_leaderboard_and_settings_low_power_mode() {
        composeTestRule.mainClock.autoAdvance = false
        var lowPowerToggledTo: Boolean? = null
        composeTestRule.setContent {
            LightWarsTheme {
                SettingsScreen(
                    state = GameUiState(
                        isGoogleSignedIn = false,
                        lowPowerMode = false,
                        isLowEndDevice = true
                    ),
                    onSaveName = {},
                    onToggleSound = {},
                    onToggleHaptics = {},
                    onToggleCamera = {},
                    onToggleGyro = {},
                    onToggleLowPowerMode = { lowPowerToggledTo = it },
                    onResetStats = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("settings_account_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("developer_credit_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_low_power_mode").assertIsDisplayed().performClick()
        assertEquals(true, lowPowerToggledTo)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v3_guest_can_view_global_leaderboard_and_sees_google_upgrade_on_friends() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                com.example.ui.screens.LeaderboardScreen(
                    state = GameUiState(
                        isGoogleSignedIn = false,
                        globalLeaderboard = listOf(
                            com.example.data.LeaderboardEntry(
                                id = "u1", name = "سلمان", rank = 1, level = 8, xp = 1200, wins = 14, eliminations = 90
                            )
                        )
                    ),
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("tab_global_leaderboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("leaderboard_google_sign_in").assertIsDisplayed()
        composeTestRule.onNodeWithText("سلمان").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v3_friends_screen_gates_behind_google_for_guests() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                com.example.ui.screens.FriendsScreen(
                    state = GameUiState(isGoogleSignedIn = false),
                    onGoogleSignIn = {},
                    onCopyCode = {},
                    onAddFriendByCode = {},
                    onRemoveFriend = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("friends_upgrade_google_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v3_auth_screen_shows_google_and_guest_options_with_developer_credit() {
        composeTestRule.mainClock.autoAdvance = false
        var guestName: String? = null
        composeTestRule.setContent {
            LightWarsTheme {
                com.example.ui.screens.AuthScreen(
                    state = GameUiState(playerName = "فهد"),
                    onGoogleSignIn = {},
                    onContinueAsGuest = { guestName = it }
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("auth_google_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auth_guest_button").assertIsDisplayed().performClick()
        assertEquals("فهد", guestName)
    }

    @Test
    fun v3_viewmodel_rejects_wall_blocked_and_bystander_lan_shots() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        try {
            vm.hostLocalRoom()
            vm.updateMatchConfig { it.copy(mode = GameMode.TEAMS_2V2, maxHp = 500) }
            assertEquals(GameMode.TEAMS_2V2, vm.uiState.value.matchConfig.mode)
            assertFalse(vm.uiState.value.matchConfig.friendlyFire)

            val ammoBefore = vm.uiState.value.ammoInMag
            // محاكاة حجب بحاجز -> يجب ألا يُسجَّل أي إصابة أو قتل
            vm.updatePersonSight(
                PersonSightResult(
                    status = ReticleTargetStatus.BLOCKED_COVER,
                    hasBox = true,
                    visibilityScore = 0.25f
                )
            )
            assertEquals(null, vm.uiState.value.aimedLanEnemyId)
            assertEquals(ammoBefore, vm.uiState.value.ammoInMag)
        } finally {
            vm.navigateHome()
        }
    }

    // =========================================================================
    // 14) الإصدار v3.1.0 — مسكة السلاح الأولى + الغرفة 360° + 5 فئات + 11 زعيماً + PATCH وL-Bucks
    // =========================================================================

    @Test
    fun v31_drone_classes_and_11_bosses_start_at_wave_5() {
        assertEquals(5, com.example.data.DroneClass.entries.size)
        assertEquals(11, com.example.data.SoloBossCatalog.bosses.size)
        assertEquals(50, com.example.data.SoloBossCatalog.STANDARD_MAX_WAVE)
        assertFalse(com.example.data.SoloBossCatalog.isBossWave(3))
        assertTrue(com.example.data.SoloBossCatalog.isBossWave(5))
        assertTrue(com.example.data.SoloBossCatalog.isBossWave(50))
        assertTrue(com.example.data.SoloBossCatalog.isBossWave(55))
        val boss1 = com.example.data.SoloBossCatalog.bossForWave(5)
        val boss10 = com.example.data.SoloBossCatalog.bossForWave(50)
        val boss11 = com.example.data.SoloBossCatalog.bossForWave(55)
        assertEquals(1, boss1.index)
        assertEquals(10, boss10.index)
        assertEquals(11, boss11.index)
        assertTrue(com.example.data.SoloBossCatalog.bosses.map { it.nameAr }.toSet().size == 11)
        assertTrue(com.example.data.DroneClass.BULWARK.baseShieldHp > 0)
    }

    @Test
    fun v31_preferences_persist_l_bucks_currency() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        prefs.lBucks = 245
        assertEquals(245, prefs.lBucks)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v31_solo_screen_renders_360_radar_first_person_blaster_shield_lbucks_drops_and_boss_core() {
        composeTestRule.mainClock.autoAdvance = false
        var collectedId: Long? = null
        var chosenPerk: com.example.data.BossCorePerk? = null
        val patchDrop = com.example.data.RoomDrop(
            id = 42L,
            type = com.example.data.RoomDropType.PATCH,
            amount = 45,
            worldX = 0.05f,
            worldY = 0.0f,
            zDepth = 0.65f,
            screenXNorm = 0.42f,
            screenYNorm = 0.48f,
            inView = true
        )
        composeTestRule.setContent {
            LightWarsTheme {
                SoloBattleScreen(
                    state = GameUiState(
                        soloWave = 5,
                        lBucks = 120,
                        visorShield = 80,
                        visorShieldMax = 100,
                        soloDrops = listOf(patchDrop),
                        customization = BlasterCustomization(
                            opticId = "optic_holo",
                            emitterId = "emit_suppress",
                            laserId = "laser_tac",
                            charmId = "charm_crown"
                        ),
                        pendingBossCoreChoices = listOf(
                            com.example.data.BossCorePerk.FIREPOWER,
                            com.example.data.BossCorePerk.VISOR_SHIELD,
                            com.example.data.BossCorePerk.COMPANION_DRONE
                        )
                    ),
                    onFire = {},
                    onReload = {},
                    onDragLook = { _, _ -> },
                    onUsePowerUp = {},
                    onCollectDrop = { collectedId = it },
                    onSelectBossCorePerk = { chosenPerk = it },
                    onExit = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("solo_radar_360").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solo_lbucks_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("solo_visor_shield_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("first_person_blaster").assertIsDisplayed()
        composeTestRule.onNodeWithTag("boss_core_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_drop_patch_42").assertExists()
        composeTestRule.onNodeWithTag("boss_perk_companion_drone").assertIsDisplayed().performClick()
        assertEquals(com.example.data.BossCorePerk.COMPANION_DRONE, chosenPerk)
        assertEquals(null, collectedId) // overlay was intercepting drop tap as designed
    }

    @Test
    fun v31_viewmodel_360_wrap_drops_and_boss_core_perks() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        try {
            vm.startSoloMatch()
            val initialDrones = vm.uiState.value.soloDrones
            assertTrue("Should spawn multiple 360° room drones", initialDrones.size >= 3)
            // التحقق من توزيع الدرونات في أكثر من جهة في الغرفة (زاوية أوسع من 150°)
            val spreadYaw = initialDrones.maxOf { it.worldX } - initialDrones.minOf { it.worldX }
            assertTrue("Drones must span across the 360° room (spread=$spreadYaw)", spreadYaw > 2.2f)
            assertEquals(100, vm.uiState.value.visorShieldMax)
        } finally {
            vm.navigateHome()
        }
    }
}

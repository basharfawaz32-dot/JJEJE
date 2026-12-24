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
import com.example.ui.components.isTabletLayout
import com.example.ui.screens.CratesScreen
import com.example.ui.screens.GunsmithScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HostLobbyScreen
import com.example.ui.screens.LanBattleScreen
import com.example.ui.screens.LoadoutScreen
import com.example.ui.screens.SeasonPassScreen
import com.example.ui.screens.SettingsScreen
import com.example.network.LanNetworkManager
import com.example.tracking.HitConfirmChannel
import com.example.tracking.HitFlashBeacon
import com.example.ui.components.FirstPersonBlasterView
import com.example.ui.theme.LightWarsTheme
import com.example.viewmodel.GameViewModel
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import java.io.BufferedReader
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun viewModel_host_lobby_powerups_and_loadout_flows() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)

        // مبرد السلاح يعيد تعبئة المخزن ويبرد السلاح فوراً
        vm.usePowerUp(PowerUpType.COOLDOWN)
        var s = vm.uiState.value
        assertEquals(s.selectedBlaster.magazineSize, s.ammoInMag)
        assertEquals(0f, s.heat, 0.001f)
        assertFalse(s.isOverheated)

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
        assertEquals(8, s.matchConfig.maxPlayers)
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
        var hostClicked = false

        composeTestRule.setContent {
            LightWarsTheme {
                HomeScreen(
                    state = GameUiState(playerName = "خالد", level = 4, pendingLootBoxes = listOf(LootRarity.EPIC)),
                    onHostRoom = { hostClicked = true },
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
        composeTestRule.onNodeWithTag("host_lan_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("join_lan_button").assertIsDisplayed()
        assertTrue("زر إنشاء غرفة يجب أن يستجيب للضغط", hostClicked)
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
        assertTrue("Dark mode must default to true in v4.0.1", prefs.darkModeEnabled)
        prefs.darkModeEnabled = false
        assertFalse(prefs.darkModeEnabled)
        prefs.darkModeEnabled = true
        assertTrue(prefs.darkModeEnabled)
    }

    @Test
    fun compose_homeScreen_and_settings_support_dark_mode_toggle() {
        composeTestRule.mainClock.autoAdvance = false
        var homeToggledTo: Boolean? = null
        composeTestRule.setContent {
            LightWarsTheme(darkTheme = true) {
                HomeScreen(
                    state = GameUiState(darkModeEnabled = true),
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
        assertEquals(9, BuildConfig.VERSION_CODE)
        assertEquals("4.0.1", BuildConfig.VERSION_NAME)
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
    fun v4_solo_mode_removed_and_lan_modes_unified() {
        assertEquals(
            setOf(GameMode.TEAMS_2V2, GameMode.FREE_FOR_ALL, GameMode.TEAMS),
            GameMode.entries.toSet()
        )
        assertEquals(12, GameScreen.entries.size)
        assertFalse(GameScreen.entries.any { it.name.contains("SOLO") })
    }

    @Test
    fun v4_preferences_persist_l_bucks_currency() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        prefs.lBucks = 245
        assertEquals(245, prefs.lBucks)
    }

    @Test
    fun v4_viewmodel_host_lobby_modes_and_team_toggle() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = GameViewModel(app)
        try {
            vm.hostLocalRoom()
            val s = vm.uiState.value
            assertEquals(GameScreen.HOST_LOBBY, s.screen)
            assertTrue(s.isHosting)
            assertEquals(4, s.roomCode.length)
            assertEquals(1, s.lanPlayers.size)

            vm.updateMatchConfig { it.copy(mode = GameMode.FREE_FOR_ALL, durationSec = 240, maxHp = 600) }
            assertEquals(8, vm.uiState.value.matchConfig.maxPlayers)
            assertEquals(Team.NONE, vm.uiState.value.lanPlayers.first().team)

            vm.updateMatchConfig { it.copy(mode = GameMode.TEAMS_2V2) }
            assertEquals(4, vm.uiState.value.matchConfig.maxPlayers)
            assertEquals(Team.ALPHA, vm.uiState.value.lanPlayers.first().team)

            vm.updateMatchConfig { it.copy(mode = GameMode.TEAMS) }
            assertEquals(6, vm.uiState.value.matchConfig.maxPlayers)
            assertEquals(Team.ALPHA, vm.uiState.value.lanPlayers.first().team)
            vm.togglePlayerTeam(vm.uiState.value.playerId)
            assertEquals(Team.BRAVO, vm.uiState.value.lanPlayers.first().team)
        } finally {
            vm.navigateHome()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v4_lan_battle_renders_clean_handless_blaster_ads_and_inspect_controls() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                LanBattleScreen(
                    state = GameUiState(
                        screen = GameScreen.LAN_BATTLE,
                        cameraEnabled = false,
                        selectedBlasterId = "gepard",
                        ammoInMag = 30,
                        countdownValue = 0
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
        composeTestRule.onNodeWithTag("first_person_blaster").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lan_ads_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("lan_inspect_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("lan_reload_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lan_fire_button").assertIsDisplayed()
    }

    // =========================================================================
    // 15) الإصدار v4.0.1 — اليد القتالية + الوضع الداكن الافتراضي + التحصين الأمني
    // =========================================================================

    @Test
    fun v4_0_1_lan_network_sanitizes_inputs_and_enforces_bounded_line() {
        assertEquals("مقاتل", LanNetworkManager.sanitizePlayerName("   <>\n\r\t  "))
        val cleanName = LanNetworkManager.sanitizePlayerName("أحمد\n<script>1234567890")
        assertFalse(cleanName.contains('\n'))
        assertFalse(cleanName.contains('<'))
        assertTrue(cleanName.length <= 16)

        assertEquals("viper", LanNetworkManager.sanitizeBlasterId("hacked_railgun"))
        assertEquals("gepard", LanNetworkManager.sanitizeBlasterId("gepard"))

        val validReader = BufferedReader(StringReader("{\"type\":\"PING\"}\n"))
        assertEquals("{\"type\":\"PING\"}", LanNetworkManager.readBoundedLine(validReader, maxLen = 64))

        val oversized = "A".repeat(120) + "\n"
        val oversizedReader = BufferedReader(StringReader(oversized))
        var threw = false
        try {
            LanNetworkManager.readBoundedLine(oversizedReader, maxLen = 64)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Oversized socket line must throw IllegalArgumentException", threw)
    }

    @Test
    fun v4_0_1_preferences_sanitize_player_name_and_default_dark_mode() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = GamePreferences(context)
        prefs.playerName = "  <b>بطل\nالساحة</b>  "
        assertEquals("bبطلالساحة/b", prefs.playerName)
        prefs.playerName = "<>\t\n"
        assertEquals("مقاتل", prefs.playerName)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun v4_0_1_first_person_blaster_renders_tactical_armored_hands_in_hip_and_ads() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme(darkTheme = true) {
                FirstPersonBlasterView(
                    weapon = LightWarsCatalog.blasterById("gepard"),
                    customization = BlasterCustomization(finishId = "finish_gold", beamId = "beam_crimson"),
                    muzzleFlashAlpha = 0.7f,
                    isAimedAtTarget = true,
                    isAds = true,
                    inspectProgress = 0.3f,
                    recoilKick = 0.5f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("first_person_blaster").assertIsDisplayed()
    }

    @Test
    fun v4_1_0_blaster3d_meshes_build_all_23_weapons_hands_and_attachments() {
        val baseCustom = BlasterCustomization()
        LightWarsCatalog.blasters.forEach { blaster ->
            val previewRig = com.example.ui.components.Blaster3DMeshes.buildWeapon(
                blaster = blaster,
                customization = baseCustom,
                forPreview = true,
                showHands = false
            )
            val meshCount = previewRig.root.countMeshNodes()
            assertTrue("سلاح ${blaster.id} يجب أن يحتوي مجسمات 3D مكتملة ($meshCount)", meshCount > 15)
            assertEquals(0, previewRig.handsRoot.children.size)

            val fpRig = com.example.ui.components.Blaster3DMeshes.buildWeapon(
                blaster = blaster,
                customization = baseCustom,
                forPreview = false,
                showHands = true
            )
            assertTrue("وضع المعركة للسلاح ${blaster.id} يجب أن يبني الأيدي القتالية", fpRig.handsRoot.children.isNotEmpty())
            assertTrue(fpRig.root.countMeshNodes() > meshCount)
        }

        val viper = LightWarsCatalog.blasterById("viper")
        val bareRig = com.example.ui.components.Blaster3DMeshes.buildWeapon(
            blaster = viper,
            customization = BlasterCustomization(
                opticId = "optic_iron",
                emitterId = "emit_std",
                gripId = "grip_std",
                laserId = "laser_off",
                charmId = "charm_none"
            ),
            forPreview = true,
            showHands = false
        )
        val moddedRig = com.example.ui.components.Blaster3DMeshes.buildWeapon(
            blaster = viper,
            customization = BlasterCustomization(
                finishId = "finish_gold",
                opticId = "optic_holo",
                emitterId = "emit_suppress",
                gripId = "grip_angled",
                cellId = "cell_overdrive",
                laserId = "laser_dual",
                charmId = "charm_crown"
            ),
            forPreview = true,
            showHands = false
        )
        assertTrue(
            "إضافات ورشة التعديل يجب أن تضيف قطعاً ثلاثية الأبعاد للمجسم",
            moddedRig.root.countMeshNodes() > bareRig.root.countMeshNodes()
        )
    }

    @Test
    fun v4_1_0_lan_android_to_android_host_only_lobby_handshake_succeeds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val hostScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        val clientScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

        val hostJoinedLatch = java.util.concurrent.CountDownLatch(1)
        val clientConnectedLatch = java.util.concurrent.CountDownLatch(1)
        var joinedClientName: String? = null
        var clientFailureReason: String? = null
        var clientDisconnectedPrematurely = false

        lateinit var hostManager: LanNetworkManager
        lateinit var clientManager: LanNetworkManager

        hostManager = LanNetworkManager(
            context = context,
            scope = hostScope,
            listener = object : LanNetworkManager.Listener {
                override fun onRoomsUpdated(rooms: List<com.example.data.DiscoveredRoom>) {}
                override fun onClientConnectedToHost(hostIp: String) {}
                override fun onClientConnectionFailed(reasonAr: String) {}
                override fun onClientDisconnected() {}
                override fun onServerStateReceived(
                    players: List<PlayerState>,
                    config: MatchConfig,
                    timeRemainingSec: Int,
                    matchActive: Boolean,
                    roomCode: String,
                    hostName: String
                ) {}
                override fun onCombatEventReceived(event: org.json.JSONObject) {}
                override fun onMatchStartedFromHost(countdownSec: Int) {}
                override fun onMatchEndedFromHost(winnerLabelAr: String) {}
                override fun onHostReceiveClientJoin(
                    clientId: String,
                    name: String,
                    rank: Int,
                    blasterId: String,
                    laserColorHex: Long
                ) {
                    joinedClientName = name
                    hostJoinedLatch.countDown()
                }
                override fun onHostReceiveClientLeave(clientId: String) {}
                override fun onHostReceiveClientShot(
                    shooterId: String,
                    targetId: String?,
                    damage: Int,
                    colorHex: Long,
                    coverClear: Boolean,
                    sightLocked: Boolean,
                    visibilityScore: Float
                ) {}
                override fun onHostReceiveClientPowerUp(senderId: String, powerUp: PowerUpType) {}
                override fun onHostReceiveClientTeamToggle(clientId: String) {}
                override fun onHostReceiveClientLoadoutUpdate(clientId: String, blasterId: String, laserColorHex: Long) {}
            }
        )

        clientManager = LanNetworkManager(
            context = context,
            scope = clientScope,
            listener = object : LanNetworkManager.Listener {
                override fun onRoomsUpdated(rooms: List<com.example.data.DiscoveredRoom>) {}
                override fun onClientConnectedToHost(hostIp: String) {
                    clientConnectedLatch.countDown()
                }
                override fun onClientConnectionFailed(reasonAr: String) {
                    clientFailureReason = reasonAr
                }
                override fun onClientDisconnected() {
                    clientDisconnectedPrematurely = true
                }
                override fun onServerStateReceived(
                    players: List<PlayerState>,
                    config: MatchConfig,
                    timeRemainingSec: Int,
                    matchActive: Boolean,
                    roomCode: String,
                    hostName: String
                ) {}
                override fun onCombatEventReceived(event: org.json.JSONObject) {}
                override fun onMatchStartedFromHost(countdownSec: Int) {}
                override fun onMatchEndedFromHost(winnerLabelAr: String) {}
                override fun onHostReceiveClientJoin(clientId: String, name: String, rank: Int, blasterId: String, laserColorHex: Long) {}
                override fun onHostReceiveClientLeave(clientId: String) {}
                override fun onHostReceiveClientShot(
                    shooterId: String,
                    targetId: String?,
                    damage: Int,
                    colorHex: Long,
                    coverClear: Boolean,
                    sightLocked: Boolean,
                    visibilityScore: Float
                ) {}
                override fun onHostReceiveClientPowerUp(senderId: String, powerUp: PowerUpType) {}
                override fun onHostReceiveClientTeamToggle(clientId: String) {}
                override fun onHostReceiveClientLoadoutUpdate(clientId: String, blasterId: String, laserColorHex: Long) {}
            }
        )

        try {
            val hostResult = hostManager.startHostServer(
                LanNetworkManager.BeaconInfo(
                    hostName = "المضيف",
                    roomCode = "ABCD",
                    mode = GameMode.TEAMS,
                    playerCount = 1,
                    maxPlayers = 6,
                    isStarted = false
                )
            )
            assertTrue("تشغيل السيرفر المحلي يجب أن ينجح", hostResult.isSuccess)

            clientManager.joinRoomByIp(
                ip = "127.0.0.1",
                port = LanNetworkManager.TCP_PORT,
                playerId = "android_client_2",
                playerName = "مقاتل_2",
                rank = 3,
                blasterId = "onyx",
                laserColorHex = 0xFFFF2A6DL
            )

            val deadlineMs = System.currentTimeMillis() + 5000L
            while (System.currentTimeMillis() < deadlineMs &&
                (hostJoinedLatch.count > 0 || clientConnectedLatch.count > 0)
            ) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                Thread.sleep(40)
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()

            assertEquals("لا يجب حدوث خطأ اتصال عند انضمام أندرويد إلى مضيف وحيد", null, clientFailureReason)
            assertFalse("لا يجب انقطاع الاتصال فوراً بعد المصافحة", clientDisconnectedPrematurely)
            assertEquals("يجب أن يتصل العميل بالمضيف بنجاح", 0L, clientConnectedLatch.count)
            assertEquals("يجب أن يستلم المضيف طلب انضمام العميل", 0L, hostJoinedLatch.count)
            assertEquals("مقاتل_2", joinedClientName)
        } finally {
            clientManager.stopAll()
            hostManager.stopAll()
        }
    }

    // =========================================================================
    // 16) الإصدار v4.1.1 — تصوير الوجه والملابس + وضع الأداء المحسّن + مؤثرات الطلق
    // =========================================================================

    @Test
    fun v4_1_1_face_plus_outfit_signature_disambiguates_identical_clothes() {
        val neutralBlack = List(12) { 1f / 12f }
        // لاعبان يرتديان قميصاً أسود متطابقاً، لكن لكل منهما بصمة وجه مختلفة
        val playerAFair = com.example.tracking.OutfitSignature(
            hueBins = neutralBlack,
            avgSat = 0.08f,
            avgVal = 0.12f,
            faceHue = 22f,
            faceSat = 0.25f,
            faceVal = 0.88f
        )
        val playerBDark = com.example.tracking.OutfitSignature(
            hueBins = neutralBlack,
            avgSat = 0.08f,
            avgVal = 0.12f,
            faceHue = 24f,
            faceSat = 0.58f,
            faceVal = 0.34f
        )

        val compactA = playerAFair.toCompactString()
        val parsedA = com.example.tracking.OutfitSignature.fromCompactString(compactA)
        assertNotNull("يجب فك ترميز بصمة الوجه + الملابس (6 أجزاء) بنجاح", parsedA)
        assertTrue(parsedA!!.hasFaceZone)

        val selfSim = com.example.tracking.HybridTrackingEngine.computeOutfitSimilarity(playerAFair, parsedA)
        val diffSim = com.example.tracking.HybridTrackingEngine.computeOutfitSimilarity(playerAFair, playerBDark)
        assertTrue("تطابق نفس اللاعب يجب أن يكون أعلى من 0.95 ($selfSim)", selfSim > 0.95f)
        assertTrue("اختلاف بصمة الوجه مع تشابه الملابس يجب أن يميز اللاعبين ($diffSim < $selfSim)", diffSim < 0.88f && diffSim < selfSim)
    }

    @Test
    fun v4_1_1_viewmodel_identity_capture_syncs_and_lowpower_ads_sniper_fx() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = GamePreferences(app)
        prefs.hasCompletedAuthChoice = true
        prefs.unlockedBlasters = prefs.unlockedBlasters + "kestrel"

        val vm = GameViewModel(app)
        try {
            vm.hostLocalRoom()
            assertFalse(vm.uiState.value.showIdentityScanner)
            vm.openIdentityScanner()
            assertTrue("فتح نافذة تصوير الوجه والملابس يجب أن يحدّث الحالة", vm.uiState.value.showIdentityScanner)

            val sampleSig = com.example.tracking.OutfitSignature(
                hueBins = listOf(0.8f, 0.2f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                avgSat = 0.72f,
                avgVal = 0.65f,
                faceHue = 21f,
                faceSat = 0.34f,
                faceVal = 0.78f
            ).toCompactString()

            vm.captureOutfitSignature(sampleSig)
            assertFalse(vm.uiState.value.showIdentityScanner)
            assertTrue(vm.uiState.value.outfitCaptured)
            assertEquals(sampleSig, vm.uiState.value.myOutfitSigCompact)
            assertEquals(sampleSig, vm.uiState.value.localLanPlayer?.outfitSigCompact)

            vm.toggleLowPowerMode(true)
            assertTrue(vm.uiState.value.lowPowerMode)

            vm.selectBlaster("kestrel")
            vm.onMatchStartedFromHost(0)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.setBattleAds(true)
            vm.fireLanWeapon()

            val bullets = vm.uiState.value.activeBullets
            assertTrue("يجب توليد مقذوف شعاعي عند إطلاق سلاح كيستريل", bullets.isNotEmpty())
            val firstBullet = bullets.first()
            assertTrue("سلاح كيستريل يجب أن يطلق شعاع قنص متوهج", firstBullet.isSniperBeam)
            assertEquals("مصدر الطلقة في وضع التصويب ADS يجب أن ينطلق من محور المنظار", 0.50f, firstBullet.startXNorm, 0.01f)
            assertEquals(0.55f, firstBullet.startYNorm, 0.01f)
        } finally {
            vm.closeIdentityScanner()
            vm.navigateHome()
        }
    }

    @Test
    fun v4_1_1_compose_host_lobby_player_badges() {
        composeTestRule.mainClock.autoAdvance = false
        val capturedSig = com.example.tracking.OutfitSignature(
            hueBins = listOf(0.8f, 0.1f, 0.1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            avgSat = 0.7f,
            avgVal = 0.65f,
            faceHue = 22f,
            faceSat = 0.35f,
            faceVal = 0.75f
        ).toCompactString()

        composeTestRule.setContent {
            LightWarsTheme {
                HostLobbyScreen(
                    state = GameUiState(
                        isHosting = true,
                        roomCode = "9120",
                        hostIp = "192.168.1.10",
                        outfitCaptured = true,
                        myOutfitSigCompact = capturedSig,
                        lanPlayers = listOf(
                            PlayerState(id = "p_ready", name = "مضيف", slotNumber = 1, isHost = true, outfitSigCompact = capturedSig),
                            PlayerState(id = "p_wait", name = "ضيف", slotNumber = 2, outfitSigCompact = "")
                        )
                    ),
                    onUpdateConfig = {},
                    onToggleTeam = {},
                    onCopy = { _, _ -> },
                    onCaptureOutfit = {},
                    onStartMatch = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("player_identity_badge_p_ready").assertIsDisplayed()
        composeTestRule.onNodeWithTag("player_identity_badge_p_wait").assertIsDisplayed()
        composeTestRule.onNodeWithText("بصمة ✓").assertIsDisplayed()
        composeTestRule.onNodeWithText("بانتظار التصوير").assertIsDisplayed()
    }

    @Test
    fun v4_1_1_compose_identity_capture_modal() {
        composeTestRule.mainClock.autoAdvance = false
        var modalCapturedValue: String? = null
        composeTestRule.setContent {
            LightWarsTheme {
                com.example.camera.PlayerIdentityCaptureModal(
                    initialSignatureCompact = "",
                    onCaptured = { modalCapturedValue = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("identity_scanner_modal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("capture_identity_confirm_button").assertIsDisplayed().performClick()
        assertNotNull("الضغط على التقاط وحفظ البصمة يجب أن يرجع بصمة صالحة", modalCapturedValue)
        assertTrue(com.example.tracking.OutfitSignature.fromCompactString(modalCapturedValue!!) != null)
    }

    @Test
    fun v4_1_2_outfit_only_mode_omits_face_data_and_matches_accurately() {
        val engine = com.example.tracking.HybridTrackingEngine
        val outfitOnlyRed = com.example.tracking.OutfitSignature(
            hueBins = listOf(0.55f, 0.35f, 0.10f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            avgSat = 0.72f,
            avgVal = 0.65f
        )
        val compact = outfitOnlyRed.toCompactString()
        val parsed = com.example.tracking.OutfitSignature.fromCompactString(compact)
        assertNotNull(parsed)
        assertFalse("وضع الملابس فقط يجب ألا يحتوي على أي بيانات للوجه", parsed!!.hasFaceZone)
        assertEquals(3, compact.split("|").size)

        // محاكاة انزياح خفيف في توازن البياض بين الكاميرا الأمامية والخلفية
        val slightlyShiftedLiveRed = com.example.tracking.OutfitSignature(
            hueBins = listOf(0.42f, 0.48f, 0.10f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            avgSat = 0.66f,
            avgVal = 0.59f,
            faceHue = 22f,
            faceSat = 0.34f,
            faceVal = 0.75f
        )
        val blueEnemy = com.example.tracking.OutfitSignature(
            hueBins = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0.15f, 0.75f, 0.10f, 0f, 0f, 0f),
            avgSat = 0.70f,
            avgVal = 0.60f,
            faceHue = 22f,
            faceSat = 0.34f,
            faceVal = 0.75f
        ).toCompactString()
        val whiteEnemy = com.example.tracking.OutfitSignature(
            hueBins = List(12) { 1f / 12f },
            avgSat = 0.07f,
            avgVal = 0.90f
        ).toCompactString()

        // حتى مع تطابق البوصلة المعاكس للخصم الأزرق، يجب أن تتفوق بصمة الملابس بنسبة 90% وتختار اللاعب 1 (الملابس فقط)
        val candidates = listOf(
            PlayerState(id = "p_red_outfit_only", name = "أحمد", slotNumber = 1, outfitSigCompact = compact, headingDeg = 0f),
            PlayerState(id = "p_blue", name = "سالم", slotNumber = 2, outfitSigCompact = blueEnemy, headingDeg = 180f),
            PlayerState(id = "p_white", name = "فهد", slotNumber = 3, outfitSigCompact = whiteEnemy, headingDeg = 180f)
        )
        val result = engine.matchSpectrumAndBearing(
            liveTorsoSignature = slightlyShiftedLiveRed,
            myHeadingDeg = 0f,
            candidates = candidates
        )
        assertNotNull(result)
        assertEquals("p_red_outfit_only", result!!.targetPlayerId)
        assertEquals(1, result.slotNumber)
    }

    @Test
    fun v4_1_2_compose_identity_capture_modal_supports_outfit_only_privacy_mode() {
        composeTestRule.mainClock.autoAdvance = false
        var selectedMode: com.example.tracking.IdentityCaptureMode? = null
        var capturedCompact: String? = null
        composeTestRule.setContent {
            LightWarsTheme {
                com.example.camera.PlayerIdentityCaptureModal(
                    initialSignatureCompact = "",
                    initialMode = com.example.tracking.IdentityCaptureMode.FACE_AND_OUTFIT,
                    onModeChanged = { selectedMode = it },
                    onCaptured = { capturedCompact = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag("capture_mode_face_and_outfit").assertIsDisplayed()
        composeTestRule.onNodeWithTag("capture_mode_outfit_only").assertIsDisplayed().performClick()
        composeTestRule.mainClock.advanceTimeByFrame()
        assertEquals(com.example.tracking.IdentityCaptureMode.OUTFIT_ONLY, selectedMode)

        composeTestRule.onNodeWithTag("capture_identity_confirm_button").assertIsDisplayed().performClick()
        assertNotNull(capturedCompact)
        val parsed = com.example.tracking.OutfitSignature.fromCompactString(capturedCompact!!)
        assertNotNull(parsed)
        assertFalse("الالتقاط بعد اختيار الملابس فقط يجب أن يزيل بيانات الوجه نهائياً", parsed!!.hasFaceZone)
    }

    @Test
    fun v4_1_2_viewmodel_does_not_discard_enemy_by_noisy_center_color() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = GamePreferences(app)
        prefs.hasCompletedAuthChoice = true
        val vm = GameViewModel(app)
        try {
            vm.hostLocalRoom()
            vm.updateMatchConfig { it.copy(mode = GameMode.TEAMS_2V2, maxHp = 500) }
            val mySig = com.example.tracking.OutfitSignature(
                hueBins = listOf(0.8f, 0.2f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
                avgSat = 0.75f,
                avgVal = 0.65f
            ).toCompactString()
            val enemyGreenSig = com.example.tracking.OutfitSignature(
                hueBins = listOf(0f, 0f, 0f, 0.1f, 0.8f, 0.1f, 0f, 0f, 0f, 0f, 0f, 0f),
                avgSat = 0.75f,
                avgVal = 0.60f
            ).toCompactString()

            val localId = vm.uiState.value.playerId
            vm.onServerStateReceived(
                players = listOf(
                    PlayerState(id = localId, name = "أنا", slotNumber = 1, team = Team.ALPHA, outfitSigCompact = mySig),
                    PlayerState(id = "enemy_green", name = "عمر", slotNumber = 2, team = Team.BRAVO, outfitSigCompact = enemyGreenSig)
                ),
                config = MatchConfig(mode = GameMode.TEAMS_2V2, maxHp = 500),
                timeRemainingSec = 180,
                matchActive = true,
                roomCode = "5521",
                hostName = "أنا"
            )
            vm.onMatchStartedFromHost(0)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()

            // محاكاة ضجيج لوني خاطئ يعيد detectedTeamColor = Team.ALPHA رغم أن الخصم حقيقي في فريق BRAVO
            vm.updatePersonSight(
                PersonSightResult(
                    status = ReticleTargetStatus.BODY_LOCKED,
                    boxLeftNorm = 0.35f,
                    boxTopNorm = 0.20f,
                    boxRightNorm = 0.65f,
                    boxBottomNorm = 0.85f,
                    hasBox = true,
                    visibilityScore = 0.88f,
                    detectedTeamColor = Team.ALPHA,
                    liveOutfitSigCompact = enemyGreenSig
                )
            )
            assertEquals("enemy_green", vm.uiState.value.aimedLanEnemyId)
            assertEquals(2, vm.uiState.value.aimedLanSlotNumber)
        } finally {
            vm.navigateHome()
        }
    }

    // =========================================================================
    // 17) الإصدار v4.1.3 — بصمة v2 ثنائية النطاق ورفض الأشخاص غير المسجّلين
    // =========================================================================

    @Test
    fun v4_1_3_two_player_match_rejects_unrelated_bystander_completely() {
        val engine = com.example.tracking.HybridTrackingEngine
        val friendBlue = com.example.tracking.OutfitSignature(
            hueBins = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0.10f, 0.80f, 0.10f, 0f, 0f, 0f),
            avgSat = 0.72f,
            avgVal = 0.58f
        ).toCompactString()
        val onlyEnemy = listOf(
            PlayerState(id = "friend_1", name = "صاحبي", slotNumber = 2, outfitSigCompact = friendBlue, headingDeg = 180f)
        )

        val bystanderRed = com.example.tracking.OutfitSignature(
            hueBins = listOf(0.85f, 0.10f, 0.05f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            avgSat = 0.75f,
            avgVal = 0.62f
        )
        val bystanderBlack = com.example.tracking.OutfitSignature(
            hueBins = List(12) { 1f / 12f },
            avgSat = 0.08f,
            avgVal = 0.12f
        )
        val bystanderWhite = com.example.tracking.OutfitSignature(
            hueBins = List(12) { 1f / 12f },
            avgSat = 0.06f,
            avgVal = 0.90f
        )

        assertNull("لا يجب قفل عابر سبيل أحمر على الصديق الأزرق", engine.matchSpectrumAndBearing(bystanderRed, 0f, onlyEnemy))
        assertNull("لا يجب قفل عابر سبيل أسود على الصديق الأزرق", engine.matchSpectrumAndBearing(bystanderBlack, 0f, onlyEnemy))
        assertNull("لا يجب قفل عابر سبيل أبيض على الصديق الأزرق", engine.matchSpectrumAndBearing(bystanderWhite, 0f, onlyEnemy))
        assertNull("لا يجب قفل أي شخص بدون بصمة حية", engine.matchSpectrumAndBearing(null, 0f, onlyEnemy))

        // لكن عندما يظهر الصديق الحقيقي الأزرق يتم قفله فوراً
        val matchFriend = engine.matchSpectrumAndBearing(
            com.example.tracking.OutfitSignature.fromCompactString(friendBlue),
            0f,
            onlyEnemy
        )
        assertNotNull(matchFriend)
        assertEquals("friend_1", matchFriend!!.targetPlayerId)
        assertEquals(2, matchFriend.slotNumber)
    }

    @Test
    fun v4_1_3_v2_multiband_signature_roundtrip_and_4_player_room_rejects_bystander() {
        val engine = com.example.tracking.HybridTrackingEngine
        val redBins = listOf(0.85f, 0.10f, 0.05f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        val blueBins = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0.10f, 0.80f, 0.10f, 0f, 0f, 0f)
        val greenBins = listOf(0f, 0f, 0f, 0.10f, 0.80f, 0.10f, 0f, 0f, 0f, 0f, 0f, 0f)
        val yellowBins = listOf(0f, 0.10f, 0.80f, 0.10f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        val neutralBins = List(12) { 1f / 12f }

        // لاعب 1: قميص أحمر + أسفل أسود (بدون وجه)
        val p1 = com.example.tracking.OutfitSignature(
            hueBins = List(12) { (redBins[it] + neutralBins[it]) * 0.5f },
            avgSat = 0.42f, avgVal = 0.36f,
            upperHueBins = redBins, upperSat = 0.76f, upperVal = 0.60f,
            lowerHueBins = neutralBins, lowerSat = 0.08f, lowerVal = 0.12f,
            neutralRatio = 0.50f, valContrast = 0.24f
        )
        // لاعب 2: قميص أحمر + أسفل أبيض (مع وجه)
        val p2 = com.example.tracking.OutfitSignature(
            hueBins = List(12) { (redBins[it] + neutralBins[it]) * 0.5f },
            avgSat = 0.41f, avgVal = 0.75f,
            faceHue = 22f, faceSat = 0.34f, faceVal = 0.76f,
            upperHueBins = redBins, upperSat = 0.76f, upperVal = 0.60f,
            lowerHueBins = neutralBins, lowerSat = 0.06f, lowerVal = 0.90f,
            neutralRatio = 0.50f, valContrast = 0.15f
        )
        val p3 = com.example.tracking.OutfitSignature(
            hueBins = blueBins, avgSat = 0.74f, avgVal = 0.56f,
            upperHueBins = blueBins, upperSat = 0.74f, upperVal = 0.56f,
            lowerHueBins = blueBins, lowerSat = 0.74f, lowerVal = 0.56f,
            neutralRatio = 0.0f, valContrast = 0.04f
        )
        val p4 = com.example.tracking.OutfitSignature(
            hueBins = greenBins, avgSat = 0.72f, avgVal = 0.58f,
            upperHueBins = greenBins, upperSat = 0.72f, upperVal = 0.58f,
            lowerHueBins = greenBins, lowerSat = 0.72f, lowerVal = 0.58f,
            neutralRatio = 0.0f, valContrast = 0.05f
        )

        val p1Str = p1.toCompactString()
        val p2Str = p2.toCompactString()
        assertTrue("صيغة v2 يجب أن تبدأ بـ v2|", p1Str.startsWith("v2|"))
        assertEquals("وضع الملابس فقط v2 يجب أن يكون 9 أجزاء بدون أي بيانات وجه", 9, p1Str.split("|").size)
        assertEquals("وضع الوجه+الملابس v2 يجب أن يكون 12 جزءاً", 12, p2Str.split("|").size)
        assertTrue("طول بصمة v2 يجب أن يكون أقل من حد الشبكة 512", p2Str.length < 512)
        assertFalse(com.example.tracking.OutfitSignature.fromCompactString(p1Str)!!.hasFaceZone)
        assertTrue(com.example.tracking.OutfitSignature.fromCompactString(p2Str)!!.hasFaceZone)

        val room = listOf(
            PlayerState(id = "p1", name = "1", slotNumber = 1, outfitSigCompact = p1Str, headingDeg = 180f),
            PlayerState(id = "p2", name = "2", slotNumber = 2, outfitSigCompact = p2Str, headingDeg = 180f),
            PlayerState(id = "p3", name = "3", slotNumber = 3, outfitSigCompact = p3.toCompactString(), headingDeg = 180f),
            PlayerState(id = "p4", name = "4", slotNumber = 4, outfitSigCompact = p4.toCompactString(), headingDeg = 180f)
        )

        // تمييز لاعب 1 (أحمر+أسود) عن لاعب 2 (أحمر+أبيض) بدقة رغم تطابق لون الصدر!
        val hit1 = engine.matchSpectrumAndBearing(p1, 0f, room)
        val hit2 = engine.matchSpectrumAndBearing(p2, 0f, room)
        assertEquals("p1", hit1?.targetPlayerId)
        assertEquals("p2", hit2?.targetPlayerId)

        // عابر سبيل يرتدي أحمر+أصفر أو أصفر كامل -> مرفوض تماماً!
        val bystanderRedYellow = com.example.tracking.OutfitSignature(
            hueBins = List(12) { (redBins[it] + yellowBins[it]) * 0.5f },
            avgSat = 0.76f, avgVal = 0.68f,
            upperHueBins = redBins, upperSat = 0.76f, upperVal = 0.60f,
            lowerHueBins = yellowBins, lowerSat = 0.76f, lowerVal = 0.76f,
            neutralRatio = 0.0f, valContrast = 0.08f
        )
        assertNull("عابر سبيل أحمر+أصفر لا يجب أن يطابق أحمر+أسود أو أحمر+أبيض", engine.matchSpectrumAndBearing(bystanderRedYellow, 0f, room))
    }

    @Test
    fun v4_1_3_ambiguous_identical_outfits_same_heading_rejected() {
        val engine = com.example.tracking.HybridTrackingEngine
        val gray = com.example.tracking.OutfitSignature(
            hueBins = List(12) { 1f / 12f },
            avgSat = 0.09f,
            avgVal = 0.50f
        )
        val grayStr = gray.toCompactString()
        val room = listOf(
            PlayerState(id = "g1", name = "1", slotNumber = 1, outfitSigCompact = grayStr, headingDeg = 90f),
            PlayerState(id = "g2", name = "2", slotNumber = 2, outfitSigCompact = grayStr, headingDeg = 95f)
        )
        assertNull(
            "عندما يتطابق لاعبان في الملابس والاتجاه معاً يجب رفض التخمين العشوائي",
            engine.matchSpectrumAndBearing(gray, 0f, room)
        )
    }

    @Test
    fun v4_1_3_viewmodel_unregistered_bystander_drops_lock_and_shows_banner() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = GamePreferences(app)
        prefs.hasCompletedAuthChoice = true
        val vm = GameViewModel(app)
        val enemyGreenSig = com.example.tracking.OutfitSignature(
            hueBins = listOf(0f, 0f, 0f, 0.1f, 0.8f, 0.1f, 0f, 0f, 0f, 0f, 0f, 0f),
            avgSat = 0.75f,
            avgVal = 0.60f
        ).toCompactString()
        val bystanderRedSig = com.example.tracking.OutfitSignature(
            hueBins = listOf(0.85f, 0.10f, 0.05f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            avgSat = 0.78f,
            avgVal = 0.62f
        ).toCompactString()

        try {
            vm.hostLocalRoom()
            val localId = vm.uiState.value.playerId
            vm.onServerStateReceived(
                players = listOf(
                    PlayerState(id = localId, name = "أنا", slotNumber = 1, team = Team.ALPHA, outfitSigCompact = bystanderRedSig.replace("0.850", "0.000")),
                    PlayerState(id = "enemy_green", name = "صاحبي", slotNumber = 2, team = Team.BRAVO, outfitSigCompact = enemyGreenSig)
                ),
                config = MatchConfig(mode = GameMode.TEAMS_2V2, maxHp = 500),
                timeRemainingSec = 180,
                matchActive = true,
                roomCode = "8831",
                hostName = "أنا"
            )
            vm.onMatchStartedFromHost(0)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()

            // 1) التصويب على الخصم الحقيقي -> قفل #2
            vm.updatePersonSight(
                PersonSightResult(
                    status = ReticleTargetStatus.BODY_LOCKED,
                    hasBox = true,
                    visibilityScore = 0.90f,
                    liveOutfitSigCompact = enemyGreenSig
                )
            )
            assertEquals("enemy_green", vm.uiState.value.aimedLanEnemyId)
            assertEquals(2, vm.uiState.value.aimedLanSlotNumber)

            // 2) الانتقال إلى شخص غير مسجّل (أحمر) -> يجب فك القفل فوراً حتى مع وجود تثبيت ناعم سابق
            vm.updatePersonSight(
                PersonSightResult(
                    status = ReticleTargetStatus.BODY_LOCKED,
                    boxLeftNorm = 0.35f,
                    boxTopNorm = 0.20f,
                    boxRightNorm = 0.65f,
                    boxBottomNorm = 0.85f,
                    hasBox = true,
                    visibilityScore = 0.92f,
                    liveOutfitSigCompact = bystanderRedSig
                )
            )
            assertNull("لا يجب الإبقاء على القفل السابق عند التصويب على شخص غير مسجّل", vm.uiState.value.aimedLanEnemyId)
            assertEquals(0, vm.uiState.value.aimedLanSlotNumber)
            val hpBefore = vm.uiState.value.lanPlayers.find { it.id == "enemy_green" }!!.hp
            vm.fireLanWeapon()
            val hpAfter = vm.uiState.value.lanPlayers.find { it.id == "enemy_green" }!!.hp
            assertEquals("إطلاق النار على شخص غير مسجّل يجب ألا يُنقص صحة الخصم", hpBefore, hpAfter)
        } finally {
            vm.navigateHome()
        }

        // 3) التحقق من عرض شريط "شخص غير مسجّل — لن تُحسب إصابة" بدون أي شارة #2
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LightWarsTheme {
                LanBattleScreen(
                    state = GameUiState(
                        screen = GameScreen.LAN_BATTLE,
                        cameraEnabled = true,
                        aimedLanSlotNumber = 0,
                        personSight = PersonSightResult(
                            status = ReticleTargetStatus.BODY_LOCKED,
                            boxLeftNorm = 0.35f,
                            boxTopNorm = 0.20f,
                            boxRightNorm = 0.65f,
                            boxBottomNorm = 0.85f,
                            hasBox = true,
                            matchedSlotNumber = 0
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
        composeTestRule.onNodeWithTag("unregistered_person_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lock_slot_badge").assertDoesNotExist()
    }
}





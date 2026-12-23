package com.example.ui.screens

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.WorkspacePremium
import com.example.BuildConfig
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameScreen
import com.example.data.GameUiState
import com.example.ui.components.APP_BRAND_NAME_AR
import com.example.ui.components.BlasterStudioImage
import com.example.ui.components.BroadcastTagPill
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.DeveloperCreditBadge
import com.example.ui.components.GoogleLogoIcon
import com.example.ui.components.LaserPulseLogo
import com.example.ui.components.SlantedPlateShape
import com.example.ui.components.hardBroadcastShadow
import com.example.ui.components.isTabletLayout
import com.example.ui.components.tacticalCornerTicks
import com.example.ui.components.tacticalDiagonalHatch
import com.example.ui.theme.AlphaBlue
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioWeaponPad
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright
import com.example.ui.theme.isLightWarsDarkTheme

/**
 * الشاشة الرئيسية بتخطيط Valorant معكوس للعربية (RTL) وهوية The Finals × Light Wars AR الصناعية المشرقة:
 * - عمود قيادة عمودي أنيق على اليمين (شعار + لعب فردي + إنشاء/انضمام + روابط الترسانة والصناديق والمتصدرين).
 * - مسرح عرض ضخم على اليسار يعرض السلاح المجهز بصورته ثلاثية الأبعاد عالية الدقة مع خلفية استوديو مضيئة.
 */
@Composable
fun HomeScreen(
    state: GameUiState,
    onPlaySolo: () -> Unit,
    onHostRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit = {},
    onGoogleSignIn: () -> Unit = {},
    onNavigate: (GameScreen) -> Unit
) {
    val isDark = isLightWarsDarkTheme
    val equipped = state.selectedBlaster
    val inf = rememberInfiniteTransition(label = "hero_stage")
    val weaponFloatY by inf.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(2900, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "floatY"
    )
    val totalBoxes = state.pendingLootBoxes.size + if (state.dailyLoginAvailable) 1 else 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(StudioBg)) {
        val isTablet = isTabletLayout(maxWidth, maxHeight)

        // 1) خلفية الاستوديو (تتحول تلقائياً إلى الساحة الخرسانية الداكنة في الوضع الداكن)
        Image(
            painter = painterResource(id = if (isDark) R.drawable.img_arena_bg else R.drawable.img_studio_lobby_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(if (isDark) 0.56f else 1f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to StudioSurface.copy(alpha = if (isDark) 0.96f else 0.94f),
                        0.33f to StudioSurface.copy(alpha = if (isDark) 0.90f else 0.86f),
                        0.56f to StudioBg.copy(alpha = if (isDark) 0.54f else 0.30f),
                        1.0f to StudioBg.copy(alpha = if (isDark) 0.36f else 0.14f)
                    )
                )
        )
        // شريط بث أحمر علوي حاد
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.36f)
                .height(4.dp)
                .background(BroadcastRed)
        )

        // 2) الهيكل الرئيسي RTL: يمين = قائمة Valorant | يسار = مسرح السلاح الكامل
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // === العمود الأيمن: قائمة الأوامر العمودية ===
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (isTablet) 360.dp else 258.dp)
                    .background(StudioSurface.copy(alpha = 0.95f))
                    .tacticalDiagonalHatch(color = StudioInk, alpha = 0.022f, stepDp = 18.dp)
                    .border(
                        width = 0.dp,
                        color = Color.Transparent
                    )
                    .padding(horizontal = if (isTablet) 26.dp else 16.dp, vertical = if (isTablet) 22.dp else 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // الشعار + شارة الموسم والإصدار
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LaserPulseLogo(size = if (isTablet) 48.dp else 36.dp, borderColor = BroadcastRed)
                        Column {
                            Text(
                                text = APP_BRAND_NAME_AR,
                                fontSize = if (isTablet) 30.sp else 22.sp,
                                fontWeight = FontWeight.Black,
                                color = StudioInk,
                                letterSpacing = (-0.5).sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BroadcastTagPill(
                                    text = "الموسم 1",
                                    backgroundColor = BroadcastRed,
                                    contentColor = BroadcastWhite
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    fontFamily = BarlowCondensedFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = StudioMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isTablet) 20.dp else 10.dp))

                    // أزرار اللعب الأساسية بأسلوب Valorant × The Finals
                    ValorantPrimaryPlayPlate(
                        title = "لعب فردي",
                        subtitle = "درونات ثلاثية الأبعاد",
                        accent = BroadcastRed,
                        icon = Icons.Default.GpsFixed,
                        isTablet = isTablet,
                        testTag = "play_solo_button",
                        onClick = onPlaySolo
                    )
                    Spacer(modifier = Modifier.height(if (isTablet) 10.dp else 7.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ValorantSecondaryPlayPlate(
                            title = "إنشاء غرفة",
                            accent = HudInk,
                            icon = Icons.Default.WifiTethering,
                            isTablet = isTablet,
                            testTag = "host_lan_button",
                            modifier = Modifier.weight(1f),
                            onClick = onHostRoom
                        )
                        ValorantSecondaryPlayPlate(
                            title = "انضمام",
                            accent = AlphaBlue,
                            icon = Icons.Default.GroupAdd,
                            isTablet = isTablet,
                            testTag = "join_lan_button",
                            modifier = Modifier.weight(1f),
                            onClick = onJoinRoom
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isTablet) 20.dp else 8.dp))
                    HorizontalDivider(color = StudioBorder, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(if (isTablet) 8.dp else 4.dp))

                    // روابط القائمة العمودية النظيفة (Valorant Menu List)
                    ValorantMenuRow(
                        title = "الترسانة",
                        meta = "${state.unlockedBlasterIds.size}/23",
                        icon = Icons.Default.Inventory2,
                        accent = AlphaBlue,
                        isTablet = isTablet,
                        testTag = "nav_loadout",
                        onClick = { onNavigate(GameScreen.LOADOUT) }
                    )
                    ValorantMenuRow(
                        title = "ورشة التعديل",
                        meta = state.activeBeam?.nameAr ?: "قطع",
                        icon = Icons.Default.Build,
                        accent = TungstenGold,
                        isTablet = isTablet,
                        testTag = "nav_gunsmith",
                        onClick = { onNavigate(GameScreen.GUNSMITH) }
                    )
                    ValorantMenuRow(
                        title = "تذكرة الموسم 1",
                        meta = if (state.claimableSeasonRewards > 0) "${state.claimableSeasonRewards} جاهز" else "${state.claimedSeasonTiers.size}/12",
                        icon = Icons.Default.WorkspacePremium,
                        accent = BroadcastRed,
                        highlightMeta = state.claimableSeasonRewards > 0,
                        isTablet = isTablet,
                        testTag = "nav_season_pass",
                        onClick = { onNavigate(GameScreen.SEASON_PASS) }
                    )
                    ValorantMenuRow(
                        title = "صناديق الغنائم",
                        meta = if (totalBoxes > 0) "$totalBoxes متاح" else "فتح",
                        icon = Icons.Default.CardGiftcard,
                        accent = TungstenGold,
                        highlightMeta = totalBoxes > 0,
                        isTablet = isTablet,
                        testTag = "nav_crates",
                        onClick = { onNavigate(GameScreen.LOOT_BOXES) }
                    )
                    ValorantMenuRow(
                        title = "الأصدقاء",
                        meta = if (state.isGoogleSignedIn) "${state.friends.size}" else "قوقل",
                        icon = Icons.Default.Group,
                        accent = AlphaBlue,
                        highlightMeta = !state.isGoogleSignedIn,
                        isTablet = isTablet,
                        testTag = "nav_friends",
                        onClick = { onNavigate(GameScreen.FRIENDS) }
                    )
                    ValorantMenuRow(
                        title = "المتصدرون",
                        meta = "#${state.rank}",
                        icon = Icons.Default.Leaderboard,
                        accent = BroadcastRed,
                        isTablet = isTablet,
                        testTag = "nav_leaderboard",
                        onClick = { onNavigate(GameScreen.LEADERBOARD) }
                    )
                    ValorantMenuRow(
                        title = "الإعدادات",
                        meta = "v${BuildConfig.VERSION_NAME}",
                        icon = Icons.Default.Settings,
                        accent = StudioInk,
                        isTablet = isTablet,
                        testTag = "nav_settings",
                        onClick = { onNavigate(GameScreen.SETTINGS) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // بطاقة اللاعب السفلية المدمجة
                val profileShape = ChamferedRectShape(topEndCut = 9.dp, bottomStartCut = 9.dp)
                val activeCard = state.activeTagCard
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(profileShape)
                        .background(activeCard?.color ?: StudioPanel)
                        .border(1.5.dp, activeCard?.accent ?: StudioInk, profileShape)
                        .clickable { onNavigate(GameScreen.SETTINGS) }
                        .padding(horizontal = 12.dp, vertical = if (isTablet) 10.dp else 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isTablet) 42.dp else 34.dp)
                            .background(HudInk, ChamferedRectShape(topEndCut = 7.dp, bottomStartCut = 7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${state.level}",
                            fontFamily = BarlowCondensedFontFamily,
                            fontSize = if (isTablet) 20.sp else 16.sp,
                            fontWeight = FontWeight.Black,
                            color = TungstenGoldBright
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.playerName,
                                fontSize = if (isTablet) 14.sp else 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (activeCard != null) BroadcastWhite else StudioInk,
                                maxLines = 1
                            )
                            Text(
                                text = "${state.totalWins} فوز",
                                fontFamily = BarlowCondensedFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = activeCard?.accent ?: BroadcastRed
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { state.xpProgress },
                            color = BroadcastRed,
                            trackColor = StudioSurface,
                            modifier = Modifier.fillMaxWidth().height(5.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DeveloperCreditBadge(compact = true)
                    if (!state.isGoogleSignedIn) {
                        Row(
                            modifier = Modifier
                                .clip(ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp))
                                .background(Color.White)
                                .border(1.dp, Color(0xFFDADCE0), ChamferedRectShape(topEndCut = 6.dp, bottomStartCut = 6.dp))
                                .clickable(onClick = onGoogleSignIn)
                                .testTag("home_link_google_button")
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GoogleLogoIcon(size = 14.dp)
                            Text("حفظ التقدم", fontSize = 9.sp, fontWeight = FontWeight.Black, color = Color(0xFF1F1F1F))
                        }
                    }
                }
            }

            // خط فاصل حبر حاد بين القائمة ومسرح السلاح
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(StudioInk)
            )

            // === المسرح الأيسر الكامل: عرض السلاح ثلاثي الأبعاد عالي الدقة ===
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable { onNavigate(GameScreen.LOADOUT) }
                    .testTag("hero_blaster_card")
                    .padding(horizontal = if (isTablet) 36.dp else 18.dp, vertical = if (isTablet) 24.dp else 12.dp)
            ) {
                // شارة علوية لوضع التتبع وقناة تأكيد الإصابة + زر تبديل الوضع الداكن الفوري
                @OptIn(ExperimentalLayoutApi::class)
                Row(
                    modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BroadcastTagPill(
                            text = state.trackingModeBadgeAr,
                            backgroundColor = HudInk,
                            contentColor = TungstenGoldBright
                        )
                        BroadcastTagPill(
                            text = if (state.hasRearFlash) "فلاش + شاشة + صوت" else "وميض بصري + صوت",
                            backgroundColor = if (state.hasRearFlash) TacticalGreen else StudioSurface,
                            contentColor = if (state.hasRearFlash) BroadcastWhite else StudioInk,
                            modifier = Modifier.border(1.dp, if (isDark) StudioBorder else StudioInk, SlantedPlateShape(6.dp))
                        )
                    }
                    // زر سريع لتبديل الوضع الداكن / المشرق
                    val toggleShape = ChamferedRectShape(topEndCut = 7.dp, bottomStartCut = 7.dp)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(toggleShape)
                            .background(if (isDark) StudioPanel else HudInk)
                            .border(1.2.dp, if (isDark) TungstenGoldBright else BroadcastWhite.copy(alpha = 0.2f), toggleShape)
                            .clickable { onToggleDarkMode(!state.darkModeEnabled) }
                            .testTag("home_dark_mode_toggle")
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (state.darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (state.darkModeEnabled) "تفعيل الوضع المشرق" else "تفعيل الوضع الداكن",
                                tint = TungstenGoldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (state.darkModeEnabled) "مشرق" else "داكن",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = BroadcastWhite,
                                maxLines = 1
                            )
                        }
                    }
                }

                // اسم السلاح العملاق كعلامة مائية في خلفية الاستوديو
                Text(
                    text = equipped.nameAr,
                    fontSize = if (isTablet) 140.sp else 86.sp,
                    fontWeight = FontWeight.Black,
                    color = StudioInk.copy(alpha = 0.06f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = (-24).dp)
                )

                // منصة السلاح عالية الدقة
                val stageShape = ChamferedRectShape(topEndCut = 24.dp, bottomStartCut = 24.dp)
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (isTablet) 0.90f else 0.96f)
                            .height(if (isTablet) 350.dp else 190.dp)
                            .offset(y = weaponFloatY.dp)
                            .hardBroadcastShadow(shape = stageShape, color = StudioInk, offsetX = 6.dp, offsetY = 6.dp, alpha = 0.20f)
                            .clip(stageShape)
                            .background(StudioWeaponPad)
                            .border(2.dp, StudioInk, stageShape)
                            .tacticalCornerTicks(equipped.rarity.color, tickLength = 16.dp, strokeWidth = 3.dp, alpha = 0.9f),
                        contentAlignment = Alignment.Center
                    ) {
                        BlasterStudioImage(
                            blaster = equipped,
                            fillBackground = false,
                            padding = if (isTablet) 24.dp else 12.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        // شارة الندرة والفئة أعلى المنصة (نص داكن ثابت فوق خلفية السلاح الفاتحة)
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(if (isTablet) 18.dp else 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BroadcastTagPill(
                                text = equipped.rarity.labelAr,
                                backgroundColor = equipped.rarity.color,
                                contentColor = BroadcastWhite
                            )
                            Text(
                                text = equipped.category.labelAr,
                                fontSize = if (isTablet) 13.sp else 11.sp,
                                fontWeight = FontWeight.Black,
                                color = HudInk
                            )
                        }
                        // زر تبديل السلاح أسفل المنصة
                        BroadcastTagPill(
                            text = "اضغط لتغيير السلاح • ${state.unlockedBlasterIds.size}/23",
                            backgroundColor = HudInk,
                            contentColor = BroadcastWhite,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(if (isTablet) 16.dp else 10.dp)
                        )
                    }
                }

                // شريط بيانات السلاح السفلي بأسلوب البث الرياضي
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(if (isTablet) 0.90f else 0.96f)
                        .background(HudInk, ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp))
                        .border(1.dp, if (isDark) StudioBorder else Color.Transparent, ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp))
                        .padding(horizontal = if (isTablet) 22.dp else 14.dp, vertical = if (isTablet) 14.dp else 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = equipped.nameAr,
                            fontSize = if (isTablet) 24.sp else 17.sp,
                            fontWeight = FontWeight.Black,
                            color = BroadcastWhite
                        )
                        Text(
                            text = "${equipped.fireMode.labelAr} • ${equipped.featureAr}",
                            fontSize = if (isTablet) 12.sp else 10.sp,
                            color = BroadcastWhite.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(if (isTablet) 22.dp else 12.dp)) {
                        HeroTelemetryStat("الضرر", "${equipped.damage}", BroadcastRed, isTablet)
                        HeroTelemetryStat("المعدل", "${equipped.rpm}", AlphaBlue, isTablet)
                        HeroTelemetryStat("المخزن", "${equipped.magazineSize}", TungstenGoldBright, isTablet)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTelemetryStat(label: String, value: String, accent: Color, isTablet: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = BroadcastWhite.copy(alpha = 0.65f))
        Text(
            text = value,
            fontFamily = BarlowCondensedFontFamily,
            fontSize = if (isTablet) 26.sp else 18.sp,
            fontWeight = FontWeight.Black,
            color = accent
        )
    }
}

@Composable
private fun ValorantPrimaryPlayPlate(
    title: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    isTablet: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 14.dp, bottomStartCut = 14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "play")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .hardBroadcastShadow(shape = shape, color = StudioInk, offsetX = 4.dp, offsetY = 4.dp, alpha = 0.28f)
            .clip(shape)
            .background(accent)
            .border(1.8.dp, StudioInk, shape)
            .tacticalDiagonalHatch(color = Color.White, alpha = 0.08f, stepDp = 14.dp)
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(color = BroadcastWhite), onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = if (isTablet) 18.dp else 12.dp, vertical = if (isTablet) 15.dp else 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    fontSize = if (isTablet) 22.sp else 17.sp,
                    fontWeight = FontWeight.Black,
                    color = BroadcastWhite
                )
                Text(
                    text = subtitle,
                    fontSize = if (isTablet) 11.sp else 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BroadcastWhite.copy(alpha = 0.86f)
                )
            }
            Box(
                modifier = Modifier
                    .size(if (isTablet) 44.dp else 34.dp)
                    .background(HudInk, ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = BroadcastWhite, modifier = Modifier.size(if (isTablet) 24.dp else 18.dp))
            }
        }
    }
}

@Composable
private fun ValorantSecondaryPlayPlate(
    title: String,
    accent: Color,
    icon: ImageVector,
    isTablet: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 9.dp, bottomStartCut = 9.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "sec")

    Row(
        modifier = modifier
            .scale(scale)
            .height(if (isTablet) 50.dp else 44.dp)
            .hardBroadcastShadow(shape = shape, color = StudioInk, offsetX = 3.dp, offsetY = 3.dp, alpha = 0.18f)
            .clip(shape)
            .background(accent)
            .border(1.5.dp, StudioInk, shape)
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(color = BroadcastWhite), onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = title, tint = BroadcastWhite, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = if (isTablet) 13.sp else 11.sp,
            fontWeight = FontWeight.Black,
            color = BroadcastWhite,
            maxLines = 1
        )
    }
}

@Composable
private fun ValorantMenuRow(
    title: String,
    meta: String,
    icon: ImageVector,
    accent: Color,
    highlightMeta: Boolean = false,
    isTablet: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTablet) 48.dp else 40.dp)
                .clickable(onClick = onClick)
                .testTag(testTag)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(18.dp)
                        .background(accent)
                )
                Icon(icon, contentDescription = title, tint = StudioInk, modifier = Modifier.size(if (isTablet) 20.dp else 17.dp))
                Text(
                    text = title,
                    fontSize = if (isTablet) 16.sp else 13.sp,
                    fontWeight = FontWeight.Black,
                    color = StudioInk
                )
            }
            Box(
                modifier = Modifier
                    .background(if (highlightMeta) TungstenGold else StudioPanel, SlantedPlateShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = meta,
                    fontFamily = BarlowCondensedFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    color = StudioInk
                )
            }
        }
        HorizontalDivider(color = StudioBorder.copy(alpha = 0.72f), thickness = 1.dp)
    }
}

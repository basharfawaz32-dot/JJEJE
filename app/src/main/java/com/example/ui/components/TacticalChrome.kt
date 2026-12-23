package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameScreen
import com.example.data.GameUiState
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
import com.example.ui.theme.TacticalMonoFontFamily
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright
import com.example.ui.theme.isLightWarsDarkTheme

/**
 * عتبة التجاوب: تفصل التابلت الكبير (مثل Honor MagicPad 2) عن الهواتف الأفقية العريضة.
 */
fun isTabletLayout(maxWidth: Dp, maxHeight: Dp): Boolean =
    maxWidth >= 900.dp && maxHeight >= 560.dp

/**
 * خلفية استوديو بث مشرقة على نمط The Finals — تدمج صورة عالية الدقة مع غسيل خرساني ناعم
 * لضمان وضوح مثالي للنصوص الداكنة والأزرار الحمراء.
 */
@Composable
fun StudioBroadcastBackdrop(
    @DrawableRes imageRes: Int = R.drawable.img_armory_studio_bg,
    scrimAlpha: Float = 0.72f,
    modifier: Modifier = Modifier
) {
    val isDark = isLightWarsDarkTheme
    val resolvedRes = if (isDark && (
            imageRes == R.drawable.img_armory_studio_bg ||
            imageRes == R.drawable.img_studio_lobby_bg ||
            imageRes == R.drawable.img_gunsmith_bg ||
            imageRes == R.drawable.img_season_pass_bg
        )
    ) {
        R.drawable.img_arena_bg
    } else imageRes
    val bg = StudioBg
    val lineColor = if (isDark) BroadcastWhite.copy(alpha = 0.04f) else StudioInk.copy(alpha = 0.032f)
    val accentRed = BroadcastRed
    val topBarColor = if (isDark) StudioBorder else StudioInk
    Box(modifier = modifier.fillMaxSize().background(bg)) {
        Image(
            painter = painterResource(id = resolvedRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(if (isDark) 0.34f else (1f - scrimAlpha * 0.45f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            bg.copy(alpha = if (isDark) 0.86f else scrimAlpha * 0.78f),
                            bg.copy(alpha = if (isDark) 0.72f else scrimAlpha * 0.58f),
                            bg.copy(alpha = if (isDark) 0.92f else scrimAlpha * 0.88f)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 52.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            // شريط علوي رفيع بألوان البث (The Finals accent line)
            drawRect(accentRed, topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(size.width * 0.28f, 3.dp.toPx()))
            drawRect(topBarColor, topLeft = Offset(size.width * 0.28f, 0f), size = androidx.compose.ui.geometry.Size(size.width * 0.72f, 2.dp.toPx()))
        }
    }
}

/**
 * إطار القوائم الموحّد: يضيف شريط تنقل جانبي صناعي حاد على التابلت مع خلفية استوديو مشرقة.
 */
@Composable
fun TacticalMenuFrame(
    currentScreen: GameScreen,
    state: GameUiState,
    onNavigate: (GameScreen) -> Unit,
    @DrawableRes backdropRes: Int = R.drawable.img_armory_studio_bg,
    content: @Composable (isTablet: Boolean) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = isTabletLayout(maxWidth, maxHeight)
        StudioBroadcastBackdrop(imageRes = backdropRes)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            if (isTablet) {
                TabletNavigationRail(
                    currentScreen = currentScreen,
                    level = state.level,
                    pendingBoxes = state.pendingLootBoxes.size,
                    dailyReady = state.dailyLoginAvailable,
                    seasonClaimable = state.claimableSeasonRewards,
                    onNavigate = onNavigate
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                content(isTablet)
            }
        }
    }
}

@Composable
private fun TabletNavigationRail(
    currentScreen: GameScreen,
    level: Int,
    pendingBoxes: Int,
    dailyReady: Boolean,
    seasonClaimable: Int,
    onNavigate: (GameScreen) -> Unit
) {
    Surface(
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight(),
        color = HudInk,
        border = BorderStroke(1.dp, if (isLightWarsDarkTheme) StudioBorder else HudInk)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // شارة المستوى الصناعية
            val badgeShape = ChamferedRectShape(topEndCut = 9.dp, bottomStartCut = 9.dp)
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(BroadcastRed, badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("مستوى", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = BroadcastWhite.copy(alpha = 0.85f))
                    Text(
                        "$level",
                        fontFamily = BarlowCondensedFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = BroadcastWhite
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RailNavItem(
                    icon = Icons.Default.Home,
                    label = "الرئيسية",
                    selected = currentScreen == GameScreen.HOME,
                    accent = BroadcastRed,
                    testTag = "rail_home",
                    onClick = { onNavigate(GameScreen.HOME) }
                )
                RailNavItem(
                    icon = Icons.Default.Inventory2,
                    label = "الترسانة",
                    selected = currentScreen == GameScreen.LOADOUT,
                    accent = AlphaBlue,
                    testTag = "rail_loadout",
                    onClick = { onNavigate(GameScreen.LOADOUT) }
                )
                RailNavItem(
                    icon = Icons.Default.Build,
                    label = "الورشة",
                    selected = currentScreen == GameScreen.GUNSMITH,
                    accent = TungstenGold,
                    testTag = "rail_gunsmith",
                    onClick = { onNavigate(GameScreen.GUNSMITH) }
                )
                RailNavItem(
                    icon = Icons.Default.WorkspacePremium,
                    label = "الموسم",
                    selected = currentScreen == GameScreen.SEASON_PASS,
                    accent = BroadcastRed,
                    badge = if (seasonClaimable > 0) "$seasonClaimable" else null,
                    testTag = "rail_season_pass",
                    onClick = { onNavigate(GameScreen.SEASON_PASS) }
                )
                RailNavItem(
                    icon = Icons.Default.CardGiftcard,
                    label = "الصناديق",
                    selected = currentScreen == GameScreen.LOOT_BOXES,
                    accent = TungstenGold,
                    badge = if (pendingBoxes > 0 || dailyReady) "${pendingBoxes + if (dailyReady) 1 else 0}" else null,
                    testTag = "rail_crates",
                    onClick = { onNavigate(GameScreen.LOOT_BOXES) }
                )
                RailNavItem(
                    icon = Icons.Default.Group,
                    label = "الأصدقاء",
                    selected = currentScreen == GameScreen.FRIENDS,
                    accent = AlphaBlue,
                    testTag = "rail_friends",
                    onClick = { onNavigate(GameScreen.FRIENDS) }
                )
                RailNavItem(
                    icon = Icons.Default.Leaderboard,
                    label = "الترتيب",
                    selected = currentScreen == GameScreen.LEADERBOARD,
                    accent = BroadcastRed,
                    testTag = "rail_leaderboard",
                    onClick = { onNavigate(GameScreen.LEADERBOARD) }
                )
            }

            RailNavItem(
                icon = Icons.Default.Settings,
                label = "إعدادات",
                selected = currentScreen == GameScreen.SETTINGS,
                accent = BroadcastWhite,
                testTag = "rail_settings",
                onClick = { onNavigate(GameScreen.SETTINGS) }
            )
        }
    }
}

@Composable
private fun RailNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    badge: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 7.dp, bottomStartCut = 7.dp)
    Box(
        modifier = Modifier
            .size(width = 68.dp, height = 50.dp)
            .clip(shape)
            .background(if (selected) accent else Color.Transparent)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) Color.Transparent else BroadcastWhite.copy(alpha = 0.14f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) BroadcastWhite else BroadcastWhite.copy(alpha = 0.68f),
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                label,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) BroadcastWhite else BroadcastWhite.copy(alpha = 0.68f),
                maxLines = 1
            )
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .background(TungstenGoldBright, SlantedPlateShape(3.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    badge,
                    fontFamily = BarlowCondensedFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    color = HudInk
                )
            }
        }
    }
}

/**
 * شارة إحصائية صناعية عالية التباين فوق الخلفيات الفاتحة.
 */
@Composable
fun TacticalStatBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = ChamferedRectShape(topEndCut = 7.dp, bottomStartCut = 7.dp)
    Row(
        modifier = modifier
            .background(StudioSurface, shape)
            .border(1.2.dp, StudioInk.copy(alpha = 0.85f), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(26.dp)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = StudioMuted,
                maxLines = 1
            )
            Text(
                value,
                fontFamily = if (value.any { it.isDigit() } && value.length <= 14) BarlowCondensedFontFamily else TacticalMonoFontFamily,
                fontSize = if (value.length > 14) 11.sp else 16.sp,
                fontWeight = FontWeight.Black,
                color = StudioInk,
                maxLines = 1
            )
        }
    }
}

/**
 * إضاءة استوديو ناعمة مع علامات تأطير صناعية (بدون توهج نيون!).
 */
@Composable
fun TacticalSpotlight(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val cross = StudioInk.copy(alpha = 0.14f)
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height * 0.48f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                center = center,
                radius = size.minDimension * 0.56f
            ),
            center = center,
            radius = size.minDimension * 0.56f
        )
        drawLine(cross, Offset(center.x - 36f, center.y), Offset(center.x - 12f, center.y), 1.5f)
        drawLine(cross, Offset(center.x + 12f, center.y), Offset(center.x + 36f, center.y), 1.5f)
        drawLine(cross, Offset(center.x, center.y - 36f), Offset(center.x, center.y - 12f), 1.5f)
        drawLine(cross, Offset(center.x, center.y + 12f), Offset(center.x, center.y + 36f), 1.5f)
    }
}

/**
 * رأس قسم بأسلوب البث الرياضي (شريط مائل ملوّن + عنوان عريض بحبر فحمي).
 */
@Composable
fun TacticalSectionHeader(
    title: String,
    subtitle: String? = null,
    accent: Color = BroadcastRed,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(if (subtitle != null) 34.dp else 22.dp)
                .clip(SlantedPlateShape(2.dp))
                .background(accent)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = StudioInk,
                maxLines = 1
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = StudioMuted,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * شريط تلميح علوي صغير (Broadcast Ribbon Tag) على نمط شارات الرعاة في The Finals.
 */
@Composable
fun BroadcastTagPill(
    text: String,
    backgroundColor: Color = HudInk,
    contentColor: Color = BroadcastWhite,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(SlantedPlateShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            color = contentColor,
            maxLines = 1
        )
    }
}

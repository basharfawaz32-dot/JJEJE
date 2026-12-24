package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BulletProjectile
import com.example.data.FloatingHitText
import com.example.data.ImpactEffect
import com.example.data.PowerUpType
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.HudInk
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMonoFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TungstenGold
import com.example.ui.theme.TungstenGoldBright
import com.example.ui.theme.VoidBg
import kotlin.math.cos
import kotlin.math.sin

const val RETICLE_CENTER_X = 0.5f
const val RETICLE_CENTER_Y = 0.47f

/**
 * لوحة بث صناعية مشطوفة (Industrial Studio Card) بحد حبر صلب وظل طباعة حاد.
 */
@Composable
fun NeonGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = com.example.ui.theme.StudioBorder,
    backgroundColor: Color = com.example.ui.theme.StudioSurface,
    content: @Composable () -> Unit
) {
    val isDark = com.example.ui.theme.isLightWarsDarkTheme
    val resolvedBorder = if (isDark && borderColor == com.example.ui.theme.StudioInk) com.example.ui.theme.StudioBorder else borderColor
    val shape = ChamferedRectShape(topEndCut = 14.dp, bottomStartCut = 14.dp)
    Box(
        modifier = modifier
            .hardBroadcastShadow(shape = shape, color = com.example.ui.theme.HudInk, offsetX = 4.dp, offsetY = 4.dp, alpha = if (isDark) 0.42f else 0.16f)
            .clip(shape)
            .background(backgroundColor)
            .tacticalDiagonalHatch(color = if (isDark) BroadcastWhite else com.example.ui.theme.StudioInk, alpha = if (isDark) 0.03f else 0.025f, stepDp = 16.dp)
            .border(width = 1.5.dp, color = resolvedBorder.copy(alpha = 0.88f), shape = shape)
    ) {
        // شريط علوي حاد يمنح اللوحة هوية البث الرياضي
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.26f)
                .height(3.dp)
                .background(if (resolvedBorder == com.example.ui.theme.StudioInk || resolvedBorder == com.example.ui.theme.StudioBorder) SignalRed else resolvedBorder)
        )
        content()
    }
}

/**
 * زر بث صناعي مشطوف بزاوية 45° مع ظل طباعة صلب واستجابة ضغط زنبركية.
 */
@Composable
fun NeonActionButton(
    text: String,
    accentColor: Color,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDark = com.example.ui.theme.isLightWarsDarkTheme
    val shape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "btn_scale"
    )
    val isBrightFill = accentColor == TungstenGold || accentColor == com.example.ui.theme.TungstenGoldBright || accentColor == BroadcastWhite || (!isDark && accentColor == com.example.ui.theme.StudioSurface)
    val contentTint = if (!enabled) com.example.ui.theme.StudioMuted else if (isBrightFill) com.example.ui.theme.HudInk else BroadcastWhite

    Box(
        modifier = modifier
            .scale(pressScale)
            .then(
                if (enabled) Modifier.hardBroadcastShadow(shape = shape, color = com.example.ui.theme.HudInk, offsetX = 3.dp, offsetY = 3.dp, alpha = if (isDark) 0.45f else 0.24f)
                else Modifier
            )
            .height(52.dp)
            .clip(shape)
            .background(if (enabled) accentColor else com.example.ui.theme.StudioPanel)
            .border(
                width = 1.5.dp,
                color = if (enabled) (if (isDark) BroadcastWhite.copy(alpha = 0.28f) else com.example.ui.theme.StudioInk) else com.example.ui.theme.StudioBorder,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = BroadcastWhite),
                enabled = enabled,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(5.dp)
                    .height(22.dp)
                    .background(contentTint.copy(alpha = 0.55f))
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                color = contentTint,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    coins: Int? = null,
    crates: Int? = null,
    onBack: () -> Unit
) {
    val isDark = com.example.ui.theme.isLightWarsDarkTheme
    val backShape = ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(com.example.ui.theme.StudioSurface.copy(alpha = 0.94f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .background(com.example.ui.theme.HudInk, backShape)
                        .border(1.dp, if (isDark) com.example.ui.theme.StudioBorder else Color.Transparent, backShape)
                        .testTag("back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = BroadcastWhite
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .height(24.dp)
                        .background(SignalRed, SlantedPlateShape(2.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                    color = com.example.ui.theme.StudioInk
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (crates != null) {
                    HudStatPill(icon = Icons.Default.Inventory2, value = "$crates", accent = com.example.ui.theme.TungstenGoldBright)
                }
                if (coins != null) {
                    HudStatPill(icon = Icons.Default.MonetizationOn, value = "$coins", accent = com.example.ui.theme.TungstenGoldBright)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().height(3.dp)) {
            Box(modifier = Modifier.width(96.dp).height(3.dp).background(SignalRed))
            Box(modifier = Modifier.weight(1f).height(2.dp).background(if (isDark) com.example.ui.theme.StudioBorder else com.example.ui.theme.StudioInk))
        }
    }
}

@Composable
fun HudStatPill(
    icon: ImageVector,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = ChamferedRectShape(topEndCut = 7.dp, bottomStartCut = 7.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(com.example.ui.theme.HudInk.copy(alpha = 0.90f))
            .border(1.dp, accent.copy(alpha = 0.55f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            fontFamily = BarlowCondensedFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 14.sp,
            color = BroadcastWhite
        )
    }
}

/**
 * طبقة القتال الباليستية: رصاص فيزيائي طائر، صواريخ بآثار دخان ولهب،
 * شرارات ارتطام، ونقطة تصويب مركزية دقيقة بطراز Valorant.
 */
@Composable
fun BallisticBattleOverlay(
    bullets: List<BulletProjectile>,
    impacts: List<ImpactEffect>,
    heat: Float,
    isOverheated: Boolean,
    isReloading: Boolean,
    reloadProgress: Float,
    hitMarkerAlpha: Float,
    hitMarkerIsKill: Boolean,
    isLockedOn: Boolean,
    isBlockedByCover: Boolean = false,
    isHeadshotLock: Boolean = false,
    floatingTexts: List<FloatingHitText> = emptyList(),
    modifier: Modifier = Modifier
) {
    val animatedHeat by animateFloatAsState(
        targetValue = heat.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f),
        label = "heat_arc"
    )
    val now = System.currentTimeMillis()
    val reticleSignalRed = SignalRed
    val reticleTungstenGold = TungstenGoldBright

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight

        Canvas(modifier = Modifier.fillMaxSize()) {
            bullets.forEach { b ->
                val p = b.progress.coerceIn(0f, 1f)
                val startX = b.startXNorm * size.width
                val startY = b.startYNorm * size.height
                val headX = (b.startXNorm + (b.targetXNorm - b.startXNorm) * p) * size.width
                val headY = (b.startYNorm + (b.targetYNorm - b.startYNorm) * p) * size.height
                val tailWindow = when {
                    b.isRocket -> 0.36f
                    b.isPellet -> 0.22f
                    else -> 0.34f
                }
                val tailP = (p - tailWindow).coerceAtLeast(0f)
                val tailX = (b.startXNorm + (b.targetXNorm - b.startXNorm) * tailP) * size.width
                val tailY = (b.startYNorm + (b.targetYNorm - b.startYNorm) * tailP) * size.height
                val tracerColor = Color(b.colorHex)

                // وهج فوهة السلاح السريع لحظة خروج الطلقة
                if (!b.isEnemy && p < 0.24f) {
                    val flashFactor = (1f - p / 0.24f).coerceIn(0f, 1f)
                    val flashR = (18.dp.toPx() + (1f - flashFactor) * 14.dp.toPx())
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f * flashFactor),
                                tracerColor.copy(alpha = 0.72f * flashFactor),
                                Color.Transparent
                            ),
                            center = Offset(startX, startY),
                            radius = flashR
                        ),
                        radius = flashR,
                        center = Offset(startX, startY)
                    )
                }

                if (b.isEnemy) {
                    val approachScale = (0.48f + p * 1.25f).coerceIn(0.48f, 1.75f)
                    val orbR = (b.sizeDp.dp.toPx() * approachScale)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, tracerColor.copy(alpha = 0.55f), Color.White),
                            start = Offset(tailX, tailY),
                            end = Offset(headX, headY)
                        ),
                        start = Offset(tailX, tailY),
                        end = Offset(headX, headY),
                        strokeWidth = orbR * 1.15f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, tracerColor, tracerColor.copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(headX, headY),
                            radius = orbR * 2.4f
                        ),
                        radius = orbR * 2.4f,
                        center = Offset(headX, headY)
                    )
                    drawCircle(color = Color.White, radius = orbR * 0.55f, center = Offset(headX, headY))
                } else if (b.isSniperBeam) {
                    val beamAlpha = (1f - p * 0.45f).coerceIn(0.35f, 1f)
                    // هالة خارجية عريضة + غلاف لوني + نواة بيضاء فائقة الحدة
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(tracerColor.copy(alpha = 0.16f), tracerColor.copy(alpha = 0.46f * beamAlpha)),
                            start = Offset(startX, startY),
                            end = Offset(headX, headY)
                        ),
                        start = Offset(startX, startY),
                        end = Offset(headX, headY),
                        strokeWidth = 16.dp.toPx() * beamAlpha,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(tracerColor.copy(alpha = 0.45f), tracerColor.copy(alpha = 0.95f)),
                            start = Offset(startX, startY),
                            end = Offset(headX, headY)
                        ),
                        start = Offset(startX, startY),
                        end = Offset(headX, headY),
                        strokeWidth = 6.5.dp.toPx() * beamAlpha,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = beamAlpha),
                        start = Offset(startX, startY),
                        end = Offset(headX, headY),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, tracerColor.copy(alpha = 0.8f), Color.Transparent),
                            center = Offset(headX, headY),
                            radius = 16.dp.toPx()
                        ),
                        radius = 16.dp.toPx(),
                        center = Offset(headX, headY)
                    )
                } else if (b.isRocket) {
                    val depthScale = (1.22f - p * 0.50f).coerceIn(0.55f, 1.25f)
                    // حلقات دخان متتابعة خلف الصاروخ
                    for (puffIdx in 1..4) {
                        val f = puffIdx / 4f
                        val px = tailX + (headX - tailX) * f
                        val py = tailY + (headY - tailY) * f
                        val smokeR = (4.5f + (1f - f) * 7f).dp.toPx() * depthScale
                        drawCircle(
                            color = Color(0xFFE5E7EB).copy(alpha = (0.18f + f * 0.24f) * (1f - p * 0.3f)),
                            radius = smokeR,
                            center = Offset(px, py)
                        )
                    }
                    // لهب المحرك متعدد الطبقات
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color(0xFFFF6B00), Color(0xFFFFD166)),
                            start = Offset((headX + tailX) * 0.5f, (headY + tailY) * 0.5f),
                            end = Offset(headX, headY)
                        ),
                        start = Offset((headX + tailX) * 0.5f, (headY + tailY) * 0.5f),
                        end = Offset(headX, headY),
                        strokeWidth = 8.5.dp.toPx() * depthScale,
                        cap = StrokeCap.Round
                    )
                    val rRadius = (7.2.dp.toPx() * depthScale).coerceAtLeast(3.2.dp.toPx())
                    drawCircle(color = Color(0xFF27272A), radius = rRadius, center = Offset(headX, headY))
                    drawCircle(color = Color(0xFFFFB703), radius = rRadius * 0.65f, center = Offset(headX, headY))
                    drawCircle(color = Color.White, radius = rRadius * 0.28f, center = Offset(headX, headY))
                } else {
                    val scaleByDepth = (1.18f - p * 0.52f).coerceIn(0.45f, 1.18f)
                    val baseW = (b.sizeDp.dp.toPx() * 0.78f * scaleByDepth)
                    // 1) هالة بلازما خارجية متوهجة
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, tracerColor.copy(alpha = 0.38f)),
                            start = Offset(tailX, tailY),
                            end = Offset(headX, headY)
                        ),
                        start = Offset(tailX, tailY),
                        end = Offset(headX, headY),
                        strokeWidth = baseW * 2.0f,
                        cap = StrokeCap.Round
                    )
                    // 2) مسار الطلقة الأساسي المشبع باللون
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, tracerColor.copy(alpha = 0.92f)),
                            start = Offset(tailX, tailY),
                            end = Offset(headX, headY)
                        ),
                        start = Offset(tailX, tailY),
                        end = Offset(headX, headY),
                        strokeWidth = baseW,
                        cap = StrokeCap.Round
                    )
                    // 3) نواة بيضاء فائقة السطوع داخل الشعاع
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.95f)),
                            start = Offset((headX + tailX) * 0.5f, (headY + tailY) * 0.5f),
                            end = Offset(headX, headY)
                        ),
                        start = Offset((headX + tailX) * 0.5f, (headY + tailY) * 0.5f),
                        end = Offset(headX, headY),
                        strokeWidth = baseW * 0.38f,
                        cap = StrokeCap.Round
                    )
                    // شرارتان خفيفتان خلف الذيل
                    drawCircle(
                        color = tracerColor.copy(alpha = 0.65f),
                        radius = baseW * 0.28f,
                        center = Offset(tailX + (headX - tailX) * 0.22f, tailY + (headY - tailY) * 0.22f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, tracerColor, Color.Transparent),
                            center = Offset(headX, headY),
                            radius = baseW * 1.45f
                        ),
                        radius = baseW * 1.45f,
                        center = Offset(headX, headY)
                    )
                }
            }

            impacts.forEach { imp ->
                val maxAge = if (imp.isExplosion) 540f else 280f
                val age = ((now - imp.createdAtMs) / maxAge).coerceIn(0f, 1f)
                val ix = imp.xNorm * size.width
                val iy = imp.yNorm * size.height
                val alpha = 1f - age

                if (imp.isExplosion) {
                    val blastR = (28.dp.toPx() + age * 88.dp.toPx())
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = alpha * 0.95f),
                                Color(0xFFFFB703).copy(alpha = alpha * 0.80f),
                                Color(0xFFFF4D00).copy(alpha = alpha * 0.48f),
                                Color.Transparent
                            ),
                            center = Offset(ix, iy),
                            radius = blastR
                        ),
                        radius = blastR,
                        center = Offset(ix, iy)
                    )
                    // موجتا صدمة متوسعتان
                    drawCircle(
                        color = Color(0xFFFFD166).copy(alpha = alpha * 0.78f),
                        radius = blastR * 0.92f,
                        center = Offset(ix, iy),
                        style = Stroke(width = 4.2.dp.toPx() * (1f - age * 0.55f))
                    )
                    drawCircle(
                        color = Color(0xFFFF6B00).copy(alpha = alpha * 0.55f),
                        radius = blastR * 0.56f,
                        center = Offset(ix, iy),
                        style = Stroke(width = 2.6.dp.toPx() * (1f - age * 0.5f))
                    )
                    for (k in 0 until 12) {
                        val a = k * (Math.PI / 6.0) + imp.id * 0.23
                        val dist = blastR * (0.45f + 0.65f * age)
                        drawLine(
                            color = Color(0xFFFFD166).copy(alpha = alpha * 0.9f),
                            start = Offset(ix + cos(a).toFloat() * (dist * 0.4f), iy + sin(a).toFloat() * (dist * 0.4f)),
                            end = Offset(ix + cos(a).toFloat() * dist, iy + sin(a).toFloat() * dist),
                            strokeWidth = 2.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    val sparkColor = if (imp.isHitTarget) Color(0xFFFFD166) else Color(0xFF7DD3FC)
                    val ringR = 5.dp.toPx() + age * (if (imp.isHitTarget) 28.dp.toPx() else 20.dp.toPx())
                    // حلقة ارتطام متوسعة
                    drawCircle(
                        color = sparkColor.copy(alpha = alpha * 0.85f),
                        radius = ringR,
                        center = Offset(ix, iy),
                        style = Stroke(width = (2.6.dp.toPx() * (1f - age * 0.6f)).coerceAtLeast(1f))
                    )
                    val sparkDist = 9.dp.toPx() + age * (if (imp.isHitTarget) 34.dp.toPx() else 25.dp.toPx())
                    for (k in 0 until 8) {
                        val a = k * (Math.PI / 4.0) + imp.id * 0.37
                        val lenScale = if (k % 2 == 0) 1f else 0.72f
                        val ex = ix + cos(a).toFloat() * sparkDist * lenScale
                        val ey = iy + sin(a).toFloat() * sparkDist * lenScale
                        val sx = ix + cos(a).toFloat() * (sparkDist * 0.28f)
                        val sy = iy + sin(a).toFloat() * (sparkDist * 0.28f)
                        drawLine(
                            color = sparkColor.copy(alpha = alpha),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color.White.copy(alpha = alpha * 0.9f),
                            start = Offset(sx, sy),
                            end = Offset((sx + ex) * 0.5f, (sy + ey) * 0.5f),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = alpha), sparkColor.copy(alpha = alpha * 0.55f), Color.Transparent),
                            center = Offset(ix, iy),
                            radius = if (imp.isHitTarget) 15.dp.toPx() else 10.dp.toPx()
                        ),
                        radius = if (imp.isHitTarget) 15.dp.toPx() else 10.dp.toPx(),
                        center = Offset(ix, iy)
                    )
                }
            }

            // نقطة التصويب التنافسية الدقيقة (Clean Valorant Crosshair)
            val cx = RETICLE_CENTER_X * size.width
            val cy = RETICLE_CENTER_Y * size.height
            val reticleRadius = 24.dp.toPx()
            val retColor = when {
                isOverheated -> reticleSignalRed
                isBlockedByCover -> reticleTungstenGold
                isLockedOn -> reticleSignalRed
                isReloading -> reticleTungstenGold
                else -> BroadcastWhite
            }

            val arcTopLeft = Offset(cx - reticleRadius - 9.dp.toPx(), cy - reticleRadius - 9.dp.toPx())
            val arcSize = Size((reticleRadius + 9.dp.toPx()) * 2, (reticleRadius + 9.dp.toPx()) * 2)
            if (isReloading) {
                drawArc(
                    color = Color.White.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Butt)
                )
                drawArc(
                    color = reticleTungstenGold,
                    startAngle = -90f,
                    sweepAngle = 360f * reloadProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Butt)
                )
            } else if (animatedHeat > 0.04f) {
                drawArc(
                    color = if (animatedHeat > 0.72f || isOverheated) reticleSignalRed else reticleTungstenGold,
                    startAngle = 140f,
                    sweepAngle = 260f * animatedHeat,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Butt)
                )
            }

            val gap = if (isLockedOn) 6.dp.toPx() else 9.dp.toPx()
            val tick = 12.dp.toPx()
            // ظل رفيع لتحقيق وضوح فائق فوق أي خلفية كاميرا
            val shadow = Color.Black.copy(alpha = 0.55f)
            drawLine(shadow, Offset(cx - gap - tick, cy), Offset(cx - gap, cy), 4.2.dp.toPx(), StrokeCap.Butt)
            drawLine(shadow, Offset(cx + gap, cy), Offset(cx + gap + tick, cy), 4.2.dp.toPx(), StrokeCap.Butt)
            drawLine(shadow, Offset(cx, cy - gap - tick), Offset(cx, cy - gap), 4.2.dp.toPx(), StrokeCap.Butt)
            drawLine(shadow, Offset(cx, cy + gap), Offset(cx, cy + gap + tick), 4.2.dp.toPx(), StrokeCap.Butt)

            drawLine(retColor, Offset(cx - gap - tick, cy), Offset(cx - gap, cy), 2.2.dp.toPx(), StrokeCap.Butt)
            drawLine(retColor, Offset(cx + gap, cy), Offset(cx + gap + tick, cy), 2.2.dp.toPx(), StrokeCap.Butt)
            drawLine(retColor, Offset(cx, cy - gap - tick), Offset(cx, cy - gap), 2.2.dp.toPx(), StrokeCap.Butt)
            drawLine(retColor, Offset(cx, cy + gap), Offset(cx, cy + gap + tick), 2.2.dp.toPx(), StrokeCap.Butt)

            drawCircle(color = Color.Black.copy(alpha = 0.70f), radius = 4.6.dp.toPx(), center = Offset(cx, cy))
            drawCircle(
                color = when {
                    isBlockedByCover -> reticleTungstenGold
                    isLockedOn -> reticleSignalRed
                    else -> BroadcastWhite
                },
                radius = if (isLockedOn) 3.4.dp.toPx() else 2.6.dp.toPx(),
                center = Offset(cx, cy)
            )

            if (isBlockedByCover) {
                val sr = reticleRadius + 2.dp.toPx()
                drawCircle(
                    color = reticleTungstenGold.copy(alpha = 0.88f),
                    radius = sr,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.4.dp.toPx())
                )
                drawLine(
                    color = reticleTungstenGold,
                    start = Offset(cx - sr * 0.65f, cy + sr * 0.65f),
                    end = Offset(cx + sr * 0.65f, cy - sr * 0.65f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Butt
                )
            } else if (isLockedOn) {
                val br = reticleRadius + 2.dp.toPx()
                val bl = 8.dp.toPx()
                val lc = if (isHeadshotLock) reticleTungstenGold else reticleSignalRed
                drawLine(lc, Offset(cx - br, cy - br), Offset(cx - br + bl, cy - br), 2.8.dp.toPx())
                drawLine(lc, Offset(cx - br, cy - br), Offset(cx - br, cy - br + bl), 2.8.dp.toPx())
                drawLine(lc, Offset(cx + br, cy - br), Offset(cx + br - bl, cy - br), 2.8.dp.toPx())
                drawLine(lc, Offset(cx + br, cy - br), Offset(cx + br, cy - br + bl), 2.8.dp.toPx())
                drawLine(lc, Offset(cx - br, cy + br), Offset(cx - br + bl, cy + br), 2.8.dp.toPx())
                drawLine(lc, Offset(cx - br, cy + br), Offset(cx - br, cy + br - bl), 2.8.dp.toPx())
                drawLine(lc, Offset(cx + br, cy + br), Offset(cx + br - bl, cy + br), 2.8.dp.toPx())
                drawLine(lc, Offset(cx + br, cy + br), Offset(cx + br, cy + br - bl), 2.8.dp.toPx())
                if (isHeadshotLock) {
                    drawCircle(
                        color = reticleSignalRed,
                        radius = 11.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            if (hitMarkerAlpha > 0.02f) {
                val hc = (if (hitMarkerIsKill) reticleSignalRed else BroadcastWhite).copy(alpha = hitMarkerAlpha)
                val inner = 5.dp.toPx()
                val outer = 16.dp.toPx()
                drawLine(hc, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), 3.dp.toPx(), StrokeCap.Butt)
                drawLine(hc, Offset(cx + inner, cy - inner), Offset(cx + outer, cy - outer), 3.dp.toPx(), StrokeCap.Butt)
                drawLine(hc, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), 3.dp.toPx(), StrokeCap.Butt)
                drawLine(hc, Offset(cx + inner, cy + inner), Offset(cx + outer, cy + outer), 3.dp.toPx(), StrokeCap.Butt)
            }
        }

        if (isReloading) {
            Text(
                text = "جاري التلقيم",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = HudInk,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = screenW * RETICLE_CENTER_X - 36.dp, y = screenH * RETICLE_CENTER_Y + 42.dp)
                    .background(TungstenGoldBright, SlantedPlateShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }

        floatingTexts.forEach { ft ->
            val age = ((now - ft.createdAtMs) / 820f).coerceIn(0f, 1f)
            Text(
                text = ft.text,
                fontFamily = BarlowCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = Color(ft.colorHex).copy(alpha = 1f - age),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(
                        x = (screenW * ft.xNorm - 22.dp),
                        y = (screenH * (ft.yNorm - age * 0.08f) - 10.dp)
                    )
            )
        }
    }
}

@Composable
fun PowerUpChip(
    type: PowerUpType,
    charges: Int,
    onCooldown: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = charges > 0 && !onCooldown
    val shape = ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)
    Surface(
        modifier = modifier
            .size(56.dp)
            .clickable(enabled = active, onClick = onClick)
            .testTag("powerup_${type.name.lowercase()}"),
        shape = shape,
        color = if (active) com.example.ui.theme.HudGlass.copy(alpha = 0.92f) else com.example.ui.theme.HudInk.copy(alpha = 0.65f),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (active) type.color.copy(alpha = 0.92f) else BroadcastWhite.copy(alpha = 0.25f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = type.labelAr,
                    tint = if (active) type.color else BroadcastWhite.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = type.shortLabelAr,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (active) BroadcastWhite else BroadcastWhite.copy(alpha = 0.45f),
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(if (active) type.color else BroadcastWhite.copy(alpha = 0.3f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$charges",
                    fontSize = 8.sp,
                    fontFamily = TacticalMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = com.example.ui.theme.HudInk
                )
            }
        }
    }
}

/**
 * طبقات التنبيه البصرية أثناء القتال — تشمل «وميض الشاشة البصري القوي» لتأكيد الإصابة
 * مرئياً داخل الغرفة حتى على الأجهزة اللوحية والهواتف التي لا تحتوي مصباح كاميرا خلفي!
 */
@Composable
fun StatusOverlays(
    damageFlashAlpha: Float,
    isFlashed: Boolean,
    hasShield: Boolean,
    beaconColor: Color?,
    countdownValue: Int,
    hitBeaconAlpha: Float = 0f
) {
    // وميض شاشة بصري قوي بلون اللاعب يظهر من بعيد في الغرفة عند إصابته (بديل ذكي للفلاش الخلفي!)
    if (hitBeaconAlpha > 0.04f && beaconColor != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(16.dp, beaconColor.copy(alpha = (hitBeaconAlpha * 0.96f).coerceIn(0f, 1f)))
                .background(beaconColor.copy(alpha = (hitBeaconAlpha * 0.24f).coerceIn(0f, 0.35f)))
                .testTag("optical_hit_beacon_overlay")
        )
    }
    if (hasShield) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(6.dp, TacticalGreen.copy(alpha = 0.72f))
        )
    }
    if (damageFlashAlpha > 0.02f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(6.dp, SignalRed.copy(alpha = damageFlashAlpha * 0.75f))
                .background(SignalRed.copy(alpha = damageFlashAlpha * 0.26f))
        )
    }
    if (isFlashed) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BroadcastWhite.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "قنبلة صاعقة!",
                style = MaterialTheme.typography.headlineLarge,
                color = com.example.ui.theme.HudInk
            )
        }
    }
    if (countdownValue > 0) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.example.ui.theme.HudInk.copy(alpha = 0.74f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$countdownValue",
                    fontFamily = BarlowCondensedFontFamily,
                    fontSize = 136.sp,
                    lineHeight = 136.sp,
                    fontWeight = FontWeight.Black,
                    color = BroadcastWhite
                )
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(4.dp)
                        .background(SignalRed)
                )
            }
        }
    }
}

fun formatMatchClock(sec: Int): String {
    val m = (sec / 60).coerceAtLeast(0)
    val s = (sec % 60).coerceAtLeast(0)
    return "%d:%02d".format(m, s)
}

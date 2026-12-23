package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem
import com.example.data.GunsmithCatalog
import com.example.data.WeaponCategory
import com.example.data.WeaponVisualType
import kotlin.math.sin

/**
 * عارض مسكة السلاح من منظور الشخص الأول (مطابق لأسلوب Light Wars AR):
 * يتجه السلاح من الزاوية السفلية اليمنى نحو نقطة التصويب المركزية،
 * ويُظهر فعلياً جميع الملحقات المركّبة من ورشة التعديل:
 * المنظار، الفوهة/الكاتم، المقبض الأمامي، وحدة الليزر مع شعاع التصويب الحي،
 * خلية الطاقة المتوهجة بلون الشعاع، الطلاء الخارجي، والتعليقة المتدلية.
 */
@Composable
fun FirstPersonBlasterView(
    weapon: BlasterLoadoutItem,
    customization: BlasterCustomization,
    muzzleFlashAlpha: Float = 0f,
    isAimedAtTarget: Boolean = false,
    swayX: Float = 0f,
    swayY: Float = 0f,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "fp_blaster_idle")
    val breath by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "fp_breath"
    )

    val finishItem = GunsmithCatalog.itemById(customization.finishId)
    val beamColor = Color(weapon.bulletColorHex)
    val bodyMain = finishItem?.color ?: Color(0xFFE8E4DC)
    val bodyAccent = finishItem?.accent ?: Color(0xFFD99300)
    val bodyDark = blendColors(bodyMain, Color(0xFF0E131B), 0.72f)
    val bodyMid = blendColors(bodyMain, Color(0xFF1F2733), 0.42f)
    val bodyLight = blendColors(bodyMain, Color(0xFFFFFFFF), 0.25f)

    val isHeavy = weapon.category == WeaponCategory.HEAVY || weapon.visualType == WeaponVisualType.HAVOC_ROCKET
    val isRocket = weapon.visualType == WeaponVisualType.HAVOC_ROCKET
    val isShotgun = weapon.category == WeaponCategory.SHOTGUN
    val isPistol = weapon.category == WeaponCategory.PISTOL
    val isRifle = weapon.category == WeaponCategory.RIFLE

    Canvas(modifier = modifier.testTag("first_person_blaster")) {
        val w = size.width
        val h = size.height
        val idleX = sin(breath) * w * 0.008f + swayX.coerceIn(-0.1f, 0.1f) * w * 0.25f
        val idleY = sin(breath * 2f) * h * 0.012f + swayY.coerceIn(-0.1f, 0.1f) * h * 0.25f

        // نقطة الفوهة الأمامية تتجه نحو منتصف أعلى-يسار لوحة السلاح (باتجاه الشاشة المركزية)
        val muzzleX = (when {
            isPistol -> w * 0.26f
            isShotgun -> w * 0.18f
            isHeavy -> w * 0.14f
            else -> w * 0.17f
        }) + idleX
        val muzzleY = (when {
            isPistol -> h * 0.25f
            isRocket -> h * 0.22f
            else -> h * 0.23f
        }) + idleY

        val backX = w * 0.96f + idleX * 0.5f
        val backTopY = (if (isHeavy) h * 0.44f else h * 0.52f) + idleY * 0.5f
        val backBotY = h * 1.04f + idleY * 0.5f
        val bodyHalfW = when {
            isRocket -> w * 0.135f
            isHeavy -> w * 0.125f
            isShotgun -> w * 0.115f
            isPistol -> w * 0.088f
            else -> w * 0.105f
        }

        // 1) شعاع ليزر التصويب الحي من وحدة الليزر نحو نقطة الهدف
        if (customization.laserId != "laser_off") {
            val laserColor = when (customization.laserId) {
                "laser_tac" -> Color(0xFF16F28A)
                "laser_lock" -> Color(0xFFFF2A4F)
                "laser_dual" -> Color(0xFFFFD166)
                else -> Color(0xFF16F28A)
            }
            val startLx = muzzleX + w * 0.14f
            val startLy = muzzleY + h * 0.15f
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(laserColor.copy(alpha = if (isAimedAtTarget) 0.95f else 0.72f), laserColor.copy(alpha = 0.08f)),
                    start = Offset(startLx, startLy),
                    end = Offset(0f, -h * 0.45f)
                ),
                start = Offset(startLx, startLy),
                end = Offset(0f, -h * 0.45f),
                strokeWidth = if (customization.laserId == "laser_dual") 3.6f else 2.4f,
                cap = StrokeCap.Round
            )
            if (customization.laserId == "laser_dual") {
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF00E5FF).copy(alpha = 0.72f), Color.Transparent),
                        start = Offset(startLx + 10f, startLy - 6f),
                        end = Offset(w * 0.04f, -h * 0.42f)
                    ),
                    start = Offset(startLx + 10f, startLy - 6f),
                    end = Offset(w * 0.04f, -h * 0.42f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 2) القبضة الخلفية (تثبت السلاح من زاوية اليد اليمنى مثل Light Wars AR)
        val gripPath = Path().apply {
            moveTo(w * 0.66f + idleX, h * 0.70f + idleY)
            lineTo(w * 0.88f + idleX, h * 0.72f + idleY)
            lineTo(w * 0.98f + idleX, h * 1.12f)
            lineTo(w * 0.70f + idleX, h * 1.12f)
            close()
        }
        drawPath(gripPath, color = bodyDark)
        // تفصيل المقبض المركّب من الورشة
        val gripAccent = when (customization.gripId) {
            "grip_angled" -> Color(0xFF0088FF)
            "grip_carbon" -> Color(0xFFD31F3C)
            "grip_rubber" -> Color(0xFF334155)
            else -> bodyAccent
        }
        drawLine(gripAccent, Offset(w * 0.72f + idleX, h * 0.78f + idleY), Offset(w * 0.92f + idleX, h * 0.82f + idleY), strokeWidth = 4f)

        // 3) المقبض الأمامي التكتيكي (يظهر بوضوح في الأسلحة الطويلة أو مع الملحق المائل/الكربوني)
        if (!isPistol || customization.gripId != "grip_std") {
            val fgTopX = muzzleX + w * 0.25f
            val fgTopY = muzzleY + h * 0.26f
            val fgPath = Path().apply {
                moveTo(fgTopX, fgTopY)
                lineTo(fgTopX + w * 0.07f, fgTopY + h * 0.04f)
                lineTo(fgTopX + if (customization.gripId == "grip_angled") w * 0.03f else w * 0.06f, fgTopY + h * 0.22f)
                lineTo(fgTopX - w * 0.02f, fgTopY + h * 0.19f)
                close()
            }
            drawPath(fgPath, bodyDark)
            drawPath(fgPath, gripAccent.copy(alpha = 0.85f), style = Stroke(width = 2.2f))
        }

        // 4) الجدار الجانبي ثلاثي الأبعاد للبدن (Left Side Wall facing player's center)
        val sidePath = Path().apply {
            moveTo(muzzleX, muzzleY + h * 0.02f)
            lineTo(backX - bodyHalfW * 0.65f, backTopY + h * 0.02f)
            lineTo(backX - bodyHalfW * 0.55f, backBotY)
            lineTo(muzzleX + w * 0.04f, muzzleY + h * 0.22f)
            close()
        }
        drawPath(
            sidePath,
            brush = Brush.linearGradient(
                colors = listOf(bodyMid, bodyDark, Color(0xFF0A0E14)),
                start = Offset(muzzleX, muzzleY),
                end = Offset(backX, backBotY)
            )
        )

        // 5) السطح العلوي المنظوري (Top Slide / Receiver receding straight toward reticle)
        val topPath = Path().apply {
            moveTo(muzzleX, muzzleY)
            lineTo(muzzleX + bodyHalfW * 0.55f, muzzleY - h * 0.055f)
            lineTo(backX + bodyHalfW * 0.55f, backTopY - h * 0.09f)
            lineTo(backX - bodyHalfW * 0.65f, backTopY + h * 0.02f)
            close()
        }
        drawPath(
            topPath,
            brush = Brush.linearGradient(
                colors = listOf(bodyLight, bodyMain, bodyMid),
                start = Offset(muzzleX, muzzleY - h * 0.05f),
                end = Offset(backX, backTopY)
            )
        )
        drawPath(topPath, Color(0xFF0B1120).copy(alpha = 0.55f), style = Stroke(width = 2.2f))

        // خطوط سكة Picatinny على السطح العلوي
        for (i in 1..6) {
            val t = i / 7.5f
            val rx1 = muzzleX + (backX - bodyHalfW * 0.55f - muzzleX) * t
            val ry1 = muzzleY + (backTopY - muzzleY) * t
            drawLine(
                color = bodyDark.copy(alpha = 0.55f),
                start = Offset(rx1, ry1),
                end = Offset(rx1 + bodyHalfW * (0.45f + t * 0.45f), ry1 - h * (0.04f + t * 0.05f)),
                strokeWidth = 2.2f
            )
        }

        // شريط التشطيب المميز (Finish Accent Stripe)
        drawLine(
            color = bodyAccent,
            start = Offset(muzzleX + w * 0.06f, muzzleY + h * 0.06f),
            end = Offset(backX - bodyHalfW * 0.2f, backTopY + h * 0.14f),
            strokeWidth = 4.5f,
            cap = StrokeCap.Round
        )

        // 6) خلية الطاقة المتوهجة بلون الشعاع المختار (CELL + BEAM)
        val cellGlow = if (customization.cellId == "cell_cryo") Color(0xFF00F0FF)
        else if (customization.cellId == "cell_overdrive") Color(0xFFFFC83D)
        else beamColor
        val cellW = if (customization.cellId == "cell_ext" || customization.cellId == "cell_overdrive") 0.15f else 0.11f
        val cx0 = muzzleX + (backX - muzzleX) * 0.44f
        val cy0 = muzzleY + (backTopY - muzzleY) * 0.48f + h * 0.08f
        drawRoundRect(
            color = Color(0xFF0B1120),
            topLeft = Offset(cx0, cy0),
            size = Size(w * cellW, h * 0.085f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = cellGlow,
            topLeft = Offset(cx0 + 4f, cy0 + 4f),
            size = Size(w * cellW - 8f, h * 0.085f - 8f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // 7) المشعّ / الكاتم / الفوهة الأمامية (EMITTER)
        when (customization.emitterId) {
            "emit_suppress" -> {
                drawLine(
                    color = Color(0xFF0F172A),
                    start = Offset(muzzleX + w * 0.02f, muzzleY),
                    end = Offset(muzzleX - w * 0.11f, muzzleY - h * 0.09f),
                    strokeWidth = bodyHalfW * 0.44f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFF0E9AA7),
                    start = Offset(muzzleX - w * 0.07f, muzzleY - h * 0.06f),
                    end = Offset(muzzleX - w * 0.095f, muzzleY - h * 0.08f),
                    strokeWidth = bodyHalfW * 0.46f,
                    cap = StrokeCap.Round
                )
            }
            "emit_plasma", "emit_apex" -> {
                val glow = if (customization.emitterId == "emit_apex") Color(0xFFFFB800) else Color(0xFFA855F7)
                drawCircle(glow.copy(alpha = 0.85f), radius = bodyHalfW * 0.24f, center = Offset(muzzleX - w * 0.02f, muzzleY - h * 0.01f))
                drawCircle(Color.White.copy(alpha = 0.9f), radius = bodyHalfW * 0.10f, center = Offset(muzzleX - w * 0.02f, muzzleY - h * 0.01f))
            }
            "emit_focus" -> {
                drawCircle(beamColor.copy(alpha = 0.65f), radius = bodyHalfW * 0.18f, center = Offset(muzzleX, muzzleY))
            }
            else -> {
                drawCircle(Color(0xFF0B1120), radius = bodyHalfW * 0.16f, center = Offset(muzzleX + 2f, muzzleY + 2f))
                if (isShotgun) {
                    drawCircle(Color(0xFF0B1120), radius = bodyHalfW * 0.15f, center = Offset(muzzleX + w * 0.055f, muzzleY - h * 0.02f))
                }
            }
        }

        // 8) المنظار المركّب على السطح العلوي (OPTIC) مع نقطة/شبكة مضاءة حية!
        val optX = muzzleX + (backX - muzzleX) * 0.34f + idleX * 0.2f
        val optY = muzzleY + (backTopY - muzzleY) * 0.30f - h * 0.11f
        when (customization.opticId) {
            "optic_iron" -> {
                drawRect(bodyDark, Offset(optX + w * 0.02f, optY + h * 0.05f), Size(w * 0.025f, h * 0.07f))
                drawRect(bodyAccent, Offset(optX + w * 0.028f, optY + h * 0.035f), Size(w * 0.01f, h * 0.02f))
            }
            "optic_reddot" -> {
                drawRoundRect(Color(0xFF0F172A), Offset(optX, optY), Size(w * 0.11f, h * 0.12f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF1E293B), Offset(optX + 5f, optY + 5f), Size(w * 0.11f - 10f, h * 0.12f - 10f), CornerRadius(6f, 6f), style = Stroke(2.2f))
                drawCircle(if (isAimedAtTarget) Color(0xFFFFD166) else Color(0xFFFF2A4F), radius = 4.5f, center = Offset(optX + w * 0.055f, optY + h * 0.06f))
            }
            "optic_holo" -> {
                drawRoundRect(Color(0xFF0B1120), Offset(optX - w * 0.01f, optY - h * 0.01f), Size(w * 0.14f, h * 0.14f), CornerRadius(10f, 10f))
                drawRoundRect(Color(0xFF00A8FF).copy(alpha = 0.22f), Offset(optX + 4f, optY + 4f), Size(w * 0.14f - 8f, h * 0.14f - 8f), CornerRadius(8f, 8f))
                drawCircle(Color(0xFF00E5FF), radius = 9f, center = Offset(optX + w * 0.06f, optY + h * 0.06f), style = Stroke(2.2f))
                drawCircle(Color.White, radius = 2.6f, center = Offset(optX + w * 0.06f, optY + h * 0.06f))
            }
            "optic_scout" -> {
                drawRoundRect(Color(0xFF1E1B2E), Offset(optX - w * 0.02f, optY - h * 0.03f), Size(w * 0.16f, h * 0.16f), CornerRadius(24f, 24f))
                drawCircle(Color(0xFF7C3AED).copy(alpha = 0.35f), radius = h * 0.062f, center = Offset(optX + w * 0.06f, optY + h * 0.05f))
                drawCircle(Color(0xFFA78BFA), radius = h * 0.062f, center = Offset(optX + w * 0.06f, optY + h * 0.05f), style = Stroke(2.5f))
            }
            "optic_thermal" -> {
                drawRoundRect(Color(0xFF1A140A), Offset(optX - w * 0.02f, optY - h * 0.03f), Size(w * 0.16f, h * 0.15f), CornerRadius(12f, 12f))
                drawRoundRect(Color(0xFFFFB800).copy(alpha = 0.25f), Offset(optX + 3f, optY + 3f), Size(w * 0.16f - 6f, h * 0.15f - 6f), CornerRadius(9f, 9f))
                drawCircle(Color(0xFFFFB800), radius = 4.5f, center = Offset(optX + w * 0.06f, optY + h * 0.045f))
                drawLine(Color(0xFFFFB800), Offset(optX + w * 0.015f, optY + h * 0.045f), Offset(optX + w * 0.105f, optY + h * 0.045f), strokeWidth = 1.6f)
            }
        }

        // 9) التعليقة المتدلية على جانب السلاح (CHARM)
        if (customization.charmId != "charm_none") {
            val charmItem = GunsmithCatalog.itemById(customization.charmId)
            val charmColor = charmItem?.color ?: Color(0xFFFFC83D)
            val anchorX = muzzleX + (backX - muzzleX) * 0.28f
            val anchorY = muzzleY + (backTopY - muzzleY) * 0.28f + h * 0.13f
            val swingX = sin(breath * 1.4f + swayX * 8f) * 8f
            drawLine(Color(0xFF94A3B8), Offset(anchorX, anchorY), Offset(anchorX + swingX, anchorY + h * 0.10f), strokeWidth = 2f)
            drawCircle(charmColor, radius = h * 0.038f, center = Offset(anchorX + swingX, anchorY + h * 0.12f))
            drawCircle(Color.White.copy(alpha = 0.7f), radius = h * 0.015f, center = Offset(anchorX + swingX - 2f, anchorY + h * 0.11f))
        }

        // 10) وميض الإطلاق ثلاثي الأبعاد من فوهة السلاح نحو الهدف
        if (muzzleFlashAlpha > 0.04f) {
            val a = muzzleFlashAlpha.coerceIn(0f, 1f)
            val flashTipX = muzzleX - w * (if (customization.emitterId == "emit_suppress") 0.11f else 0.02f)
            val flashTipY = muzzleY - h * (if (customization.emitterId == "emit_suppress") 0.09f else 0.01f)
            val r = h * (if (isRifle || isHeavy || isShotgun) 0.28f else 0.21f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = a), beamColor.copy(alpha = a * 0.85f), Color(0xFFFF5E00).copy(alpha = a * 0.4f), Color.Transparent),
                    center = Offset(flashTipX, flashTipY),
                    radius = r * 1.4f
                ),
                radius = r * 1.4f,
                center = Offset(flashTipX, flashTipY)
            )
            drawLine(
                color = Color.White.copy(alpha = a),
                start = Offset(flashTipX, flashTipY),
                end = Offset(flashTipX - r * 1.1f, flashTipY - r * 0.65f),
                strokeWidth = r * 0.18f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun blendColors(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k
    )
}

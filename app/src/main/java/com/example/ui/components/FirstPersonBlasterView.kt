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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem
import com.example.data.GunsmithCatalog
import com.example.data.WeaponCategory
import com.example.data.WeaponVisualType
import kotlin.math.sin

/**
 * عارض مسكة السلاح ثلاثية الأبعاد بنظام اليد القتالية المصفّحة بأسلوب Light Wars AR الأصلي:
 * - قبضة يد يمنى مصفّحة بالكاربون تمسك بمؤخرة السلاح والزناد مع سوار معصم مضيء بلون الخلية.
 * - يد دعم يسرى تحتضن المقبض الأمامي (Foregrip) في البنادق والرشاشات أو أسفل المقبض في المسدسات.
 * - استجابة حية للارتداد (Recoil)، التصويب الدقيق (ADS)، والاستعراض (Inspect).
 */
@Composable
fun FirstPersonBlasterView(
    weapon: BlasterLoadoutItem,
    customization: BlasterCustomization,
    muzzleFlashAlpha: Float = 0f,
    isAimedAtTarget: Boolean = false,
    isAds: Boolean = false,
    inspectProgress: Float = 0f,
    recoilKick: Float = 0f,
    swayX: Float = 0f,
    swayY: Float = 0f,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "fp_blaster_tactical_grip")
    val breath by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "fp_breath"
    )

    val finishItem = GunsmithCatalog.itemById(customization.finishId)
    val beamColor = Color(weapon.bulletColorHex)
    val bodyMain = finishItem?.color ?: Color(0xFFDCD8CE)
    val bodyAccent = finishItem?.accent ?: Color(0xFFD99300)
    val bodyDark = blendColors(bodyMain, Color(0xFF0A0F18), 0.78f)
    val bodyMid = blendColors(bodyMain, Color(0xFF1E2634), 0.45f)
    val bodySpec = blendColors(bodyMain, Color(0xFFFFFFFF), 0.42f)

    val isHeavy = weapon.category == WeaponCategory.HEAVY || weapon.visualType == WeaponVisualType.HAVOC_ROCKET
    val isRocket = weapon.visualType == WeaponVisualType.HAVOC_ROCKET
    val isShotgun = weapon.category == WeaponCategory.SHOTGUN
    val isPistol = weapon.category == WeaponCategory.PISTOL
    val isSniper = weapon.visualType == WeaponVisualType.KESTREL_SNIPER || weapon.visualType == WeaponVisualType.LONGBOW_DMR

    Canvas(modifier = modifier.testTag("first_person_blaster")) {
        val w = size.width
        val h = size.height
        val idleMul = if (isAds) 0.25f else 1f
        val idleX = (sin(breath) * w * 0.006f + swayX.coerceIn(-0.1f, 0.1f) * w * 0.22f) * idleMul
        val idleY = (sin(breath * 2f) * h * 0.010f + swayY.coerceIn(-0.1f, 0.1f) * h * 0.22f) * idleMul
        val kickBack = recoilKick.coerceIn(0f, 1.4f)
        val slideOffset = kickBack * h * 0.055f
        val inspectDeg = sin(inspectProgress * Math.PI.toFloat()) * 14f
        val pivot = Offset(w * 0.50f, h * 0.62f)

        rotate(degrees = inspectDeg, pivot = pivot) {
            val centerOffset = if (isAds) 0.50f else 0.55f
            val muzzleX = (w * (centerOffset - if (isAds) 0.0f else 0.08f)) + idleX
            val muzzleY = (when {
                isAds -> h * 0.34f
                isPistol -> h * 0.28f
                isRocket -> h * 0.22f
                else -> h * 0.24f
            }) + idleY - kickBack * h * 0.03f

            val baseHalfW = when {
                isRocket -> w * 0.16f
                isHeavy -> w * 0.145f
                isShotgun -> w * 0.132f
                isPistol -> w * 0.095f
                else -> w * 0.116f
            }
            val muzzleHalfW = baseHalfW * (if (isAds) 0.42f else 0.38f)
            val rearCenterX = w * (if (isAds) 0.50f else 0.63f) + idleX * 0.45f
            val rearTopY = h * (if (isAds) 0.56f else 0.54f) + idleY * 0.45f + slideOffset
            val rearBotY = h * 0.94f + idleY * 0.25f + slideOffset * 0.4f

            val cellGlow = when (customization.cellId) {
                "cell_cryo" -> Color(0xFF00F0FF)
                "cell_overdrive" -> Color(0xFFFFC83D)
                else -> beamColor
            }

            // 1) شعاع ليزر التصويب التوجيهي الرفيع نحو وسط الشاشة
            if (customization.laserId != "laser_off") {
                val laserColor = when (customization.laserId) {
                    "laser_tac" -> Color(0xFF16F28A)
                    "laser_lock" -> Color(0xFFFF2A4F)
                    "laser_dual" -> Color(0xFFFFD166)
                    else -> Color(0xFF16F28A)
                }
                val lxStart = muzzleX + muzzleHalfW * 0.95f
                val lyStart = muzzleY + h * 0.09f
                val lxEnd = w * 0.50f
                val lyEnd = -h * (if (isAds) 0.22f else 0.60f)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(laserColor.copy(alpha = if (isAimedAtTarget) 0.95f else 0.72f), laserColor.copy(alpha = 0.06f)),
                        start = Offset(lxStart, lyStart),
                        end = Offset(lxEnd, lyEnd)
                    ),
                    start = Offset(lxStart, lyStart),
                    end = Offset(lxEnd, lyEnd),
                    strokeWidth = if (customization.laserId == "laser_dual") 3.2f else 2.2f,
                    cap = StrokeCap.Round
                )
                if (customization.laserId == "laser_dual") {
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFF00E5FF).copy(alpha = 0.78f), Color.Transparent),
                            start = Offset(muzzleX - muzzleHalfW * 0.95f, lyStart),
                            end = Offset(lxEnd, lyEnd)
                        ),
                        start = Offset(muzzleX - muzzleHalfW * 0.95f, lyStart),
                        end = Offset(lxEnd, lyEnd),
                        strokeWidth = 2.0f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // 1B) يد الدعم اليسرى المصفّحة (خلف السلاح / أسفل السبطانة الأمامية)
            val handRetract = (inspectProgress * 1.85f).coerceIn(0f, 1f)
            if (handRetract < 0.92f) {
                val gripAnchorT = if (isPistol) 0.78f else 0.36f
                val foreGripX = muzzleX + (rearCenterX - muzzleX) * gripAnchorT - if (isPistol) 0f else baseHalfW * 0.28f
                val foreGripY = muzzleY + (rearTopY - muzzleY) * gripAnchorT + h * (if (isPistol) 0.25f else 0.14f) + handRetract * h * 0.42f
                drawSupportLeftHand(
                    w = w,
                    h = h,
                    targetX = foreGripX,
                    targetY = foreGripY,
                    halfW = baseHalfW,
                    glowColor = cellGlow,
                    alpha = 1f - handRetract
                )
            }

            // 2) الألواح الجانبية المائلة (Beveled Chassis Flanks)
            val leftFlank = Path().apply {
                moveTo(muzzleX - muzzleHalfW, muzzleY + h * 0.015f)
                lineTo(rearCenterX - baseHalfW * 1.12f, rearTopY + h * 0.03f)
                lineTo(rearCenterX - baseHalfW * 0.92f, rearBotY)
                lineTo(muzzleX - muzzleHalfW * 0.75f, muzzleY + h * 0.19f)
                close()
            }
            drawPath(
                leftFlank,
                brush = Brush.linearGradient(
                    colors = listOf(bodyMid, bodyDark, Color(0xFF070A10)),
                    start = Offset(muzzleX - muzzleHalfW, muzzleY),
                    end = Offset(rearCenterX - baseHalfW, rearBotY)
                )
            )

            val rightFlank = Path().apply {
                moveTo(muzzleX + muzzleHalfW, muzzleY + h * 0.015f)
                lineTo(rearCenterX + baseHalfW * 1.12f, rearTopY + h * 0.03f)
                lineTo(rearCenterX + baseHalfW * 0.92f, rearBotY)
                lineTo(muzzleX + muzzleHalfW * 0.75f, muzzleY + h * 0.19f)
                close()
            }
            drawPath(
                rightFlank,
                brush = Brush.linearGradient(
                    colors = listOf(bodyMain, bodyMid, bodyDark),
                    start = Offset(muzzleX + muzzleHalfW, muzzleY),
                    end = Offset(rearCenterX + baseHalfW, rearBotY)
                )
            )

            // 3) الغطاء العلوي / الشريحة المنظورية المتجهة للمركز
            val topDeck = Path().apply {
                moveTo(muzzleX - muzzleHalfW, muzzleY)
                lineTo(muzzleX + muzzleHalfW, muzzleY)
                lineTo(rearCenterX + baseHalfW * 1.04f, rearTopY)
                lineTo(rearCenterX - baseHalfW * 1.04f, rearTopY)
                close()
            }
            drawPath(
                topDeck,
                brush = Brush.verticalGradient(
                    colors = listOf(bodySpec, bodyMain, bodyMid),
                    startY = muzzleY,
                    endY = rearTopY + h * 0.04f
                )
            )
            drawPath(topDeck, Color(0xFF090D14).copy(alpha = 0.58f), style = Stroke(width = 2.0f))

            drawLine(
                color = bodySpec.copy(alpha = 0.65f),
                start = Offset(muzzleX, muzzleY + 2f),
                end = Offset(rearCenterX, rearTopY - 2f),
                strokeWidth = 2.0f
            )

            // خطوط سكة Picatinny على السطح العلوي
            val railTicks = if (isPistol) 4 else if (isSniper || isHeavy) 9 else 6
            for (i in 1..railTicks) {
                val t = i / (railTicks + 1.4f)
                val cx = muzzleX + (rearCenterX - muzzleX) * t
                val cy = muzzleY + (rearTopY - muzzleY) * t
                val hw = muzzleHalfW + (baseHalfW * 0.68f - muzzleHalfW) * t
                drawLine(
                    color = bodyDark.copy(alpha = 0.58f),
                    start = Offset(cx - hw * 0.65f, cy),
                    end = Offset(cx + hw * 0.65f, cy),
                    strokeWidth = 2.4f
                )
            }

            // 4) قنوات الطاقة المضيئة الغائرة على الجانبين
            listOf(-1f, 1f).forEach { side ->
                val sx0 = muzzleX + side * muzzleHalfW * 0.88f
                val sy0 = muzzleY + h * 0.07f
                val sx1 = rearCenterX + side * baseHalfW * 0.96f
                val sy1 = rearTopY + h * 0.14f
                drawLine(
                    color = Color(0xFF090D14),
                    start = Offset(sx0, sy0),
                    end = Offset(sx1, sy1),
                    strokeWidth = 7.5f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = cellGlow.copy(alpha = 0.92f),
                    start = Offset(sx0, sy0),
                    end = Offset(sx1, sy1),
                    strokeWidth = 3.4f,
                    cap = StrokeCap.Round
                )
            }

            // 5) الفوهة الأمامية
            val muzzleCoreY = muzzleY - h * 0.01f
            when (customization.emitterId) {
                "emit_suppress" -> {
                    drawRoundRect(
                        color = Color(0xFF0E141E),
                        topLeft = Offset(muzzleX - muzzleHalfW * 0.52f, muzzleCoreY - h * 0.07f),
                        size = Size(muzzleHalfW * 1.04f, h * 0.085f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                    drawLine(
                        color = Color(0xFF1FD6C1),
                        start = Offset(muzzleX - muzzleHalfW * 0.45f, muzzleCoreY - h * 0.055f),
                        end = Offset(muzzleX + muzzleHalfW * 0.45f, muzzleCoreY - h * 0.055f),
                        strokeWidth = 2.6f
                    )
                }
                "emit_plasma", "emit_apex" -> {
                    val glow = if (customization.emitterId == "emit_apex") Color(0xFFFFB800) else Color(0xFFA855F7)
                    drawCircle(glow.copy(alpha = 0.85f), radius = muzzleHalfW * 0.62f, center = Offset(muzzleX, muzzleCoreY))
                    drawCircle(Color.White.copy(alpha = 0.92f), radius = muzzleHalfW * 0.25f, center = Offset(muzzleX, muzzleCoreY))
                }
                else -> {
                    drawOval(
                        color = Color(0xFF080B12),
                        topLeft = Offset(muzzleX - muzzleHalfW * 0.36f, muzzleCoreY - h * 0.025f),
                        size = Size(muzzleHalfW * 0.72f, h * 0.048f)
                    )
                    if (isShotgun && weapon.visualType == WeaponVisualType.WARTHOG_DOUBLE) {
                        drawCircle(cellGlow.copy(alpha = 0.5f), radius = muzzleHalfW * 0.18f, center = Offset(muzzleX - muzzleHalfW * 0.28f, muzzleCoreY))
                        drawCircle(cellGlow.copy(alpha = 0.5f), radius = muzzleHalfW * 0.18f, center = Offset(muzzleX + muzzleHalfW * 0.28f, muzzleCoreY))
                    } else {
                        drawCircle(cellGlow.copy(alpha = 0.65f), radius = muzzleHalfW * 0.18f, center = Offset(muzzleX, muzzleCoreY))
                    }
                }
            }

            // 6) خلية الطاقة الخلفية المدمجة في ظهر السلاح
            val rearCellW = baseHalfW * (if (customization.cellId == "cell_ext" || customization.cellId == "cell_overdrive") 0.88f else 0.64f)
            drawRoundRect(
                color = Color(0xFF090D14),
                topLeft = Offset(rearCenterX - rearCellW * 0.5f, rearTopY + h * 0.06f),
                size = Size(rearCellW, h * 0.09f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = cellGlow,
                topLeft = Offset(rearCenterX - rearCellW * 0.42f, rearTopY + h * 0.075f),
                size = Size(rearCellW * 0.84f, h * 0.06f),
                cornerRadius = CornerRadius(4f, 4f)
            )

            drawLine(
                color = bodyAccent,
                start = Offset(rearCenterX - baseHalfW * 0.8f, rearTopY + h * 0.02f),
                end = Offset(rearCenterX + baseHalfW * 0.8f, rearTopY + h * 0.02f),
                strokeWidth = 4.0f,
                cap = StrokeCap.Round
            )

            // 7) المنظار الشفاف المركّز على خط النظر
            val optT = if (isAds) 0.54f else 0.46f
            val optX = muzzleX + (rearCenterX - muzzleX) * optT
            val optY = muzzleY + (rearTopY - muzzleY) * optT - h * (if (isAds) 0.14f else 0.105f)
            val optW = baseHalfW * (if (isAds) 1.18f else 0.88f)
            val optH = h * (if (isAds) 0.165f else 0.115f)
            when (customization.opticId) {
                "optic_iron" -> {
                    drawRect(bodyDark, Offset(optX - optW * 0.35f, optY + optH * 0.42f), Size(optW * 0.12f, optH * 0.55f))
                    drawRect(bodyDark, Offset(optX + optW * 0.23f, optY + optH * 0.42f), Size(optW * 0.12f, optH * 0.55f))
                    drawCircle(bodyAccent, radius = 3.5f, center = Offset(optX, optY + optH * 0.55f))
                }
                "optic_reddot" -> {
                    drawRoundRect(Color(0xFF0E131D), Offset(optX - optW * 0.5f, optY), Size(optW, optH), CornerRadius(9f, 9f))
                    drawRoundRect(Color(0xFF00D1FF).copy(alpha = 0.14f), Offset(optX - optW * 0.42f, optY + 5f), Size(optW * 0.84f, optH - 10f), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFF334155), Offset(optX - optW * 0.5f, optY), Size(optW, optH), CornerRadius(9f, 9f), style = Stroke(2.2f))
                    drawCircle(if (isAimedAtTarget) Color(0xFFFFD166) else Color(0xFFFF2A4F), radius = if (isAds) 4.8f else 3.8f, center = Offset(optX, optY + optH * 0.5f))
                }
                "optic_holo" -> {
                    drawRoundRect(Color(0xFF0B1120), Offset(optX - optW * 0.56f, optY - 4f), Size(optW * 1.12f, optH + 6f), CornerRadius(10f, 10f))
                    drawRoundRect(Color(0xFF00A8FF).copy(alpha = 0.18f), Offset(optX - optW * 0.46f, optY + 3f), Size(optW * 0.92f, optH - 6f), CornerRadius(7f, 7f))
                    drawCircle(Color(0xFF00E5FF), radius = optH * 0.27f, center = Offset(optX, optY + optH * 0.5f), style = Stroke(2.2f))
                    drawCircle(Color.White, radius = 2.6f, center = Offset(optX, optY + optH * 0.5f))
                }
                "optic_scout" -> {
                    val rad = optH * 0.58f
                    drawCircle(Color(0xFF141824), radius = rad + 4f, center = Offset(optX, optY + optH * 0.48f))
                    drawCircle(Color(0xFF7C3AED).copy(alpha = 0.26f), radius = rad, center = Offset(optX, optY + optH * 0.48f))
                    drawCircle(Color(0xFFA78BFA), radius = rad, center = Offset(optX, optY + optH * 0.48f), style = Stroke(2.6f))
                    drawLine(Color(0xFFA78BFA), Offset(optX - rad * 0.7f, optY + optH * 0.48f), Offset(optX + rad * 0.7f, optY + optH * 0.48f), strokeWidth = 1.4f)
                }
                "optic_thermal" -> {
                    drawRoundRect(Color(0xFF191309), Offset(optX - optW * 0.58f, optY - 4f), Size(optW * 1.16f, optH + 8f), CornerRadius(11f, 11f))
                    drawRoundRect(Color(0xFFFFB800).copy(alpha = 0.22f), Offset(optX - optW * 0.48f, optY + 3f), Size(optW * 0.96f, optH - 4f), CornerRadius(8f, 8f))
                    drawCircle(Color(0xFFFFB800), radius = 4.2f, center = Offset(optX, optY + optH * 0.5f))
                    drawLine(Color(0xFFFFB800), Offset(optX - optW * 0.3f, optY + optH * 0.5f), Offset(optX + optW * 0.3f, optY + optH * 0.5f), strokeWidth = 1.6f)
                }
            }

            // 8) التعليقة المتدلية على الجانب
            if (customization.charmId != "charm_none" && !isAds) {
                val charmItem = GunsmithCatalog.itemById(customization.charmId)
                val charmColor = charmItem?.color ?: Color(0xFFFFC83D)
                val ax = rearCenterX - baseHalfW * 1.04f
                val ay = rearTopY + h * 0.08f
                val swing = sin(breath * 1.5f + swayX * 9f) * 9f
                drawLine(Color(0xFF94A3B8), Offset(ax, ay), Offset(ax + swing, ay + h * 0.11f), strokeWidth = 2f)
                drawCircle(charmColor, radius = h * 0.036f, center = Offset(ax + swing, ay + h * 0.125f))
                drawCircle(Color.White.copy(alpha = 0.72f), radius = h * 0.014f, center = Offset(ax + swing - 2f, ay + h * 0.115f))
            }

            // 8B) اليد اليمنى التكتيكية المصفّحة القابضة على المؤخرة والزناد
            if (handRetract < 0.92f) {
                drawRightTriggerHand(
                    w = w,
                    h = h,
                    gripX = rearCenterX + baseHalfW * 0.12f,
                    gripY = rearTopY + h * 0.22f + handRetract * h * 0.36f,
                    halfW = baseHalfW,
                    glowColor = cellGlow,
                    alpha = 1f - handRetract
                )
            }

            // 9) وميض الإطلاق النظيف من الفوهة المركزية
            if (muzzleFlashAlpha > 0.04f) {
                val a = muzzleFlashAlpha.coerceIn(0f, 1f)
                val flashY = muzzleCoreY - (if (customization.emitterId == "emit_suppress") h * 0.08f else 0f)
                val r = h * (if (isHeavy || isShotgun) 0.27f else 0.20f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = a), beamColor.copy(alpha = a * 0.85f), Color(0xFFFF5E00).copy(alpha = a * 0.4f), Color.Transparent),
                        center = Offset(muzzleX, flashY),
                        radius = r * 1.35f
                    ),
                    radius = r * 1.35f,
                    center = Offset(muzzleX, flashY)
                )
            }
        }
    }
}

private fun DrawScope.drawRightTriggerHand(
    w: Float,
    h: Float,
    gripX: Float,
    gripY: Float,
    halfW: Float,
    glowColor: Color,
    alpha: Float
) {
    val gloveDark = Color(0xFF131822).copy(alpha = alpha)
    val armorPlate = Color(0xFF283244).copy(alpha = alpha)
    val armorHighlight = Color(0xFF475569).copy(alpha = alpha)
    val wristRim = Color(0xFF0B0E14).copy(alpha = alpha)

    // الساعد التكتيكي القادم من أسفل اليمين
    val armPath = Path().apply {
        moveTo(gripX + halfW * 0.35f, gripY - h * 0.02f)
        lineTo(w * 0.96f, h * 0.92f)
        lineTo(w * 0.78f, h * 1.06f)
        lineTo(gripX - halfW * 0.45f, gripY + h * 0.14f)
        close()
    }
    drawPath(
        armPath,
        brush = Brush.linearGradient(
            colors = listOf(armorPlate, gloveDark, wristRim),
            start = Offset(gripX, gripY),
            end = Offset(w * 0.92f, h * 1.04f)
        )
    )

    // درع ظهر الكف (Knuckle Guard) + حلقة الإضاءة التكتيكية
    drawRoundRect(
        color = armorHighlight,
        topLeft = Offset(gripX + halfW * 0.12f, gripY - h * 0.03f),
        size = Size(halfW * 0.92f, h * 0.13f),
        cornerRadius = CornerRadius(14f, 14f)
    )
    drawRoundRect(
        color = wristRim,
        topLeft = Offset(gripX + halfW * 0.12f, gripY - h * 0.03f),
        size = Size(halfW * 0.92f, h * 0.13f),
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 2.2f)
    )

    // الأصابع الثلاثة الملفوفة حول مقبض السلاح
    for (i in 0..2) {
        val fy = gripY + h * (0.01f + i * 0.052f)
        drawRoundRect(
            color = gloveDark,
            topLeft = Offset(gripX - halfW * 0.56f, fy),
            size = Size(halfW * 0.94f, h * 0.042f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = armorHighlight.copy(alpha = alpha * 0.55f),
            topLeft = Offset(gripX - halfW * 0.34f, fy + 3f),
            size = Size(halfW * 0.42f, h * 0.022f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }

    // شريط السوار المضيء على المعصم متزامن مع طاقة السلاح
    drawLine(
        color = glowColor.copy(alpha = alpha * 0.9f),
        start = Offset(gripX + halfW * 0.65f, gripY + h * 0.14f),
        end = Offset(w * 0.88f, h * 0.97f),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSupportLeftHand(
    w: Float,
    h: Float,
    targetX: Float,
    targetY: Float,
    halfW: Float,
    glowColor: Color,
    alpha: Float
) {
    val gloveDark = Color(0xFF10151E).copy(alpha = alpha)
    val armorPlate = Color(0xFF232C3C).copy(alpha = alpha)
    val armorEdge = Color(0xFF475569).copy(alpha = alpha)

    // الساعد الأيسر القادم من أسفل اليسار نحو المقبض الأمامي
    val leftArm = Path().apply {
        moveTo(w * 0.04f, h * 0.96f)
        lineTo(targetX - halfW * 0.48f, targetY - h * 0.03f)
        lineTo(targetX + halfW * 0.12f, targetY + h * 0.11f)
        lineTo(w * 0.22f, h * 1.06f)
        close()
    }
    drawPath(
        leftArm,
        brush = Brush.linearGradient(
            colors = listOf(armorPlate, gloveDark),
            start = Offset(targetX, targetY),
            end = Offset(w * 0.08f, h * 1.02f)
        )
    )

    // كف الدعم القابض على أسفل السبطانة/المقبض الأمامي
    drawRoundRect(
        color = armorPlate,
        topLeft = Offset(targetX - halfW * 0.56f, targetY - h * 0.02f),
        size = Size(halfW * 0.96f, h * 0.11f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawRoundRect(
        color = armorEdge.copy(alpha = alpha * 0.65f),
        topLeft = Offset(targetX - halfW * 0.56f, targetY - h * 0.02f),
        size = Size(halfW * 0.96f, h * 0.11f),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(width = 2.0f)
    )
    drawLine(
        color = glowColor.copy(alpha = alpha * 0.72f),
        start = Offset(w * 0.10f, h * 0.96f),
        end = Offset(targetX - halfW * 0.42f, targetY + h * 0.07f),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )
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

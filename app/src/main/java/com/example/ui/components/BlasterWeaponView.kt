package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem
import com.example.data.WeaponVisualType

/**
 * عارض أسلحة واقعي بتظليل معدني ثلاثي الأبعاد يغطي جميع أسلحة Light Wars AR الـ 23.
 * يدعم وضع المسكة الأولى (firstPersonGrip = true) داخل المعركة لإظهار جميع الملحقات المركّبة،
 * أو وضع العرض الجانبي في الترسانة والورشة (firstPersonGrip = false).
 */
@Composable
fun BlasterWeaponView(
    weapon: BlasterLoadoutItem,
    muzzleFlashAlpha: Float = 0f,
    customization: BlasterCustomization? = null,
    firstPersonGrip: Boolean = false,
    isAimedAtTarget: Boolean = false,
    isAds: Boolean = false,
    inspectProgress: Float = 0f,
    recoilKick: Float = 0f,
    swayX: Float = 0f,
    swayY: Float = 0f,
    modifier: Modifier = Modifier
) {
    if (firstPersonGrip) {
        FirstPersonBlasterView(
            weapon = weapon,
            customization = customization ?: BlasterCustomization(),
            muzzleFlashAlpha = muzzleFlashAlpha,
            isAimedAtTarget = isAimedAtTarget,
            isAds = isAds,
            inspectProgress = inspectProgress,
            recoilKick = recoilKick,
            swayX = swayX,
            swayY = swayY,
            modifier = modifier
        )
        return
    }
    val accent = weapon.rarity.color
    val steelLight = Color(0xFF9AA7BC)
    val steelMid = Color(0xFF475569)
    val steelDark = Color(0xFF1E2633)
    val polymer = Color(0xFF141820)
    val tanMetal = Color(0xFF8D7B60)
    val brass = Color(0xFFE9C46A)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.48f

        val gunMetalBrush = Brush.verticalGradient(
            colors = listOf(steelLight, steelMid, steelDark),
            startY = cy - h * 0.25f,
            endY = cy + h * 0.25f
        )
        val darkBrush = Brush.verticalGradient(
            colors = listOf(steelMid.copy(alpha = 0.85f), polymer),
            startY = cy - h * 0.2f,
            endY = cy + h * 0.35f
        )

        fun drawMuzzleFlash(tipX: Float, tipY: Float, radius: Float) {
            if (muzzleFlashAlpha <= 0.04f) return
            val a = muzzleFlashAlpha.coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = a),
                        Color(0xFFFFD166).copy(alpha = a * 0.85f),
                        Color(0xFFFF5E00).copy(alpha = a * 0.45f),
                        Color.Transparent
                    ),
                    center = Offset(tipX, tipY),
                    radius = radius * 1.9f
                ),
                radius = radius * 1.9f,
                center = Offset(tipX, tipY)
            )
            // ألسنة لهب جانبية
            drawLine(
                Color(0xFFFFD166).copy(alpha = a),
                Offset(tipX, tipY),
                Offset(tipX + radius * 1.4f, tipY),
                strokeWidth = radius * 0.55f,
                cap = StrokeCap.Round
            )
            drawLine(
                Color.White.copy(alpha = a),
                Offset(tipX, tipY),
                Offset(tipX + radius * 0.85f, tipY),
                strokeWidth = radius * 0.25f,
                cap = StrokeCap.Round
            )
        }

        fun drawPistolBase(
            slideLen: Float,
            slideH: Float,
            frameColor: Color,
            hasCompensator: Boolean = false,
            hasExtMag: Boolean = false,
            hasRedDot: Boolean = false,
            hasLaserModule: Boolean = false
        ) {
            val sx = w * 0.26f
            val sw = w * slideLen
            val sh = h * slideH
            val sy = cy - sh * 0.9f

            // المقبض
            val grip = Path().apply {
                moveTo(sx + w * 0.03f, cy)
                lineTo(sx + w * 0.16f, cy)
                lineTo(sx + w * 0.11f, cy + h * 0.36f)
                lineTo(sx - w * 0.02f, cy + h * 0.34f)
                close()
            }
            drawPath(grip, polymer)
            drawPath(grip, steelMid.copy(alpha = 0.55f), style = Stroke(2f))
            // خطوط خشونة المقبض
            for (i in 0..3) {
                val gy = cy + h * (0.09f + i * 0.06f)
                drawLine(steelLight.copy(alpha = 0.18f), Offset(sx + w * 0.01f, gy), Offset(sx + w * 0.12f, gy), strokeWidth = 2f)
            }
            // مخزن مطوّل لـ Piranha
            if (hasExtMag) {
                val mag = Path().apply {
                    moveTo(sx + w * 0.02f, cy + h * 0.33f)
                    lineTo(sx + w * 0.10f, cy + h * 0.33f)
                    lineTo(sx + w * 0.06f, cy + h * 0.48f)
                    lineTo(sx - w * 0.02f, cy + h * 0.47f)
                    close()
                }
                drawPath(mag, steelDark)
                drawLine(accent, Offset(sx - w * 0.01f, cy + h * 0.44f), Offset(sx + w * 0.06f, cy + h * 0.44f), strokeWidth = 3f)
            }
            // واقي الزناد
            drawRoundRect(polymer, Offset(sx + w * 0.15f, cy + h * 0.02f), Size(w * 0.12f, h * 0.13f), CornerRadius(6f, 6f), style = Stroke(4f))
            drawLine(steelLight, Offset(sx + w * 0.19f, cy + h * 0.03f), Offset(sx + w * 0.17f, cy + h * 0.11f), strokeWidth = 3f)

            // الهيكل السفلي
            drawRoundRect(frameColor, Offset(sx + w * 0.02f, cy - h * 0.02f), Size(sw * 0.94f, h * 0.09f), CornerRadius(4f, 4f))
            // الشريحة المعدنية العلوية
            drawRoundRect(gunMetalBrush, Offset(sx, sy), Size(sw, sh), CornerRadius(7f, 7f))
            // فتحة طرد الظرف الفارغ
            drawRoundRect(polymer, Offset(sx + sw * 0.38f, sy + sh * 0.14f), Size(sw * 0.22f, sh * 0.38f), CornerRadius(3f, 3f))
            drawLine(brass.copy(alpha = 0.7f), Offset(sx + sw * 0.40f, sy + sh * 0.34f), Offset(sx + sw * 0.56f, sy + sh * 0.34f), strokeWidth = 3f)
            // حزوز السحب الخلفية
            for (i in 0..4) {
                val x = sx + w * (0.025f + i * 0.018f)
                drawLine(steelDark, Offset(x, sy + sh * 0.16f), Offset(x, sy + sh * 0.85f), strokeWidth = 2f)
            }
            // شريط الندرة الدقيق
            drawLine(accent, Offset(sx + sw * 0.12f, sy + sh * 0.82f), Offset(sx + sw * 0.82f, sy + sh * 0.82f), strokeWidth = 3f)
            // النيشان الأمامي والخلفي
            drawRect(steelLight, Offset(sx + w * 0.02f, sy - h * 0.04f), Size(w * 0.035f, h * 0.04f))
            drawRect(accent, Offset(sx + sw - w * 0.05f, sy - h * 0.04f), Size(w * 0.025f, h * 0.04f))

            if (hasRedDot) {
                drawRoundRect(polymer, Offset(sx + sw * 0.16f, sy - h * 0.12f), Size(w * 0.12f, h * 0.11f), CornerRadius(4f, 4f))
                drawCircle(Color(0xFFFF2A4F), radius = 3.5f, center = Offset(sx + sw * 0.16f + w * 0.06f, sy - h * 0.065f))
            }
            if (hasLaserModule) {
                drawRoundRect(polymer, Offset(sx + sw * 0.54f, cy + h * 0.05f), Size(w * 0.18f, h * 0.075f), CornerRadius(4f, 4f))
                drawCircle(accent, radius = 3f, center = Offset(sx + sw * 0.54f + w * 0.16f, cy + h * 0.087f))
            }
            val tipX = sx + sw + (if (hasCompensator) w * 0.08f else w * 0.02f)
            if (hasCompensator) {
                drawRoundRect(steelDark, Offset(sx + sw, sy + sh * 0.1f), Size(w * 0.075f, sh * 0.85f), CornerRadius(4f, 4f))
                drawRect(polymer, Offset(sx + sw + w * 0.025f, sy + sh * 0.18f), Size(w * 0.02f, sh * 0.45f))
            }
            drawMuzzleFlash(tipX, sy + sh * 0.42f, h * 0.14f)
        }

        fun drawPicatinnyRail(x1: Float, x2: Float, y: Float) {
            drawLine(steelDark, Offset(x1, y), Offset(x2, y), strokeWidth = 5f)
            var rx = x1 + 4f
            while (rx < x2 - 4f) {
                drawRect(steelLight.copy(alpha = 0.55f), Offset(rx, y - 3f), Size(5f, 3f))
                rx += 11f
            }
        }

        fun drawScope(x: Float, y: Float, scopeW: Float, scopeH: Float, isLong: Boolean) {
            // قواعد المنظار
            drawRect(steelDark, Offset(x + scopeW * 0.22f, y + scopeH * 0.7f), Size(scopeW * 0.10f, h * 0.08f))
            drawRect(steelDark, Offset(x + scopeW * 0.68f, y + scopeH * 0.7f), Size(scopeW * 0.10f, h * 0.08f))
            // جسم المنظار
            drawRoundRect(gunMetalBrush, Offset(x, y), Size(scopeW, scopeH), CornerRadius(8f, 8f))
            // عدسة المنظار الزجاجية
            if (isLong) {
                drawRoundRect(polymer, Offset(x + scopeW * 0.82f, y - scopeH * 0.16f), Size(scopeW * 0.22f, scopeH * 1.32f), CornerRadius(6f, 6f))
                drawLine(Color(0xFF38BDF8), Offset(x + scopeW * 1.02f, y - scopeH * 0.05f), Offset(x + scopeW * 1.02f, y + scopeH * 1.05f), strokeWidth = 3f)
            } else {
                drawCircle(Color(0xFF38BDF8).copy(alpha = 0.8f), radius = scopeH * 0.34f, center = Offset(x + scopeW * 0.86f, y + scopeH * 0.5f))
            }
            drawLine(accent, Offset(x + scopeW * 0.12f, y + scopeH * 0.5f), Offset(x + scopeW * 0.74f, y + scopeH * 0.5f), strokeWidth = 2.5f)
        }

        when (weapon.visualType) {
            // === المسدسات (5) ===
            WeaponVisualType.VIPER_PISTOL ->
                drawPistolBase(0.45f, 0.21f, steelDark, hasLaserModule = true)

            WeaponVisualType.ONYX_PISTOL ->
                drawPistolBase(0.49f, 0.24f, polymer, hasCompensator = true)

            WeaponVisualType.PIRANHA_AUTO_PISTOL ->
                drawPistolBase(0.44f, 0.22f, steelDark, hasExtMag = true, hasRedDot = true)

            WeaponVisualType.VOLT_REVOLVER -> {
                // مسدس ريفولفر ثقيل الأسطوانة
                val sx = w * 0.26f
                val grip = Path().apply {
                    moveTo(sx + w * 0.04f, cy + h * 0.04f)
                    lineTo(sx + w * 0.15f, cy + h * 0.04f)
                    lineTo(sx + w * 0.07f, cy + h * 0.38f)
                    lineTo(sx - w * 0.03f, cy + h * 0.34f)
                    close()
                }
                drawPath(grip, tanMetal)
                drawPath(grip, polymer, style = Stroke(2f))
                // أسطوانة الطلقات الستة
                drawRoundRect(gunMetalBrush, Offset(sx + w * 0.15f, cy - h * 0.18f), Size(w * 0.16f, h * 0.24f), CornerRadius(10f, 10f))
                drawLine(steelDark, Offset(sx + w * 0.17f, cy - h * 0.06f), Offset(sx + w * 0.29f, cy - h * 0.06f), strokeWidth = 4f)
                // السبطانة الطويلة الثقيلة
                drawRoundRect(gunMetalBrush, Offset(sx + w * 0.29f, cy - h * 0.17f), Size(w * 0.28f, h * 0.18f), CornerRadius(6f, 6f))
                drawLine(accent, Offset(sx + w * 0.31f, cy - h * 0.11f), Offset(sx + w * 0.55f, cy - h * 0.11f), strokeWidth = 3f)
                drawRect(polymer, Offset(sx + w * 0.31f, cy - h * 0.03f), Size(w * 0.24f, h * 0.05f))
                drawMuzzleFlash(sx + w * 0.59f, cy - h * 0.09f, h * 0.16f)
            }

            WeaponVisualType.CONDOR_MAGNUM ->
                drawPistolBase(0.54f, 0.26f, steelDark, hasCompensator = true, hasRedDot = true, hasLaserModule = true)

            // === الرشاشات الخفيفة (4) ===
            WeaponVisualType.HORNET_SMG,
            WeaponVisualType.LOCUST_SMG,
            WeaponVisualType.MANTIS_SMG,
            WeaponVisualType.MONGOOSE_SMG -> {
                val hasDrum = weapon.visualType == WeaponVisualType.LOCUST_SMG
                val hasSilencer = weapon.visualType == WeaponVisualType.MONGOOSE_SMG
                val isCompact = weapon.visualType == WeaponVisualType.MANTIS_SMG

                // أخمص خلفي مطوي
                drawRoundRect(polymer, Offset(w * 0.12f, cy - h * 0.12f), Size(w * 0.16f, h * 0.09f), CornerRadius(5f, 5f))
                drawLine(steelMid, Offset(w * 0.13f, cy - h * 0.04f), Offset(w * 0.26f, cy - h * 0.04f), strokeWidth = 4f)
                // الهيكل
                val recW = if (isCompact) w * 0.38f else w * 0.44f
                drawRoundRect(gunMetalBrush, Offset(w * 0.24f, cy - h * 0.17f), Size(recW, h * 0.22f), CornerRadius(8f, 8f))
                drawPicatinnyRail(w * 0.28f, w * 0.24f + recW - w * 0.04f, cy - h * 0.18f)
                // منظار ريد دوت مدمج
                drawRoundRect(polymer, Offset(w * 0.38f, cy - h * 0.30f), Size(w * 0.13f, h * 0.11f), CornerRadius(4f, 4f))
                drawCircle(Color(0xFFFF2A4F), radius = 3.5f, center = Offset(w * 0.445f, cy - h * 0.245f))
                // المقبض الخلفي
                val grip = Path().apply {
                    moveTo(w * 0.29f, cy + h * 0.04f)
                    lineTo(w * 0.37f, cy + h * 0.04f)
                    lineTo(w * 0.32f, cy + h * 0.36f)
                    lineTo(w * 0.24f, cy + h * 0.34f)
                    close()
                }
                drawPath(grip, polymer)
                // المخزن
                if (hasDrum) {
                    drawCircle(steelDark, radius = h * 0.16f, center = Offset(w * 0.54f, cy + h * 0.19f))
                    drawCircle(accent.copy(alpha = 0.7f), radius = h * 0.12f, center = Offset(w * 0.54f, cy + h * 0.19f), style = Stroke(3f))
                } else {
                    val mag = Path().apply {
                        moveTo(w * 0.50f, cy + h * 0.04f)
                        lineTo(w * 0.57f, cy + h * 0.04f)
                        lineTo(w * 0.61f, cy + h * 0.36f)
                        lineTo(w * 0.53f, cy + h * 0.37f)
                        close()
                    }
                    drawPath(mag, steelDark)
                    drawLine(accent, Offset(w * 0.52f, cy + h * 0.16f), Offset(w * 0.59f, cy + h * 0.16f), strokeWidth = 3f)
                }
                // السبطانة أو الكاتم
                val barrelStart = w * 0.24f + recW
                val barrelLen = if (hasSilencer) w * 0.22f else w * 0.12f
                drawRoundRect(
                    if (hasSilencer) polymer else steelDark,
                    Offset(barrelStart - 4f, cy - h * 0.12f),
                    Size(barrelLen, if (hasSilencer) h * 0.12f else h * 0.075f),
                    CornerRadius(4f, 4f)
                )
                drawLine(accent, Offset(w * 0.30f, cy - h * 0.03f), Offset(barrelStart - 10f, cy - h * 0.03f), strokeWidth = 3f)
                drawMuzzleFlash(barrelStart + barrelLen, cy - h * 0.07f, h * 0.14f)
            }

            // === البنادق والقناصات (9) ===
            WeaponVisualType.GEPARD_RIFLE,
            WeaponVisualType.STINGRAY_RIFLE,
            WeaponVisualType.RATTLER_BURST,
            WeaponVisualType.KODIAK_RIFLE,
            WeaponVisualType.OSPREY_SUPPRESSED,
            WeaponVisualType.BISON_BATTLE,
            WeaponVisualType.CARACAL_CLASSIFIED,
            WeaponVisualType.LONGBOW_DMR,
            WeaponVisualType.KESTREL_SNIPER -> {
                val isSniper = weapon.visualType == WeaponVisualType.KESTREL_SNIPER
                val isDmr = weapon.visualType == WeaponVisualType.LONGBOW_DMR
                val isSuppressed = weapon.visualType == WeaponVisualType.OSPREY_SUPPRESSED
                val isClassified = weapon.visualType == WeaponVisualType.CARACAL_CLASSIFIED
                val isBurst = weapon.visualType == WeaponVisualType.RATTLER_BURST

                // الأخمص الخلفي التكتيكي
                val stock = Path().apply {
                    moveTo(w * 0.05f, cy - h * 0.07f)
                    lineTo(w * 0.25f, cy - h * 0.12f)
                    lineTo(w * 0.25f, cy + h * 0.05f)
                    lineTo(w * 0.05f, cy + h * 0.16f)
                    close()
                }
                drawPath(stock, if (isClassified) tanMetal else polymer)
                drawPath(stock, steelLight.copy(alpha = 0.25f), style = Stroke(2f))
                // البدن العلوي والمقبض الأمامي
                drawRoundRect(
                    if (isClassified) Brush.verticalGradient(listOf(Color(0xFFD6C29F), tanMetal, steelDark)) else gunMetalBrush,
                    Offset(w * 0.24f, cy - h * 0.14f),
                    Size(w * 0.44f, h * 0.19f),
                    CornerRadius(7f, 7f)
                )
                drawPicatinnyRail(w * 0.27f, w * 0.66f, cy - h * 0.15f)
                // فتحات تهوية اليد الأمامية
                for (i in 0..3) {
                    drawRoundRect(polymer, Offset(w * (0.48f + i * 0.042f), cy - h * 0.09f), Size(w * 0.028f, h * 0.06f), CornerRadius(2f, 2f))
                }
                // السبطانة
                val bEnd = when {
                    isSniper -> w * 0.94f
                    isDmr || isSuppressed -> w * 0.89f
                    else -> w * 0.82f
                }
                drawRoundRect(
                    if (isSuppressed) polymer else steelDark,
                    Offset(w * 0.66f, cy - h * 0.105f),
                    Size(bEnd - w * 0.66f, if (isSuppressed) h * 0.105f else h * 0.065f),
                    CornerRadius(3f, 3f)
                )
                // كابح فوهة كبير للقناص
                if (isSniper || isDmr) {
                    drawRoundRect(steelMid, Offset(bEnd - w * 0.05f, cy - h * 0.125f), Size(w * 0.055f, h * 0.11f), CornerRadius(3f, 3f))
                    // ركيزة ثنائية (Bipod)
                    drawLine(steelDark, Offset(w * 0.64f, cy + h * 0.05f), Offset(w * 0.72f, cy + h * 0.24f), strokeWidth = 4f, cap = StrokeCap.Round)
                }
                // المنظار
                when {
                    isSniper -> drawScope(w * 0.30f, cy - h * 0.33f, w * 0.29f, h * 0.13f, isLong = true)
                    isDmr -> drawScope(w * 0.31f, cy - h * 0.31f, w * 0.24f, h * 0.12f, isLong = true)
                    else -> drawScope(w * 0.34f, cy - h * 0.27f, w * 0.16f, h * 0.10f, isLong = false)
                }
                // المقبض الخلفي + المخزن
                val grip = Path().apply {
                    moveTo(w * 0.27f, cy + h * 0.04f)
                    lineTo(w * 0.34f, cy + h * 0.04f)
                    lineTo(w * 0.30f, cy + h * 0.34f)
                    lineTo(w * 0.22f, cy + h * 0.32f)
                    close()
                }
                drawPath(grip, polymer)
                val mag = Path().apply {
                    moveTo(w * 0.44f, cy + h * 0.04f)
                    lineTo(w * 0.51f, cy + h * 0.04f)
                    lineTo(w * (if (isSniper) 0.50f else 0.55f), cy + h * (if (isSniper) 0.21f else 0.33f))
                    lineTo(w * (if (isSniper) 0.43f else 0.47f), cy + h * (if (isSniper) 0.21f else 0.33f))
                    close()
                }
                drawPath(mag, if (isBurst) accent else steelDark)
                drawLine(accent, Offset(w * 0.28f, cy - h * 0.01f), Offset(w * 0.64f, cy - h * 0.01f), strokeWidth = 3f)
                drawMuzzleFlash(bEnd + w * 0.02f, cy - h * 0.07f, if (isSniper) h * 0.22f else h * 0.16f)
            }

            // === الشوتقن (3) ===
            WeaponVisualType.SQUALL_AUTO_SHOTGUN,
            WeaponVisualType.BREAKER_PUMP,
            WeaponVisualType.WARTHOG_DOUBLE -> {
                val isDouble = weapon.visualType == WeaponVisualType.WARTHOG_DOUBLE
                val isAuto = weapon.visualType == WeaponVisualType.SQUALL_AUTO_SHOTGUN
                // الأخمص
                val stock = Path().apply {
                    moveTo(w * 0.06f, cy + h * 0.12f)
                    lineTo(w * 0.26f, cy - h * 0.09f)
                    lineTo(w * 0.26f, cy + h * 0.09f)
                    lineTo(w * 0.06f, cy + h * 0.26f)
                    close()
                }
                drawPath(stock, if (isDouble) tanMetal else polymer)
                // الهيكل
                drawRoundRect(gunMetalBrush, Offset(w * 0.24f, cy - h * 0.16f), Size(w * 0.34f, h * 0.23f), CornerRadius(8f, 8f))
                // السبطانات
                if (isDouble) {
                    drawRoundRect(steelDark, Offset(w * 0.50f, cy - h * 0.15f), Size(w * 0.34f, h * 0.09f), CornerRadius(4f, 4f))
                    drawRoundRect(steelMid, Offset(w * 0.50f, cy - h * 0.04f), Size(w * 0.34f, h * 0.09f), CornerRadius(4f, 4f))
                } else {
                    drawRoundRect(steelDark, Offset(w * 0.50f, cy - h * 0.14f), Size(w * 0.36f, h * 0.09f), CornerRadius(4f, 4f))
                    drawRoundRect(steelMid, Offset(w * 0.50f, cy - h * 0.03f), Size(w * 0.30f, h * 0.07f), CornerRadius(4f, 4f))
                }
                // مقبض التعبئة (Pump) أو المخزن
                if (isAuto) {
                    drawRoundRect(steelDark, Offset(w * 0.44f, cy + h * 0.05f), Size(w * 0.09f, h * 0.28f), CornerRadius(4f, 4f))
                    drawRect(accent, Offset(w * 0.45f, cy + h * 0.16f), Size(w * 0.07f, h * 0.04f))
                } else {
                    drawRoundRect(polymer, Offset(w * 0.54f, cy + h * 0.04f), Size(w * 0.18f, h * 0.11f), CornerRadius(5f, 5f))
                }
                drawLine(accent, Offset(w * 0.28f, cy - h * 0.08f), Offset(w * 0.54f, cy - h * 0.08f), strokeWidth = 4f)
                drawMuzzleFlash(w * 0.87f, cy - h * 0.08f, h * 0.24f)
            }

            // === الأسلحة الثقيلة (2) ===
            WeaponVisualType.MAMMOTH_LMG -> {
                // رشاش ثقيل بمخزن أسطواني ضخم وسبطانة مثقوبة للتبريد
                drawRoundRect(polymer, Offset(w * 0.06f, cy - h * 0.06f), Size(w * 0.19f, h * 0.18f), CornerRadius(6f, 6f))
                drawRoundRect(gunMetalBrush, Offset(w * 0.23f, cy - h * 0.19f), Size(w * 0.44f, h * 0.26f), CornerRadius(8f, 8f))
                drawPicatinnyRail(w * 0.26f, w * 0.62f, cy - h * 0.20f)
                // مقبض حمل علوي
                drawLine(steelDark, Offset(w * 0.34f, cy - h * 0.20f), Offset(w * 0.34f, cy - h * 0.29f), strokeWidth = 5f)
                drawLine(steelDark, Offset(w * 0.50f, cy - h * 0.20f), Offset(w * 0.50f, cy - h * 0.29f), strokeWidth = 5f)
                drawLine(steelMid, Offset(w * 0.32f, cy - h * 0.29f), Offset(w * 0.52f, cy - h * 0.29f), strokeWidth = 6f, cap = StrokeCap.Round)
                // مخزن الرصاص الضخم
                drawRoundRect(darkBrush, Offset(w * 0.42f, cy + h * 0.06f), Size(w * 0.17f, h * 0.28f), CornerRadius(10f, 10f))
                // شريط رصاص نحاسي بارز
                for (i in 0..3) {
                    drawRoundRect(brass, Offset(w * (0.43f + i * 0.035f), cy + h * 0.02f), Size(w * 0.022f, h * 0.09f), CornerRadius(2f, 2f))
                }
                // السبطانة الثقيلة
                drawRoundRect(steelDark, Offset(w * 0.65f, cy - h * 0.12f), Size(w * 0.24f, h * 0.11f), CornerRadius(4f, 4f))
                drawLine(accent, Offset(w * 0.28f, cy - h * 0.02f), Offset(w * 0.62f, cy - h * 0.02f), strokeWidth = 4f)
                // ركيزة ثنائية
                drawLine(steelDark, Offset(w * 0.68f, cy), Offset(w * 0.78f, cy + h * 0.28f), strokeWidth = 5f, cap = StrokeCap.Round)
                drawMuzzleFlash(w * 0.91f, cy - h * 0.07f, h * 0.20f)
            }

            WeaponVisualType.HAVOC_ROCKET -> {
                // قاذف صواريخ ثقيل محمول على الكتف (Havoc)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF6B725D), Color(0xFF3E4535), Color(0xFF1F241B))),
                    Offset(w * 0.08f, cy - h * 0.18f),
                    Size(w * 0.78f, h * 0.28f),
                    CornerRadius(12f, 12f)
                )
                // حلقات التقوية
                listOf(0.14f, 0.34f, 0.62f, 0.80f).forEach { rx ->
                    drawRoundRect(steelDark, Offset(w * rx, cy - h * 0.21f), Size(w * 0.04f, h * 0.34f), CornerRadius(4f, 4f))
                }
                // فوهة العادم الخلفية
                drawOval(polymer, Offset(w * 0.05f, cy - h * 0.20f), Size(w * 0.08f, h * 0.32f))
                // منظار استهداف جانبي
                drawScope(w * 0.36f, cy - h * 0.36f, w * 0.18f, h * 0.13f, isLong = false)
                // قبضتان سفليتان
                drawRoundRect(polymer, Offset(w * 0.32f, cy + h * 0.09f), Size(w * 0.07f, h * 0.27f), CornerRadius(4f, 4f))
                drawRoundRect(polymer, Offset(w * 0.56f, cy + h * 0.09f), Size(w * 0.07f, h * 0.24f), CornerRadius(4f, 4f))
                // رأس صاروخ أحمر/برتقالي يطل من المقدمة
                val warhead = Path().apply {
                    moveTo(w * 0.84f, cy - h * 0.13f)
                    lineTo(w * 0.94f, cy - h * 0.04f)
                    lineTo(w * 0.84f, cy + h * 0.05f)
                    close()
                }
                drawPath(warhead, Color(0xFFFF5E00))
                drawLine(accent, Offset(w * 0.20f, cy - h * 0.04f), Offset(w * 0.78f, cy - h * 0.04f), strokeWidth = 4f)
                drawMuzzleFlash(w * 0.94f, cy - h * 0.04f, h * 0.25f)
            }
        }
    }
}

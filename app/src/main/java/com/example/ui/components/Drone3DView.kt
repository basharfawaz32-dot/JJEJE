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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.DroneClass
import com.example.data.DroneTarget
import com.example.data.DroneWreck
import com.example.data.SoloBossCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun wrapAngleDiff(rad: Float): Float {
    var a = rad % (2f * PI.toFloat())
    if (a > PI.toFloat()) a -= 2f * PI.toFloat()
    if (a < -PI.toFloat()) a += 2f * PI.toFloat()
    return a
}

/**
 * عارض درون ثلاثي الأبعاد حقيقي بمجسمات مضلّعة مرتّبة بالعمق (Z-Sorted 3D Mesh):
 * يميّز بين الفئات الـ5 (SCOUT/ASSAULT/STRIKER/BULWARK/HUNTER) والزعماء الـ11 مع الدرع الطاقي
 * ويدور فعلياً في فضاء الغرفة 360° حسب موقع الدرون وزاوية الكاميرا/الجيروسكوب.
 */
@Composable
fun Drone3DView(
    drone: DroneTarget,
    isStunned: Boolean,
    isHitFlash: Boolean,
    isAttacking: Boolean,
    isDodging: Boolean,
    isWallFlash: Boolean,
    isAimedAt: Boolean,
    roomYaw: Float = 0f,
    roomPitch: Float = 0f,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "drone_3d_${drone.id}")
    val rotorAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (drone.isBoss) 180 else if (drone.droneClass == DroneClass.SCOUT) 95 else 120, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotor_rad"
    )
    val hoverPulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hover_pulse"
    )

    val hpRatio = (drone.hp.toFloat() / drone.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val isDamaged = hpRatio < 0.55f
    val hasShield = drone.shieldHp > 0
    val bobY = if (isStunned) sin(hoverPulse * 3f + drone.phase) * 0.045f else sin(hoverPulse + drone.phase) * 0.025f
    val classAccent = Color(drone.droneClass.accentColorHex)
    val bossSpec = if (drone.isBoss && drone.bossIndex in 1..SoloBossCatalog.bosses.size) {
        SoloBossCatalog.bosses[drone.bossIndex - 1]
    } else null
    val bossAccent = bossSpec?.let { Color(it.accentColorHex) } ?: Color(0xFFFF7A00)

    val armorTop = when {
        isHitFlash -> Color(0xFFFFFFFF)
        isWallFlash -> Color(0xFFFFD166)
        drone.isBoss -> Color.lerpCompat(Color(0xFF475569), bossAccent, 0.34f)
        drone.droneClass == DroneClass.SCOUT -> Color(0xFF648AA6)
        drone.droneClass == DroneClass.BULWARK -> Color(0xFF4B7A67)
        drone.droneClass == DroneClass.STRIKER -> Color(0xFF6D5560)
        drone.droneClass == DroneClass.HUNTER -> Color(0xFF675285)
        else -> Color(0xFF7B8BA3)
    }
    val armorSide = when {
        isHitFlash -> Color(0xFFDDE5F0)
        drone.isBoss -> Color(0xFF1F2735)
        drone.droneClass == DroneClass.BULWARK -> Color(0xFF1B352D)
        drone.droneClass == DroneClass.HUNTER -> Color(0xFF2B1C3D)
        else -> Color(0xFF2E3A4F)
    }
    val armorFront = when {
        isHitFlash -> Color(0xFFFFFFFF)
        drone.isBoss -> Color(0xFF333E52)
        drone.droneClass == DroneClass.STRIKER -> Color(0xFF4A2530)
        else -> Color(0xFF475569)
    }
    val eyeColor = when {
        isStunned -> Color(0xFF38BDF8)
        isHitFlash -> Color(0xFFFFFFFF)
        drone.isBoss -> bossSpec?.let { Color(it.eyeColorHex) } ?: Color(0xFFFF2A4F)
        isAttacking -> Color(0xFFFF9F1C)
        isDodging -> Color(0xFF00F5D4)
        else -> classAccent
    }
    val thrusterColor = when {
        isStunned -> Color(0xFF38BDF8)
        isDodging -> Color(0xFF00F5D4)
        drone.isBoss -> bossAccent
        else -> classAccent
    }
    val outlineColor = when {
        isWallFlash -> Color(0xFFFFD166)
        isAimedAt -> Color(0xFFFFB800)
        hasShield -> Color(0xFF00F5D4)
        isDodging -> Color(0xFF00F0FF)
        else -> Color(0xFF0B1120)
    }

    // حساب زوايا الدوران الحقيقية ثلاثية الأبعاد مع التفاف 360° صحيح
    val relYaw = wrapAngleDiff(drone.worldX - roomYaw)
    val yawRad = (relYaw * -0.78f + drone.vx * 0.85f).coerceIn(-1.05f, 1.05f)
    val pitchRad = ((drone.worldY - roomPitch) * 0.65f + drone.pitchAngle * 0.025f + drone.vz * 0.35f).coerceIn(-0.68f, 0.68f)
    val stunWobble = if (isStunned) sin(hoverPulse * 5f + drone.phase) * 0.24f else 0f
    val rollRad = (drone.bankAngle * 0.024f + stunWobble).coerceIn(-0.55f, 0.55f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * (0.48f + bobY)
        val unitScale = (minOf(w, h) * 0.56f)

        // شعاع مسح تهديد قتالي يتجه نحو اللاعب أثناء التحضير للهجوم (خط ليزر قناص لـ STRIKER)
        if (isAttacking && !isStunned) {
            val beamPath = Path().apply {
                moveTo(cx - w * 0.04f, cy + h * 0.14f)
                lineTo(cx + w * 0.04f, cy + h * 0.14f)
                lineTo(cx + w * 0.26f, h * 1.15f)
                lineTo(cx - w * 0.26f, h * 1.15f)
                close()
            }
            drawPath(
                path = beamPath,
                brush = Brush.verticalGradient(
                    colors = listOf((if (drone.droneClass == DroneClass.STRIKER) Color(0xFFFF2A4F) else eyeColor).copy(alpha = 0.44f), Color.Transparent),
                    startY = cy + h * 0.14f,
                    endY = h * 1.15f
                )
            )
        }

        // بناء المجسم ثلاثي الأبعاد وإسقاط أوجهه بالعمق والإضاءة الحقيقية
        val mesh = if (drone.isBoss) {
            Drone3DMeshEngine.buildBossGunshipMesh(
                bladeAngleRad = rotorAngle,
                armorTop = armorTop,
                armorSide = armorSide,
                armorFront = armorFront,
                eyeColor = eyeColor,
                thrusterColor = thrusterColor,
                outlineColor = outlineColor,
                isAttacking = isAttacking && !isStunned,
                bossIndex = drone.bossIndex.coerceAtLeast(1),
                hasShield = hasShield
            )
        } else {
            Drone3DMeshEngine.buildQuadDroneMesh(
                bladeAngleRad = rotorAngle,
                armorTop = armorTop,
                armorSide = armorSide,
                armorFront = armorFront,
                eyeColor = eyeColor,
                thrusterColor = thrusterColor,
                outlineColor = outlineColor,
                isAttacking = isAttacking && !isStunned,
                droneClass = drone.droneClass,
                hasShield = hasShield
            )
        }

        val projected = Drone3DMeshEngine.projectFaces(
            faces = mesh,
            yawRad = yawRad,
            pitchRad = pitchRad,
            rollRad = rollRad,
            cx = cx,
            cy = cy,
            unitScale = unitScale
        )

        val reusablePath = Path()
        for (pf in projected) {
            val pts = pf.points
            reusablePath.reset()
            reusablePath.moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                reusablePath.lineTo(pts[i].x, pts[i].y)
            }
            reusablePath.close()
            drawPath(path = reusablePath, color = pf.fillColor)
            val outline = pf.outlineColor
            if (outline != null) {
                drawPath(path = reusablePath, color = outline.copy(alpha = 0.65f), style = Stroke(width = pf.strokeWidth))
            }
        }

        // حلقة درع الطاقة المحيطي عند بقاء الدرع لـ BULWARK أو الزعماء
        if (hasShield) {
            val shieldRatio = (drone.shieldHp.toFloat() / drone.maxShieldHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            drawCircle(
                color = Color(0xFF00F5D4).copy(alpha = 0.25f + shieldRatio * 0.35f),
                radius = minOf(w, h) * 0.48f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.6f)
            )
        }

        // هالة توهج حول العدسة عند التركيز أو الإصابة
        if (isAimedAt) {
            drawCircle(
                color = Color(0xFFFFB800).copy(alpha = 0.32f),
                radius = minOf(w, h) * 0.44f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.4f)
            )
        }

        // دخان وتطاير شرر عند انخفاض صحة الدرون
        if (isDamaged && !isStunned) {
            val puffPhase = (hoverPulse / 6.283185f + drone.phase) % 1f
            val puffY = cy - h * (0.14f + puffPhase * 0.30f)
            val puffX = cx - drone.vx * w * 0.25f + sin(hoverPulse * 2f) * w * 0.04f
            drawCircle(
                color = Color(0xFF334155).copy(alpha = (1f - puffPhase) * 0.60f),
                radius = w * (0.07f + puffPhase * 0.11f),
                center = Offset(puffX, puffY)
            )
            if (hpRatio < 0.30f) {
                drawCircle(
                    color = Color(0xFFFF6B00).copy(alpha = (1f - puffPhase) * 0.72f),
                    radius = w * 0.048f,
                    center = Offset(puffX, cy - h * 0.10f)
                )
            }
        }

        // أقواس كهربائية عند الصعق بقنبلة صاعقة
        if (isStunned) {
            val r = minOf(w, h) * 0.36f
            val p1 = Offset(cx + cos(rotorAngle * 1.4f) * r, cy + sin(rotorAngle * 1.4f) * r * 0.55f)
            val p2 = Offset(cx + cos(rotorAngle * 1.4f + 1.1f) * r * 0.6f, cy + sin(rotorAngle * 1.4f + 1.1f) * r * 0.35f)
            val p3 = Offset(cx + cos(rotorAngle * 1.4f + 2.2f) * r * 0.95f, cy + sin(rotorAngle * 1.4f + 2.2f) * r * 0.48f)
            drawLine(Color(0xFF38BDF8), p1, p2, strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(Color.White, p2, p3, strokeWidth = 2f, cap = StrokeCap.Round)
        }
    }
}

private fun Color.Companion.lerpCompat(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k
    )
}

/**
 * درون حليف ذهبي يحوم بجانب اللاعب داخل الغرفة عند اختيار ميزة نواة الزعيم "درون حليف".
 */
@Composable
fun CompanionDrone3DView(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "helper_drone")
    val rotor by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(110, easing = LinearEasing), RepeatMode.Restart),
        label = "helper_rotor"
    )
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val mesh = Drone3DMeshEngine.buildQuadDroneMesh(
            bladeAngleRad = rotor,
            armorTop = Color(0xFFFFC83D),
            armorSide = Color(0xFF1F2937),
            armorFront = Color(0xFFF59E0B),
            eyeColor = Color(0xFF00F0FF),
            thrusterColor = Color(0xFF00F0FF),
            outlineColor = Color(0xFF0B1120),
            isAttacking = false,
            droneClass = DroneClass.SCOUT,
            hasShield = false
        )
        val projected = Drone3DMeshEngine.projectFaces(
            faces = mesh,
            yawRad = 0.45f,
            pitchRad = 0.14f,
            rollRad = sin(rotor * 0.25f) * 0.08f,
            cx = cx,
            cy = cy,
            unitScale = minOf(size.width, size.height) * 0.54f
        )
        val path = Path()
        for (pf in projected) {
            path.reset()
            path.moveTo(pf.points[0].x, pf.points[0].y)
            for (i in 1 until pf.points.size) path.lineTo(pf.points[i].x, pf.points[i].y)
            path.close()
            drawPath(path, pf.fillColor)
        }
    }
}

/**
 * عارض حطام درون ساقط ثلاثي الأبعاد يدور حول جميع المحاور مع لهب ودخان قبل انفجاره على الأرضية.
 */
@Composable
fun DroneWreckView(
    wreck: DroneWreck,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val rad = Math.toRadians(wreck.rotationDeg.toDouble()).toFloat()

        // هالة نار ودخان خلف الحطام
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color(0xFFFFB703), Color(0xFFFF4D00).copy(alpha = 0.5f), Color.Transparent),
                center = Offset(cx, cy),
                radius = minOf(w, h) * 0.46f
            ),
            radius = minOf(w, h) * 0.46f,
            center = Offset(cx, cy)
        )

        val projected = Drone3DMeshEngine.projectFaces(
            faces = Drone3DMeshEngine.buildWreckMesh(wreck.isBoss),
            yawRad = rad * 1.3f,
            pitchRad = rad * 0.9f,
            rollRad = rad * 1.6f,
            cx = cx,
            cy = cy,
            unitScale = minOf(w, h) * 0.58f
        )

        val path = Path()
        for (pf in projected) {
            path.reset()
            path.moveTo(pf.points[0].x, pf.points[0].y)
            for (i in 1 until pf.points.size) {
                path.lineTo(pf.points[i].x, pf.points[i].y)
            }
            path.close()
            drawPath(path, pf.fillColor)
            val outline = pf.outlineColor
            if (outline != null) {
                drawPath(path, outline.copy(alpha = 0.7f), style = Stroke(width = 1.1f))
            }
        }
    }
}

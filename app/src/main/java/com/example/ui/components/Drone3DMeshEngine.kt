package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * متجه ثلاثي الأبعاد حقيقي لمحرك المجسمات البرمجي للدرونات.
 */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)

    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3): Vec3 = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, -1f)
    }

    fun rotateX(rad: Float): Vec3 {
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(x, y * c - z * s, y * s + z * c)
    }

    fun rotateY(rad: Float): Vec3 {
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(x * c + z * s, y, -x * s + z * c)
    }

    fun rotateZ(rad: Float): Vec3 {
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(x * c - y * s, x * s + y * c, z)
    }
}

/**
 * مضلع/وجه ثلاثي الأبعاد حقيقي مع إضاءة فيزيائية.
 */
data class Face3D(
    val verts: List<Vec3>,
    val baseColor: Color,
    val isEmissive: Boolean = false,
    val outlineColor: Color? = null,
    val alpha: Float = 1f,
    val specularStrength: Float = 0.28f
)

/**
 * وجه ثلاثي الأبعاد بعد الدوران والإسقاط المنظوري وحساب الإضاءة وترتيب العمق (Painter's Algorithm).
 */
data class ProjectedFace(
    val points: List<Offset>,
    val avgZ: Float,
    val fillColor: Color,
    val outlineColor: Color?,
    val strokeWidth: Float = 1.2f
)

/**
 * محرك عرض ثلاثي الأبعاد حقيقي (Software 3D Mesh Rasterizer):
 * - يبني مجسمات متعددة الأوجه (بدن مدرع مشطوف الحواف، أذرع أسطوانية، حلقات تربينات دائرية،
 *   شفرات مراوح دوارة في الفضاء 3D، فوهات مدافع بارزة، وعدسة بصرية غائرة).
 * - يطبّق دوران ثلاثي الأبعاد (Yaw / Pitch / Roll) متفاعل مع موقع الدرون واتجاه نظر الكاميرا.
 * - يرتب جميع الأوجه حسب العمق الحقيقي (Z-Sort) مع تظليل اتجاهي Lambertian + لمعان معدني.
 */
object Drone3DMeshEngine {
    private val keyLightDir = Vec3(-0.35f, -0.78f, -0.52f).normalized()
    private val rimLightDir = Vec3(0.55f, 0.22f, 0.80f).normalized()

    /**
     * يحول مجموعة وجوه ثلاثية الأبعاد إلى وجوه مسقطة منظورياً ومرتبة من الأبعد إلى الأقرب.
     */
    fun projectFaces(
        faces: List<Face3D>,
        yawRad: Float,
        pitchRad: Float,
        rollRad: Float,
        cx: Float,
        cy: Float,
        unitScale: Float,
        cameraDist: Float = 3.2f,
        focal: Float = 2.45f
    ): List<ProjectedFace> {
        val result = ArrayList<ProjectedFace>(faces.size)
        for (face in faces) {
            if (face.verts.size < 3) continue
            val rotated = face.verts.map { v ->
                v.rotateZ(rollRad).rotateX(pitchRad).rotateY(yawRad)
            }
            var avgZ = 0f
            var clipped = false
            val pts = ArrayList<Offset>(rotated.size)
            for (rv in rotated) {
                val depth = cameraDist + rv.z
                if (depth <= 0.35f) {
                    clipped = true
                    break
                }
                val p = focal / depth
                pts.add(Offset(cx + rv.x * p * unitScale, cy + rv.y * p * unitScale))
                avgZ += rv.z
            }
            if (clipped) continue
            avgZ /= rotated.size

            val fill = if (face.isEmissive) {
                face.baseColor.copy(alpha = face.alpha)
            } else {
                val e1 = rotated[1] - rotated[0]
                val e2 = rotated[2] - rotated[0]
                val rawNormal = e1.cross(e2).normalized()
                // استخدام الوجهين بإضاءة موحدة لتجنب اختفاء أي ذراع أو شفرة دقيقة
                val n = if (rawNormal.z > 0f) rawNormal * -1f else rawNormal
                val ndl = (-n.dot(keyLightDir)).coerceIn(0f, 1f)
                val rim = (-n.dot(rimLightDir)).coerceIn(0f, 1f)
                val halfVec = (keyLightDir * -1f + Vec3(0f, 0f, -1f)).normalized()
                val spec = (n.dot(halfVec)).coerceIn(0f, 1f).let { it * it * it * it * face.specularStrength }
                val shade = (0.36f + ndl * 0.68f + rim * 0.22f).coerceIn(0.28f, 1.24f)

                Color(
                    red = (face.baseColor.red * shade + spec).coerceIn(0f, 1f),
                    green = (face.baseColor.green * shade + spec).coerceIn(0f, 1f),
                    blue = (face.baseColor.blue * shade + spec * 1.05f).coerceIn(0f, 1f),
                    alpha = face.alpha
                )
            }

            result.add(
                ProjectedFace(
                    points = pts,
                    avgZ = avgZ,
                    fillColor = fill,
                    outlineColor = face.outlineColor,
                    strokeWidth = if (face.isEmissive) 0.9f else 1.15f
                )
            )
        }
        // ترتيب الرسام الحقيقي: الأبعد أولاً (أكبر z) ثم الأقرب فوقه
        result.sortByDescending { it.avgZ }
        return result
    }

    /**
     * يضيف صندوقاً ثلاثي الأبعاد (6 أوجه مغلقة) بأي مركز وأبعاد.
     */
    private fun addBox(
        out: MutableList<Face3D>,
        center: Vec3,
        hx: Float,
        hy: Float,
        hz: Float,
        topColor: Color,
        sideColor: Color,
        frontColor: Color = sideColor,
        outline: Color? = null,
        isEmissive: Boolean = false,
        alpha: Float = 1f
    ) {
        val x0 = center.x - hx; val x1 = center.x + hx
        val y0 = center.y - hy; val y1 = center.y + hy
        val z0 = center.z - hz; val z1 = center.z + hz

        val p000 = Vec3(x0, y0, z0); val p100 = Vec3(x1, y0, z0)
        val p110 = Vec3(x1, y1, z0); val p010 = Vec3(x0, y1, z0)
        val p001 = Vec3(x0, y0, z1); val p101 = Vec3(x1, y0, z1)
        val p111 = Vec3(x1, y1, z1); val p011 = Vec3(x0, y1, z1)

        // أمام (z0 الأقرب)، خلف (z1 الأبعد)، أعلى (y0)، أسفل (y1)، يسار (x0)، يمين (x1)
        out.add(Face3D(listOf(p000, p100, p110, p010), frontColor, isEmissive, outline, alpha))
        out.add(Face3D(listOf(p101, p001, p011, p111), sideColor, isEmissive, outline, alpha))
        out.add(Face3D(listOf(p001, p101, p100, p000), topColor, isEmissive, outline, alpha))
        out.add(Face3D(listOf(p010, p110, p111, p011), sideColor.copy(alpha = alpha), isEmissive, outline, alpha))
        out.add(Face3D(listOf(p001, p000, p010, p011), sideColor, isEmissive, outline, alpha))
        out.add(Face3D(listOf(p100, p101, p111, p110), sideColor, isEmissive, outline, alpha))
    }

    /**
     * يضيف بدناً مثمّناً مشطوف الحواف ثلاثي الأبعاد (Top / Bottom / 8 angled armor plates).
     */
    private fun addBeveledOctagonHull(
        out: MutableList<Face3D>,
        rx: Float,
        ry: Float,
        rz: Float,
        topColor: Color,
        sideColor: Color,
        frontColor: Color,
        outline: Color
    ) {
        val k = 0.72f
        val topPts = List(8) { i ->
            val a = i * (Math.PI / 4.0) + (Math.PI / 8.0)
            Vec3(cos(a).toFloat() * rx * k, -ry, sin(a).toFloat() * rz * k)
        }
        val midTopPts = List(8) { i ->
            val a = i * (Math.PI / 4.0) + (Math.PI / 8.0)
            Vec3(cos(a).toFloat() * rx, -ry * 0.28f, sin(a).toFloat() * rz)
        }
        val midBotPts = List(8) { i ->
            val a = i * (Math.PI / 4.0) + (Math.PI / 8.0)
            Vec3(cos(a).toFloat() * rx, ry * 0.34f, sin(a).toFloat() * rz)
        }
        val botPts = List(8) { i ->
            val a = i * (Math.PI / 4.0) + (Math.PI / 8.0)
            Vec3(cos(a).toFloat() * rx * 0.68f, ry, sin(a).toFloat() * rz * 0.68f)
        }

        out.add(Face3D(topPts, topColor, outlineColor = outline))
        out.add(Face3D(botPts.reversed(), sideColor, outlineColor = outline))

        for (i in 0 until 8) {
            val n = (i + 1) % 8
            val isFront = (midTopPts[i].z + midTopPts[n].z) < -0.05f
            out.add(Face3D(listOf(topPts[i], topPts[n], midTopPts[n], midTopPts[i]), if (isFront) frontColor else topColor, outlineColor = outline))
            out.add(Face3D(listOf(midTopPts[i], midTopPts[n], midBotPts[n], midBotPts[i]), if (isFront) frontColor else sideColor, outlineColor = outline))
            out.add(Face3D(listOf(midBotPts[i], midBotPts[n], botPts[n], botPts[i]), sideColor, outlineColor = outline))
        }
    }

    /**
     * يضيف حلقة محرك/مروحة ثلاثية الأبعاد بـ 10 أضلاع + شفرات دوارة + دفع سفلي.
     */
    private fun addDuctedRotor3D(
        out: MutableList<Face3D>,
        center: Vec3,
        outerR: Float,
        height: Float,
        bladeAngleRad: Float,
        ringColor: Color,
        thrusterColor: Color,
        outline: Color
    ) {
        val segs = 10
        val innerR = outerR * 0.78f
        val topY = center.y - height * 0.5f
        val botY = center.y + height * 0.5f

        for (i in 0 until segs) {
            val a0 = i * (2.0 * Math.PI / segs)
            val a1 = (i + 1) * (2.0 * Math.PI / segs)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

            val o0t = Vec3(center.x + c0 * outerR, topY, center.z + s0 * outerR)
            val o1t = Vec3(center.x + c1 * outerR, topY, center.z + s1 * outerR)
            val o1b = Vec3(center.x + c1 * outerR, botY, center.z + s1 * outerR)
            val o0b = Vec3(center.x + c0 * outerR, botY, center.z + s0 * outerR)
            out.add(Face3D(listOf(o0t, o1t, o1b, o0b), ringColor, outlineColor = outline))

            val i0t = Vec3(center.x + c0 * innerR, topY, center.z + s0 * innerR)
            val i1t = Vec3(center.x + c1 * innerR, topY, center.z + s1 * innerR)
            out.add(Face3D(listOf(o0t, o1t, i1t, i0t), ringColor))
        }

        // قرص دوران خفيف داخل الحلقة
        val discPts = List(segs) { i ->
            val a = i * (2.0 * Math.PI / segs)
            Vec3(center.x + cos(a).toFloat() * innerR, center.y, center.z + sin(a).toFloat() * innerR)
        }
        out.add(Face3D(discPts, Color(0xFFE2E8F0), isEmissive = true, alpha = 0.14f))

        // شفرتا مروحة ثلاثية الأبعاد تدوران بسرعة حول المحور Y
        for (b in 0..1) {
            val a = bladeAngleRad + b * (Math.PI.toFloat() * 0.5f)
            val dx = cos(a) * innerR * 0.96f
            val dz = sin(a) * innerR * 0.96f
            val px = -sin(a) * outerR * 0.13f
            val pz = cos(a) * outerR * 0.13f
            out.add(
                Face3D(
                    listOf(
                        Vec3(center.x - dx - px, center.y - 0.01f, center.z - dz - pz),
                        Vec3(center.x - dx + px, center.y + 0.01f, center.z - dz + pz),
                        Vec3(center.x + dx + px, center.y + 0.01f, center.z + dz + pz),
                        Vec3(center.x + dx - px, center.y - 0.01f, center.z + dz - pz)
                    ),
                    Color(0xFFF1F5F9),
                    isEmissive = true,
                    alpha = 0.88f
                )
            )
        }

        // محور مركزي + مخروط دفع نفاث سفلي
        addBox(out, center, outerR * 0.18f, height * 0.65f, outerR * 0.18f, ringColor, Color(0xFF0F172A))
        val exhaustPts = listOf(
            Vec3(center.x - outerR * 0.42f, botY, center.z),
            Vec3(center.x + outerR * 0.42f, botY, center.z),
            Vec3(center.x, botY + height * 2.4f, center.z)
        )
        out.add(Face3D(exhaustPts, thrusterColor, isEmissive = true, alpha = 0.52f))
    }

    /**
     * يبني مجسم درون رباعي المراوح كامل ثلاثي الأبعاد مع تمييز الفئات الـ5 (SCOUT/ASSAULT/STRIKER/BULWARK/HUNTER).
     */
    fun buildQuadDroneMesh(
        bladeAngleRad: Float,
        armorTop: Color,
        armorSide: Color,
        armorFront: Color,
        eyeColor: Color,
        thrusterColor: Color,
        outlineColor: Color,
        isAttacking: Boolean,
        droneClass: com.example.data.DroneClass = com.example.data.DroneClass.ASSAULT,
        hasShield: Boolean = false
    ): List<Face3D> {
        val faces = ArrayList<Face3D>(155)
        val widthMul = when (droneClass) {
            com.example.data.DroneClass.SCOUT -> 0.86f
            com.example.data.DroneClass.BULWARK -> 1.24f
            com.example.data.DroneClass.HUNTER -> 1.08f
            com.example.data.DroneClass.STRIKER -> 0.94f
            com.example.data.DroneClass.ASSAULT -> 1.0f
        }
        val heightMul = when (droneClass) {
            com.example.data.DroneClass.SCOUT -> 0.82f
            com.example.data.DroneClass.BULWARK -> 1.22f
            else -> 1.0f
        }

        // 1) البدن المدرع المشطوف ثلاثي الأبعاد
        addBeveledOctagonHull(
            out = faces,
            rx = 0.36f * widthMul,
            ry = 0.22f * heightMul,
            rz = 0.42f * (if (droneClass == com.example.data.DroneClass.STRIKER) 1.18f else 1f),
            topColor = armorTop,
            sideColor = armorSide,
            frontColor = armorFront,
            outline = outlineColor
        )

        // 2) درع قمة علوي + هوائيات / زعانف مميزة لكل فئة
        addBox(faces, Vec3(0f, -0.25f * heightMul, 0.04f), 0.19f * widthMul, 0.055f, 0.22f, armorTop, armorSide, outline = outlineColor)
        when (droneClass) {
            com.example.data.DroneClass.SCOUT -> {
                addBox(faces, Vec3(0.0f, -0.37f, 0.18f), 0.018f, 0.14f, 0.018f, Color(0xFF00E5FF), Color(0xFF0E7490), isEmissive = true)
            }
            com.example.data.DroneClass.STRIKER -> {
                // قناص: سبطانة ليزر طويلة وزعنفة تحديد مدى
                addBox(faces, Vec3(0f, 0.08f, -0.56f), 0.042f, 0.042f, 0.30f, Color(0xFF1F2937), Color(0xFF0F172A), Color(0xFFFF2A4F))
                addBox(faces, Vec3(-0.22f, -0.31f, 0.10f), 0.03f, 0.12f, 0.16f, armorFront, armorSide, outline = outlineColor)
                addBox(faces, Vec3(0.22f, -0.31f, 0.10f), 0.03f, 0.12f, 0.16f, armorFront, armorSide, outline = outlineColor)
            }
            com.example.data.DroneClass.BULWARK -> {
                // مدرّع: ألواح كتف جانبية ثقيلة + صفيحة درع أمامي طاقية
                addBox(faces, Vec3(-0.46f, -0.02f, -0.05f), 0.09f, 0.24f, 0.32f, armorTop, armorSide, outline = outlineColor)
                addBox(faces, Vec3(0.46f, -0.02f, -0.05f), 0.09f, 0.24f, 0.32f, armorTop, armorSide, outline = outlineColor)
            }
            com.example.data.DroneClass.HUNTER -> {
                // صيّاد: جناحان مائلان للخلف بسرعة هجومية
                addBox(faces, Vec3(-0.48f, -0.08f, 0.14f), 0.26f, 0.035f, 0.16f, Color(0xFFA855F7), armorSide, outline = outlineColor)
                addBox(faces, Vec3(0.48f, -0.08f, 0.14f), 0.26f, 0.035f, 0.16f, Color(0xFFA855F7), armorSide, outline = outlineColor)
            }
            com.example.data.DroneClass.ASSAULT -> {
                addBox(faces, Vec3(0.11f, -0.38f, 0.16f), 0.02f, 0.12f, 0.02f, Color(0xFF94A3B8), Color(0xFF334155))
            }
        }

        // 3) فتحة العدسة البصرية الغائرة في المقدمة (Z-)
        addBox(faces, Vec3(0f, -0.02f, -0.41f), 0.17f * widthMul, 0.11f, 0.045f, Color(0xFF0F172A), Color(0xFF0F172A), Color(0xFF0A0F1A))
        addBox(faces, Vec3(0f, -0.02f, -0.445f), 0.10f * widthMul, 0.075f, 0.02f, eyeColor, eyeColor, eyeColor, isEmissive = true)

        // 4) عوادم دفع خلفية متوهجة (Z+)
        addBox(faces, Vec3(-0.14f, 0.02f, 0.43f), 0.07f, 0.05f, 0.03f, thrusterColor, thrusterColor, isEmissive = true, alpha = 0.8f)
        addBox(faces, Vec3(0.14f, 0.02f, 0.43f), 0.07f, 0.05f, 0.03f, thrusterColor, thrusterColor, isEmissive = true, alpha = 0.8f)

        // 5) فوهة الرشاش السفلية البارزة للأمام
        addBox(faces, Vec3(0f, 0.24f * heightMul, -0.08f), 0.06f, 0.07f, 0.26f, Color(0xFF334155), Color(0xFF141821), Color(0xFF0F172A))
        if (isAttacking) {
            addBox(faces, Vec3(0f, 0.24f * heightMul, -0.37f), 0.09f, 0.09f, 0.06f, Color(0xFFFFB703), Color(0xFFFF4D00), isEmissive = true)
        }

        // 6) الأذرع الأربعة البارزة والحلقات الدوارة ثلاثية الأبعاد
        val armScale = if (droneClass == com.example.data.DroneClass.SCOUT) 0.92f else 1.0f
        val armPositions = listOf(
            Vec3(-0.66f * armScale, -0.06f, -0.46f * armScale),
            Vec3(0.66f * armScale, -0.06f, -0.46f * armScale),
            Vec3(-0.64f * armScale, -0.02f, 0.46f * armScale),
            Vec3(0.64f * armScale, -0.02f, 0.46f * armScale)
        )
        armPositions.forEachIndexed { idx, p ->
            val mid = Vec3(p.x * 0.55f, p.y * 0.5f, p.z * 0.55f)
            addBox(
                faces,
                center = mid,
                hx = if (idx < 2) 0.20f else 0.19f,
                hy = 0.042f,
                hz = 0.14f,
                topColor = armorTop,
                sideColor = Color(0xFF1A2233),
                outline = outlineColor
            )
            addDuctedRotor3D(
                out = faces,
                center = p,
                outerR = if (droneClass == com.example.data.DroneClass.BULWARK) 0.30f else 0.27f,
                height = 0.085f,
                bladeAngleRad = bladeAngleRad + idx * 0.7f,
                ringColor = armorSide,
                thrusterColor = thrusterColor,
                outline = outlineColor
            )
        }

        // 7) درع الطاقة الأمامي شبه الشفاف لدرون BULWARK
        if (hasShield) {
            addBox(
                faces,
                center = Vec3(0f, 0f, -0.62f),
                hx = 0.56f,
                hy = 0.34f,
                hz = 0.025f,
                topColor = Color(0xFF22C574),
                sideColor = Color(0xFF00F5D4),
                frontColor = Color(0xFF34D399),
                outline = Color(0xFFFFFFFF),
                isEmissive = true,
                alpha = 0.34f
            )
        }

        return faces
    }

    /**
     * يبني مجسم درون الزعيم الثقيل (11 زعيماً بألوان وشارات تاج/أجنحة متصاعدة).
     */
    fun buildBossGunshipMesh(
        bladeAngleRad: Float,
        armorTop: Color,
        armorSide: Color,
        armorFront: Color,
        eyeColor: Color,
        thrusterColor: Color,
        outlineColor: Color,
        isAttacking: Boolean,
        bossIndex: Int = 1,
        hasShield: Boolean = false
    ): List<Face3D> {
        val faces = ArrayList<Face3D>(175)

        // بدن مركزي ضخم مشطوف
        addBeveledOctagonHull(
            out = faces,
            rx = 0.48f,
            ry = 0.29f,
            rz = 0.52f,
            topColor = armorTop,
            sideColor = armorSide,
            frontColor = armorFront,
            outline = outlineColor
        )

        // برج قتالي علوي مدرع + تاج/قرون الزعيم المتغيرة حسب ترتيبه من 1 إلى 11
        addBox(faces, Vec3(0f, -0.35f, 0.06f), 0.28f, 0.095f, 0.29f, armorTop, armorSide, outline = outlineColor)
        val hornColor = thrusterColor
        if (bossIndex >= 2) {
            addBox(faces, Vec3(-0.28f, -0.45f, -0.10f), 0.05f, 0.14f, 0.08f, hornColor, armorSide, outline = outlineColor)
            addBox(faces, Vec3(0.28f, -0.45f, -0.10f), 0.05f, 0.14f, 0.08f, hornColor, armorSide, outline = outlineColor)
        }
        if (bossIndex >= 5) {
            addBox(faces, Vec3(0f, -0.50f, 0.04f), 0.06f, 0.16f, 0.10f, hornColor, hornColor, isEmissive = true)
        }

        // شريط الرؤية الثلاثي المتوهج (Tri-Optic Visor)
        addBox(faces, Vec3(0f, -0.04f, -0.50f), 0.31f, 0.11f, 0.05f, Color(0xFF0A0F1A), Color(0xFF0A0F1A))
        addBox(faces, Vec3(-0.18f, -0.04f, -0.54f), 0.055f, 0.05f, 0.02f, eyeColor, eyeColor, isEmissive = true)
        addBox(faces, Vec3(0f, -0.04f, -0.55f), 0.075f, 0.065f, 0.025f, eyeColor, eyeColor, isEmissive = true)
        addBox(faces, Vec3(0.18f, -0.04f, -0.54f), 0.055f, 0.05f, 0.02f, eyeColor, eyeColor, isEmissive = true)

        // جناحان مدرعان جانبيان + تربينان ضخمان
        for (sign in listOf(-1f, 1f)) {
            addBox(faces, Vec3(sign * 0.59f, -0.06f, 0f), 0.25f, 0.07f, 0.23f, armorTop, armorSide, outline = outlineColor)
            addDuctedRotor3D(
                out = faces,
                center = Vec3(sign * 0.88f, -0.04f, 0f),
                outerR = 0.35f,
                height = 0.14f,
                bladeAngleRad = bladeAngleRad + sign * 0.6f,
                ringColor = armorTop,
                thrusterColor = thrusterColor,
                outline = outlineColor
            )
            // مدفعان رشاشان ثقيلان أسفل الجناح
            addBox(faces, Vec3(sign * 0.35f, 0.29f, -0.14f), 0.075f, 0.075f, 0.35f, Color(0xFF334155), Color(0xFF111827), Color(0xFF0F172A))
            if (isAttacking) {
                addBox(faces, Vec3(sign * 0.35f, 0.29f, -0.53f), 0.11f, 0.11f, 0.08f, Color(0xFFFFD166), Color(0xFFFF3B30), isEmissive = true)
            }
        }

        // محركات دفع خلفية مزدوجة
        addBox(faces, Vec3(-0.22f, 0.02f, 0.52f), 0.11f, 0.08f, 0.04f, thrusterColor, thrusterColor, isEmissive = true, alpha = 0.88f)
        addBox(faces, Vec3(0.22f, 0.02f, 0.52f), 0.11f, 0.08f, 0.04f, thrusterColor, thrusterColor, isEmissive = true, alpha = 0.88f)

        // حاجز طاقي أمامي للزعيم عند بقاء درعه
        if (hasShield) {
            addBox(
                faces,
                center = Vec3(0f, -0.02f, -0.68f),
                hx = 0.72f,
                hy = 0.42f,
                hz = 0.025f,
                topColor = thrusterColor,
                sideColor = Color(0xFF00E5FF),
                frontColor = thrusterColor,
                outline = Color.White,
                isEmissive = true,
                alpha = 0.26f
            )
        }

        return faces
    }

    /**
     * يبني مجسم حطام محترق ثلاثي الأبعاد يدور حول جميع المحاور أثناء السقوط.
     */
    fun buildWreckMesh(isBoss: Boolean): List<Face3D> {
        val faces = ArrayList<Face3D>(40)
        val scale = if (isBoss) 1.25f else 1f
        addBeveledOctagonHull(
            out = faces,
            rx = 0.34f * scale,
            ry = 0.19f * scale,
            rz = 0.36f * scale,
            topColor = Color(0xFF334155),
            sideColor = Color(0xFF1E293B),
            frontColor = Color(0xFF0F172A),
            outline = Color(0xFFFF6B00)
        )
        addBox(faces, Vec3(-0.42f * scale, 0.06f, -0.18f), 0.22f * scale, 0.045f, 0.08f, Color(0xFF1E293B), Color(0xFF0F172A))
        addBox(faces, Vec3(0.36f * scale, -0.12f, 0.22f), 0.20f * scale, 0.045f, 0.08f, Color(0xFF475569), Color(0xFF0F172A))
        addBox(faces, Vec3(0f, -0.02f, -0.24f), 0.16f * scale, 0.14f * scale, 0.16f * scale, Color(0xFFFFB703), Color(0xFFFF4D00), isEmissive = true, alpha = 0.9f)
        return faces
    }
}

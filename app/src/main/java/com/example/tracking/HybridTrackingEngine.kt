package com.example.tracking

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.camera.core.ImageProxy
import com.example.data.PlayerState
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * المساران المتكاملان للتمييز والتصويب في الغرفة:
 * - للأجهزة الداعمة لـ ARCore: مسار الخريطة المكانية 3D الحقيقية + حجب العمق (مطابق لـ Light Wars AR).
 * - للأجهزة غير الداعمة (أو المختلطة): ابتكارنا الهجين «بصمة الطيف + البوصلة النسبية + وميض الإثبات».
 */
enum class IdentityCaptureMode(val labelAr: String, val descAr: String) {
    FACE_AND_OUTFIT("الوجه + الملابس", "يلتقط ملامح الرأس ولون الملابس معاً لأعلى دقة تمييز"),
    OUTFIT_ONLY("الملابس فقط", "خصوصية تامة — يلتقط ألوان ملابسك فقط دون تصوير الوجه")
}

enum class TrackingMode(val labelAr: String, val badgeAr: String) {
    AR_SPATIAL_DEPTH("تتبع مكاني + عمق ARCore", "ARCore + حجب عمق"),
    AR_SPATIAL("تتبع مكاني ARCore", "ARCore مكاني"),
    CREATIVE_SPECTRUM_IFF("النبضة التكتيكية + البوصلة الذكية", "ابتكار: النبضة التكتيكية")
}

data class SpatialPose(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yawRad: Float = 0f,
    val pitchRad: Float = 0f,
    val headingDeg: Float = 0f,
    val isArCore: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * بصمة هجينة للاعب: ألوان الملابس (12 خانة HSV + تشبع + إضاءة) + بصمة الوجه/الرأس الاختيارية لتمييز اللاعبين بدقة عالية.
 */
data class OutfitSignature(
    val hueBins: List<Float>,
    val avgSat: Float,
    val avgVal: Float,
    val faceHue: Float = -1f,
    val faceSat: Float = -1f,
    val faceVal: Float = -1f
) {
    val hasFaceZone: Boolean get() = faceVal >= 0f && faceSat >= 0f && faceHue >= 0f

    fun toCompactString(): String {
        val bins = hueBins.joinToString(",") { String.format(java.util.Locale.US, "%.3f", it) }
        val base = "$bins|${String.format(java.util.Locale.US, "%.3f", avgSat)}|${String.format(java.util.Locale.US, "%.3f", avgVal)}"
        return if (hasFaceZone) {
            "$base|${String.format(java.util.Locale.US, "%.1f", faceHue)}|${String.format(java.util.Locale.US, "%.3f", faceSat)}|${String.format(java.util.Locale.US, "%.3f", faceVal)}"
        } else {
            base
        }
    }

    companion object {
        const val BIN_COUNT = 12

        fun fromCompactString(raw: String): OutfitSignature? {
            if (raw.isBlank()) return null
            return try {
                val parts = raw.split("|")
                if (parts.size != 3 && parts.size != 6) return null
                val bins = parts[0].split(",").map { it.toFloat() }
                if (bins.size != BIN_COUNT) return null
                val hasFace = parts.size == 6
                OutfitSignature(
                    hueBins = bins,
                    avgSat = parts[1].toFloat().coerceIn(0f, 1f),
                    avgVal = parts[2].toFloat().coerceIn(0f, 1f),
                    faceHue = if (hasFace) parts[3].toFloat().coerceIn(0f, 360f) else -1f,
                    faceSat = if (hasFace) parts[4].toFloat().coerceIn(0f, 1f) else -1f,
                    faceVal = if (hasFace) parts[5].toFloat().coerceIn(0f, 1f) else -1f
                )
            } catch (_: Throwable) {
                null
            }
        }
    }
}

data class ArRayHitResult(
    val targetPlayerId: String? = null,
    val distanceMeters: Float = Float.MAX_VALUE,
    val isHeadshot: Boolean = false,
    val blockedByDepth: Boolean = false
)

data class SpectrumMatchResult(
    val targetPlayerId: String,
    val slotNumber: Int,
    val confidence: Float,
    val isFromBearingTieBreak: Boolean
)

object HybridTrackingEngine {

    private val SLOT_COLORS = listOf(
        0xFF00F0FFL, // لاعب 1: سماوي
        0xFFFF2A6DL, // لاعب 2: قرمزي
        0xFF00E676L, // لاعب 3: زمردي
        0xFFFFB800L, // لاعب 4: ذهبي
        0xFF9D4EDDL, // لاعب 5: بنفسجي
        0xFFFF6B00L, // لاعب 6: برتقالي
        0xFF2979FFL, // لاعب 7: أزرق كهربائي
        0xFFFFEA00L  // لاعب 8: أصفر ليزري
    )

    val slotColorCount: Int get() = SLOT_COLORS.size

    fun slotColorHex(slotNumber: Int): Long {
        val idx = (slotNumber - 1).coerceAtLeast(0) % SLOT_COLORS.size
        return SLOT_COLORS[idx]
    }

    /**
     * فحص آمن لدعم ARCore و Depth API وقت التشغيل دون أي انهيار على الأجهزة غير الداعمة.
     */
    fun detectDeviceTrackingMode(context: Context): TrackingMode {
        return try {
            // فحص وجود حزمة Google Play Services for AR أولاً لمنع أي انهيار في الخدمة الخلفية
            // على الأجهزة غير الداعمة لـ ARCore مثل بعض الأجهزة اللوحية (Honor MagicPad 2).
            val hasArPackage = try {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo("com.google.ar.core", 0)
                true
            } catch (_: Throwable) {
                false
            }
            if (!hasArPackage) {
                return TrackingMode.CREATIVE_SPECTRUM_IFF
            }

            val availability = ArCoreApk.getInstance().checkAvailability(context)
            if (!availability.isSupported) {
                return TrackingMode.CREATIVE_SPECTRUM_IFF
            }
            if (availability == ArCoreApk.Availability.SUPPORTED_INSTALLED) {
                var session: Session? = null
                try {
                    session = Session(context)
                    if (session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) {
                        return TrackingMode.AR_SPATIAL_DEPTH
                    }
                    return TrackingMode.AR_SPATIAL
                } catch (_: Throwable) {
                    return TrackingMode.AR_SPATIAL
                } finally {
                    try {
                        session?.close()
                    } catch (_: Throwable) {
                    }
                }
            }
            TrackingMode.CREATIVE_SPECTRUM_IFF
        } catch (_: Throwable) {
            TrackingMode.CREATIVE_SPECTRUM_IFF
        }
    }

    /**
     * حساب تشابه بصمة لون ملابس شخصين وبصمة الوجه/الرأس (عند توفرها لدى الطرفين).
     */
    fun computeOutfitSimilarity(a: OutfitSignature, b: OutfitSignature): Float {
        if (a.hueBins.size != b.hueBins.size || a.hueBins.isEmpty()) return 0f
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in a.hueBins.indices) {
            val va = a.hueBins[i]
            val vb = b.hueBins[i]
            dot += va * vb
            magA += va * va
            magB += vb * vb
        }
        val histSim = if (magA > 1e-5f && magB > 1e-5f) {
            (dot / (sqrt(magA) * sqrt(magB))).coerceIn(0f, 1f)
        } else 0f

        val satSim = (1f - abs(a.avgSat - b.avgSat) * 1.15f).coerceIn(0f, 1f)
        val valSim = (1f - abs(a.avgVal - b.avgVal) * 1.10f).coerceIn(0f, 1f)

        // تمييز الملابس المحايدة (أسود/أبيض/رمادي) عن الملابس الملونة بدقة
        val aNeutral = a.avgSat < 0.22f
        val bNeutral = b.avgSat < 0.22f
        val outfitSim = when {
            aNeutral && bNeutral -> {
                val strictValSim = (1f - abs(a.avgVal - b.avgVal) * 1.35f).coerceIn(0f, 1f)
                (strictValSim * 0.88f + satSim * 0.12f).coerceIn(0f, 1f)
            }
            aNeutral != bNeutral -> {
                // قميص محايد مقابل قميص ملون مشبع: منع التطابق الكاذب
                ((histSim * 0.35f + satSim * 0.45f + valSim * 0.20f) * 0.65f).coerceIn(0f, 1f)
            }
            else -> {
                (histSim * 0.72f + satSim * 0.14f + valSim * 0.14f).coerceIn(0f, 1f)
            }
        }

        if (a.hasFaceZone && b.hasFaceZone) {
            val fValSim = (1f - abs(a.faceVal - b.faceVal) * 1.35f).coerceIn(0f, 1f)
            val fSatSim = (1f - abs(a.faceSat - b.faceSat) * 1.45f).coerceIn(0f, 1f)
            val rawHueDiff = abs(a.faceHue - b.faceHue)
            val hueDist = minOf(rawHueDiff, 360f - rawHueDiff) / 180f
            val fHueSim = (1f - hueDist * 1.6f).coerceIn(0f, 1f)
            val faceSim = (fValSim * 0.45f + fSatSim * 0.25f + fHueSim * 0.30f).coerceIn(0f, 1f)
            return (outfitSim * 0.72f + faceSim * 0.28f).coerceIn(0f, 1f)
        }

        return outfitSim
    }

    /**
     * مقياس البوصلة النسبية: يتحقق هل هاتف الخصم موجّه نحوك تقريباً (فرق ~180° عن اتجاهك).
     */
    fun computeOppositeHeadingScore(myHeadingDeg: Float, enemyHeadingDeg: Float): Float {
        val expectedOpposite = (myHeadingDeg + 180f) % 360f
        var diff = abs(enemyHeadingDeg - expectedOpposite) % 360f
        if (diff > 180f) diff = 360f - diff
        return (1f - (diff / 180f)).coerceIn(0f, 1f)
    }

    /**
     * محرك المطابقة الذكي:
     * يعتمد بنسبة 90% على تطابق بصمة الملابس (+ الوجه إن وُجدت)، وبنسبة 10% على البوصلة النسبية لفك التشابه التام فقط.
     */
    fun matchSpectrumAndBearing(
        liveTorsoSignature: OutfitSignature?,
        myHeadingDeg: Float,
        candidates: List<PlayerState>
    ): SpectrumMatchResult? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) {
            val only = candidates.first()
            return SpectrumMatchResult(only.id, only.slotNumber, 1f, false)
        }

        var bestPlayer: PlayerState? = null
        var bestScore = -1f
        var bestUsedTieBreak = false
        val anyStored = candidates.any { OutfitSignature.fromCompactString(it.outfitSigCompact) != null }

        candidates.forEach { p ->
            val stored = OutfitSignature.fromCompactString(p.outfitSigCompact)
            val outfitScore = when {
                liveTorsoSignature != null && stored != null -> computeOutfitSimilarity(liveTorsoSignature, stored)
                liveTorsoSignature != null && anyStored -> 0.30f
                else -> 0.50f
            }

            val bearingScore = computeOppositeHeadingScore(myHeadingDeg, p.headingDeg)
            val totalScore = if (liveTorsoSignature != null && anyStored) {
                outfitScore * 0.90f + bearingScore * 0.10f
            } else {
                bearingScore
            }
            if (totalScore > bestScore) {
                bestUsedTieBreak = (stored == null || outfitScore < 0.65f)
                bestScore = totalScore
                bestPlayer = p
            }
        }

        val winner = bestPlayer ?: return null
        return SpectrumMatchResult(
            targetPlayerId = winner.id,
            slotNumber = winner.slotNumber,
            confidence = bestScore.coerceIn(0f, 1f),
            isFromBearingTieBreak = bestUsedTieBreak
        )
    }

    /**
     * مسار ARCore الحقيقي (مطابق تماماً لمبدأ Light Wars AR):
     * إسقاط شعاع ثلاثي الأبعاد من مركز كاميرا اللاعب ضد أسطوانات أجسام الخصوم في الغرفة،
     * ومقارنة المسافة بقراءة خريطة العمق (ARCore Depth API) لإيقاف الطلقة خلف أي حاجز مادي!
     */
    fun castArRayAgainstPlayers(
        originX: Float,
        originY: Float,
        originZ: Float,
        yawRad: Float,
        pitchRad: Float,
        depthMetersAtCenter: Float?,
        enemies: List<PlayerState>,
        bodyRadiusMeters: Float = 0.32f,
        bodyHeightMeters: Float = 1.78f,
        maxRangeMeters: Float = 18f
    ): ArRayHitResult {
        if (enemies.isEmpty()) return ArRayHitResult()

        // اتجاه الشعاع ثلاثي الأبعاد للأمام من الكاميرا
        val cosPitch = cos(pitchRad)
        val dx = sin(yawRad) * cosPitch
        val dy = sin(pitchRad)
        val dz = -cos(yawRad) * cosPitch

        var closestHit: ArRayHitResult? = null

        enemies.forEach { enemy ->
            // مركز جسم الخصم أفقياً (افتراض ارتفاع الكاميرا قرب الصدر 1.3م، والرأس أعلى قليلاً)
            val ocX = originX - enemy.poseX
            val ocZ = originZ - enemy.poseZ
            val a = dx * dx + dz * dz
            if (a < 1e-5f) return@forEach
            val b = 2f * (ocX * dx + ocZ * dz)
            val c = ocX * ocX + ocZ * ocZ - bodyRadiusMeters * bodyRadiusMeters
            val disc = b * b - 4f * a * c
            if (disc < 0f) return@forEach

            val sqrtD = sqrt(disc)
            val t = ((-b - sqrtD) / (2f * a)).let { if (it > 0.15f) it else (-b + sqrtD) / (2f * a) }
            if (t <= 0.15f || t > maxRangeMeters) return@forEach

            val hitY = originY + dy * t
            val bodyBottomY = enemy.poseY - 1.15f
            val bodyTopY = bodyBottomY + bodyHeightMeters
            if (hitY < bodyBottomY || hitY > bodyTopY) return@forEach

            val isHeadshot = hitY >= (bodyTopY - 0.34f)
            val blocked = depthMetersAtCenter != null &&
                depthMetersAtCenter > 0.25f &&
                depthMetersAtCenter < (t - 0.20f)

            if (closestHit == null || t < closestHit!!.distanceMeters) {
                closestHit = ArRayHitResult(
                    targetPlayerId = if (blocked) null else enemy.id,
                    distanceMeters = t,
                    isHeadshot = isHeadshot && !blocked,
                    blockedByDepth = blocked
                )
            }
        }

        return closestHit ?: ArRayHitResult()
    }

    data class NormalizedRegion(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    )

    /**
     * يحول بصمة الملابس إلى لون تقريبي واضح لعرض معاينة لونية فورية للاعب قبل البدء.
     */
    fun dominantPreviewColorArgb(sig: OutfitSignature): Long {
        if (sig.avgSat < 0.16f) {
            val v = (sig.avgVal * 255f).toInt().coerceIn(28, 240)
            return (0xFFL shl 24) or (v.toLong() shl 16) or (v.toLong() shl 8) or v.toLong()
        }
        var maxIdx = 0
        var maxVal = -1f
        for (i in sig.hueBins.indices) {
            if (sig.hueBins[i] > maxVal) {
                maxVal = sig.hueBins[i]
                maxIdx = i
            }
        }
        val hueDeg = maxIdx * 30f + 15f
        val rgb = android.graphics.Color.HSVToColor(
            floatArrayOf(hueDeg, sig.avgSat.coerceIn(0.25f, 1f), sig.avgVal.coerceIn(0.30f, 1f))
        )
        return rgb.toLong() and 0xFFFFFFFFL
    }

    /**
     * يستخرج بصمة هجينة (الملابس + الوجه/الرأس اختيارياً) من إطار الكاميرا بمراعاة دوران المستشعر والتنعيم الطيفي.
     */
    fun extractFaceAndOutfitSignatureFromYuv(
        image: ImageProxy,
        headRegion: NormalizedRegion? = null,
        torsoRegion: NormalizedRegion? = null,
        sampleStep: Int = 6,
        includeFace: Boolean = true
    ): OutfitSignature? {
        return try {
            val yPlane = image.planes[0]
            val uPlane = image.planes.getOrNull(1) ?: return null
            val vPlane = image.planes.getOrNull(2) ?: return null
            val w = image.width
            val h = image.height
            if (w < 24 || h < 24) return null

            val rotDeg = image.imageInfo.rotationDegrees
            val yBuf = yPlane.buffer
            val uBuf = uPlane.buffer
            val vBuf = vPlane.buffer
            val yLimit = yBuf.limit()
            val uLimit = uBuf.limit()
            val vLimit = vBuf.limit()

            val effectiveTorso = torsoRegion ?: NormalizedRegion(0.35f, 0.46f, 0.65f, 0.80f)
            val effectiveHead = headRegion ?: NormalizedRegion(0.38f, 0.16f, 0.62f, 0.42f)

            val bins = FloatArray(OutfitSignature.BIN_COUNT)
            var satSum = 0f
            var valSum = 0f
            var torsoSamples = 0

            val nxMinT = effectiveTorso.left.coerceIn(0.02f, 0.96f)
            val nxMaxT = effectiveTorso.right.coerceIn(nxMinT + 0.04f, 0.98f)
            val nyMinT = effectiveTorso.top.coerceIn(0.02f, 0.96f)
            val nyMaxT = effectiveTorso.bottom.coerceIn(nyMinT + 0.04f, 0.98f)

            val gridN = (if (sampleStep >= 8) 7 else 10)
            val stepX = (nxMaxT - nxMinT) / gridN
            val stepY = (nyMaxT - nyMinT) / gridN

            for (iy in 0 until gridN) {
                val ny = nyMinT + (iy + 0.5f) * stepY
                for (ix in 0 until gridN) {
                    val nx = nxMinT + (ix + 0.5f) * stepX
                    val (bx, by) = mapNormalizedToBuffer(nx, ny, rotDeg, w, h)
                    val yIdx = by * yPlane.rowStride + bx * yPlane.pixelStride
                    val uIdx = (by / 2) * uPlane.rowStride + (bx / 2) * uPlane.pixelStride
                    val vIdx = (by / 2) * vPlane.rowStride + (bx / 2) * vPlane.pixelStride
                    if (yIdx < 0 || uIdx < 0 || vIdx < 0 || yIdx >= yLimit || uIdx >= uLimit || vIdx >= vLimit) continue

                    val yy = (yBuf.get(yIdx).toInt() and 0xFF).toFloat()
                    val uu = (uBuf.get(uIdx).toInt() and 0xFF) - 128f
                    val vv = (vBuf.get(vIdx).toInt() and 0xFF) - 128f

                    val r = (yy + 1.402f * vv).coerceIn(0f, 255f) / 255f
                    val g = (yy - 0.344f * uu - 0.714f * vv).coerceIn(0f, 255f) / 255f
                    val b = (yy + 1.772f * uu).coerceIn(0f, 255f) / 255f

                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    val delta = maxC - minC
                    val sat = if (maxC > 1e-4f) delta / maxC else 0f
                    val hue = when {
                        delta < 1e-4f -> 0f
                        maxC == r -> 60f * (((g - b) / delta) % 6f)
                        maxC == g -> 60f * (((b - r) / delta) + 2f)
                        else -> 60f * (((r - g) / delta) + 4f)
                    }.let { if (it < 0f) it + 360f else it }

                    // تنعيم طيفي مثلثي بين الخانتين المتجاورتين لمنع تغيّر النتيجة بسبب اختلاف توازن البياض بين الكاميرات
                    val pos = (hue / 30f).coerceIn(0f, OutfitSignature.BIN_COUNT.toFloat())
                    val b0 = pos.toInt() % OutfitSignature.BIN_COUNT
                    val b1 = (b0 + 1) % OutfitSignature.BIN_COUNT
                    val frac = (pos - pos.toInt()).coerceIn(0f, 1f)
                    val weight = 0.08f + sat * sat * 0.92f
                    bins[b0] += weight * (1f - frac)
                    bins[b1] += weight * frac

                    satSum += sat
                    valSum += maxC
                    torsoSamples++
                }
            }

            if (torsoSamples == 0) return null
            val binTotal = bins.sum().coerceAtLeast(1e-4f)

            var avgFaceHue = -1f
            var avgFaceSat = -1f
            var avgFaceVal = -1f

            if (includeFace) {
                var faceSinSum = 0f
                var faceCosSum = 0f
                var faceSatSum = 0f
                var faceValSum = 0f
                var faceSamples = 0
                val nxMinH = effectiveHead.left.coerceIn(0.02f, 0.96f)
                val nxMaxH = effectiveHead.right.coerceIn(nxMinH + 0.04f, 0.98f)
                val nyMinH = effectiveHead.top.coerceIn(0.02f, 0.96f)
                val nyMaxH = effectiveHead.bottom.coerceIn(nyMinH + 0.04f, 0.98f)
                val hGrid = 5
                val hStepX = (nxMaxH - nxMinH) / hGrid
                val hStepY = (nyMaxH - nyMinH) / hGrid
                for (iy in 0 until hGrid) {
                    val ny = nyMinH + (iy + 0.5f) * hStepY
                    for (ix in 0 until hGrid) {
                        val nx = nxMinH + (ix + 0.5f) * hStepX
                        val (bx, by) = mapNormalizedToBuffer(nx, ny, rotDeg, w, h)
                        val yIdx = by * yPlane.rowStride + bx * yPlane.pixelStride
                        val uIdx = (by / 2) * uPlane.rowStride + (bx / 2) * uPlane.pixelStride
                        val vIdx = (by / 2) * vPlane.rowStride + (bx / 2) * vPlane.pixelStride
                        if (yIdx < 0 || uIdx < 0 || vIdx < 0 || yIdx >= yLimit || uIdx >= uLimit || vIdx >= vLimit) continue

                        val yy = (yBuf.get(yIdx).toInt() and 0xFF).toFloat()
                        val uu = (uBuf.get(uIdx).toInt() and 0xFF) - 128f
                        val vv = (vBuf.get(vIdx).toInt() and 0xFF) - 128f

                        val r = (yy + 1.402f * vv).coerceIn(0f, 255f) / 255f
                        val g = (yy - 0.344f * uu - 0.714f * vv).coerceIn(0f, 255f) / 255f
                        val b = (yy + 1.772f * uu).coerceIn(0f, 255f) / 255f

                        val maxC = maxOf(r, g, b)
                        val minC = minOf(r, g, b)
                        val delta = maxC - minC
                        val sat = if (maxC > 1e-4f) delta / maxC else 0f
                        val hue = when {
                            delta < 1e-4f -> 0f
                            maxC == r -> 60f * (((g - b) / delta) % 6f)
                            maxC == g -> 60f * (((b - r) / delta) + 2f)
                            else -> 60f * (((r - g) / delta) + 4f)
                        }.let { if (it < 0f) it + 360f else it }

                        val rad = Math.toRadians(hue.toDouble())
                        faceCosSum += cos(rad).toFloat()
                        faceSinSum += sin(rad).toFloat()
                        faceSatSum += sat
                        faceValSum += maxC
                        faceSamples++
                    }
                }
                if (faceSamples > 0) {
                    val deg = Math.toDegrees(kotlin.math.atan2(faceSinSum.toDouble(), faceCosSum.toDouble())).toFloat()
                    avgFaceHue = if (deg < 0f) deg + 360f else deg
                    avgFaceSat = (faceSatSum / faceSamples).coerceIn(0f, 1f)
                    avgFaceVal = (faceValSum / faceSamples).coerceIn(0f, 1f)
                }
            }

            OutfitSignature(
                hueBins = bins.map { it / binTotal },
                avgSat = (satSum / torsoSamples).coerceIn(0f, 1f),
                avgVal = (valSum / torsoSamples).coerceIn(0f, 1f),
                faceHue = avgFaceHue,
                faceSat = avgFaceSat,
                faceVal = avgFaceVal
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun mapNormalizedToBuffer(
        nx: Float,
        ny: Float,
        rotDeg: Int,
        bufW: Int,
        bufH: Int
    ): Pair<Int, Int> {
        val (bxNorm, byNorm) = when (((rotDeg % 360) + 360) % 360) {
            90 -> ny to (1f - nx)
            180 -> (1f - nx) to (1f - ny)
            270 -> (1f - ny) to nx
            else -> nx to ny
        }
        val x = (bxNorm * bufW).toInt().coerceIn(0, (bufW - 1).coerceAtLeast(0))
        val y = (byNorm * bufH).toInt().coerceIn(0, (bufH - 1).coerceAtLeast(0))
        return x to y
    }

    /**
     * يستخرج بصمة HSV للوجه والملابس مباشرة من إطار الكاميرا (متوافق مع النداءات السابقة).
     */
    fun extractOutfitSignatureFromYuv(image: ImageProxy): OutfitSignature? {
        return extractFaceAndOutfitSignatureFromYuv(image = image)
    }

    /**
     * يستخرج بصمة التعريف من شاشة التصوير المسبقة قبل بدء الجولة (يدعم خيار الوجه+الملابس أو الملابس فقط).
     */
    fun extractSelfieCaptureSignature(
        image: ImageProxy,
        includeFace: Boolean = true,
        detectedHeadRegion: NormalizedRegion? = null,
        detectedTorsoRegion: NormalizedRegion? = null
    ): OutfitSignature? {
        val fallbackTorso = if (includeFace) {
            NormalizedRegion(0.32f, 0.50f, 0.68f, 0.86f)
        } else {
            NormalizedRegion(0.26f, 0.24f, 0.74f, 0.80f)
        }
        val fallbackHead = NormalizedRegion(0.36f, 0.14f, 0.64f, 0.44f)
        return extractFaceAndOutfitSignatureFromYuv(
            image = image,
            headRegion = detectedHeadRegion ?: fallbackHead,
            torsoRegion = detectedTorsoRegion ?: fallbackTorso,
            sampleStep = 5,
            includeFace = includeFace
        )
    }
}

/**
 * قناة تأكيد الإصابة الفيزيائية داخل الغرفة الحقيقية:
 * - على الهواتف المزودة بفلاش خلفي: فلاش + وميض شاشة + نبضة صوتية.
 * - على الأجهزة اللوحية أو الهواتف بدون مصباح: وميض شاشة بصري قوي بلون اللاعب + نبضة صوتية واضحة في الغرفة + اهتزاز مزدوج.
 */
enum class HitConfirmChannel(val labelAr: String) {
    TORCH_AND_SCREEN_AND_AUDIO("فلاش خلفي + وميض شاشة + صوت"),
    SCREEN_AND_AUDIO_NO_FLASH("وميض شاشة + نبضة صوتية")
}

/**
 * وميض تأكيد الإصابة الفيزيائي: يشغّل فلاش الكاميرا الخلفية عند توفره بأمان (90ms)
 * ويعمل تلقائياً بدون أي أخطاء على الأجهزة التي لا تحتوي مصباحاً.
 */
object HitFlashBeacon {
    fun hasBackFlash(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
            cm.cameraIdList.any { id ->
                val chars = cm.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun detectChannel(context: Context): HitConfirmChannel {
        return if (hasBackFlash(context)) {
            HitConfirmChannel.TORCH_AND_SCREEN_AND_AUDIO
        } else {
            HitConfirmChannel.SCREEN_AND_AUDIO_NO_FLASH
        }
    }

    fun pulse(context: Context, scope: CoroutineScope) {
        if (!hasBackFlash(context)) return
        scope.launch(Dispatchers.IO) {
            try {
                val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return@launch
                val backId = cm.cameraIdList.firstOrNull { id ->
                    val chars = cm.getCameraCharacteristics(id)
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                        chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } ?: return@launch
                cm.setTorchMode(backId, true)
                delay(90L)
                cm.setTorchMode(backId, false)
            } catch (_: Throwable) {
            }
        }
    }
}

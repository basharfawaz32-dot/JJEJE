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
 * بصمة هجينة للاعب:
 * - الإصدار v2: نطاقان لونيان للجزء العلوي والسفلي من الملابس (مركز مرجّح لتجنب الخلفية)
 *   + نسبة الألوان المحايدة + تباين الإضاءة + بصمة الوجه/الرأس الاختيارية (تُحذف تماماً في وضع الملابس فقط).
 * - متوافق رجعياً مع الإصدار v1 (3 أو 6 أجزاء).
 */
data class OutfitSignature(
    val hueBins: List<Float>,
    val avgSat: Float,
    val avgVal: Float,
    val faceHue: Float = -1f,
    val faceSat: Float = -1f,
    val faceVal: Float = -1f,
    val upperHueBins: List<Float> = emptyList(),
    val upperSat: Float = -1f,
    val upperVal: Float = -1f,
    val lowerHueBins: List<Float> = emptyList(),
    val lowerSat: Float = -1f,
    val lowerVal: Float = -1f,
    val neutralRatio: Float = -1f,
    val valContrast: Float = -1f
) {
    val hasFaceZone: Boolean get() = faceVal >= 0f && faceSat >= 0f && faceHue >= 0f
    val hasMultiBand: Boolean
        get() = upperHueBins.size == BIN_COUNT &&
            lowerHueBins.size == BIN_COUNT &&
            upperSat >= 0f && upperVal >= 0f &&
            lowerSat >= 0f && lowerVal >= 0f &&
            neutralRatio >= 0f && valContrast >= 0f

    fun withoutFace(): OutfitSignature = copy(faceHue = -1f, faceSat = -1f, faceVal = -1f)

    fun toCompactString(): String {
        val loc = java.util.Locale.US
        if (hasMultiBand) {
            val uBins = upperHueBins.joinToString(",") { String.format(loc, "%.3f", it) }
            val lBins = lowerHueBins.joinToString(",") { String.format(loc, "%.3f", it) }
            val base = buildString {
                append("v2|")
                append(uBins).append('|')
                append(String.format(loc, "%.3f", upperSat)).append('|')
                append(String.format(loc, "%.3f", upperVal)).append('|')
                append(lBins).append('|')
                append(String.format(loc, "%.3f", lowerSat)).append('|')
                append(String.format(loc, "%.3f", lowerVal)).append('|')
                append(String.format(loc, "%.3f", neutralRatio)).append('|')
                append(String.format(loc, "%.3f", valContrast))
            }
            return if (hasFaceZone) {
                "$base|${String.format(loc, "%.1f", faceHue)}|${String.format(loc, "%.3f", faceSat)}|${String.format(loc, "%.3f", faceVal)}"
            } else {
                base
            }
        }
        val bins = hueBins.joinToString(",") { String.format(loc, "%.3f", it) }
        val base = "$bins|${String.format(loc, "%.3f", avgSat)}|${String.format(loc, "%.3f", avgVal)}"
        return if (hasFaceZone) {
            "$base|${String.format(loc, "%.1f", faceHue)}|${String.format(loc, "%.3f", faceSat)}|${String.format(loc, "%.3f", faceVal)}"
        } else {
            base
        }
    }

    companion object {
        const val BIN_COUNT = 12

        fun fromCompactString(raw: String): OutfitSignature? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            return try {
                val parts = trimmed.split("|")
                if (parts.firstOrNull() == "v2") {
                    if (parts.size != 9 && parts.size != 12) return null
                    val uBins = parts[1].split(",").map { it.toFloat() }
                    val lBins = parts[4].split(",").map { it.toFloat() }
                    if (uBins.size != BIN_COUNT || lBins.size != BIN_COUNT) return null
                    val uSat = parts[2].toFloat().coerceIn(0f, 1f)
                    val uVal = parts[3].toFloat().coerceIn(0f, 1f)
                    val lSat = parts[5].toFloat().coerceIn(0f, 1f)
                    val lVal = parts[6].toFloat().coerceIn(0f, 1f)
                    val nRatio = parts[7].toFloat().coerceIn(0f, 1f)
                    val vContrast = parts[8].toFloat().coerceIn(0f, 1f)
                    val mergedBins = List(BIN_COUNT) { idx -> (uBins[idx] + lBins[idx]) * 0.5f }
                    val hasFace = parts.size == 12
                    return OutfitSignature(
                        hueBins = mergedBins,
                        avgSat = ((uSat + lSat) * 0.5f).coerceIn(0f, 1f),
                        avgVal = ((uVal + lVal) * 0.5f).coerceIn(0f, 1f),
                        faceHue = if (hasFace) parts[9].toFloat().coerceIn(0f, 360f) else -1f,
                        faceSat = if (hasFace) parts[10].toFloat().coerceIn(0f, 1f) else -1f,
                        faceVal = if (hasFace) parts[11].toFloat().coerceIn(0f, 1f) else -1f,
                        upperHueBins = uBins,
                        upperSat = uSat,
                        upperVal = uVal,
                        lowerHueBins = lBins,
                        lowerSat = lSat,
                        lowerVal = lVal,
                        neutralRatio = nRatio,
                        valContrast = vContrast
                    )
                }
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

    const val MIN_OUTFIT_MATCH_THRESHOLD = 0.70f
    const val MIN_FULL_MATCH_THRESHOLD = 0.70f
    const val MIN_DISAMBIGUATION_MARGIN = 0.08f
    const val MIN_HEADING_TIEBREAK_DIFF = 0.35f
    const val MIN_HEADING_TIEBREAK_SCORE = 0.75f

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

    private fun computeColorBandSimilarity(
        binsA: List<Float>,
        satA: Float,
        valA: Float,
        binsB: List<Float>,
        satB: Float,
        valB: Float
    ): Float {
        if (binsA.size != binsB.size || binsA.isEmpty()) return 0f
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in binsA.indices) {
            val va = binsA[i]
            val vb = binsB[i]
            dot += va * vb
            magA += va * va
            magB += vb * vb
        }
        val histSim = if (magA > 1e-5f && magB > 1e-5f) {
            (dot / (sqrt(magA) * sqrt(magB))).coerceIn(0f, 1f)
        } else 0f

        val satSim = (1f - abs(satA - satB) * 1.85f).coerceIn(0f, 1f)
        val valSim = (1f - abs(valA - valB) * 1.65f).coerceIn(0f, 1f)

        // تمييز الملابس المحايدة (أسود/أبيض/رمادي) عن الملابس الملونة بدقة صارمة لمنع قفل المارة
        val aNeutral = satA < 0.22f
        val bNeutral = satB < 0.22f
        return when {
            aNeutral && bNeutral -> {
                val strictValSim = (1f - abs(valA - valB) * 2.15f).coerceIn(0f, 1f)
                (strictValSim * 0.84f + satSim * 0.16f).coerceIn(0f, 1f)
            }
            aNeutral != bNeutral -> {
                ((histSim * 0.20f + satSim * 0.55f + valSim * 0.25f) * 0.45f).coerceIn(0f, 0.48f)
            }
            else -> {
                (histSim * 0.66f + satSim * 0.18f + valSim * 0.16f).coerceIn(0f, 1f)
            }
        }
    }

    /**
     * حساب تشابه بصمة لون ملابس شخصين (نطاقان علوي وسفلي عند توفر v2) وبصمة الوجه/الرأس (عند توفرها لدى الطرفين).
     */
    fun computeOutfitSimilarity(
        a: OutfitSignature,
        b: OutfitSignature,
        includeFace: Boolean = true
    ): Float {
        if (a.hueBins.size != b.hueBins.size || a.hueBins.isEmpty()) return 0f

        val overallSim = computeColorBandSimilarity(
            binsA = a.hueBins, satA = a.avgSat, valA = a.avgVal,
            binsB = b.hueBins, satB = b.avgSat, valB = b.avgVal
        )

        val outfitSim = if (a.hasMultiBand && b.hasMultiBand) {
            val upperSim = computeColorBandSimilarity(
                binsA = a.upperHueBins, satA = a.upperSat, valA = a.upperVal,
                binsB = b.upperHueBins, satB = b.upperSat, valB = b.upperVal
            )
            val lowerSim = computeColorBandSimilarity(
                binsA = a.lowerHueBins, satA = a.lowerSat, valA = a.lowerVal,
                binsB = b.lowerHueBins, satB = b.lowerSat, valB = b.lowerVal
            )
            val neutralRatioSim = (1f - abs(a.neutralRatio - b.neutralRatio) * 1.60f).coerceIn(0f, 1f)
            val contrastSim = (1f - abs(a.valContrast - b.valContrast) * 2.20f).coerceIn(0f, 1f)
            val blended = upperSim * 0.34f + lowerSim * 0.34f + overallSim * 0.16f +
                neutralRatioSim * 0.10f + contrastSim * 0.06f
            // إذا اختلف الجزء العلوي أو السفلي بشدة -> عقوبة قوية لمنع تطابق الملابس المتشابهة جزئياً
            if (minOf(upperSim, lowerSim) < 0.42f) {
                (blended * 0.78f).coerceIn(0f, 1f)
            } else {
                blended.coerceIn(0f, 1f)
            }
        } else {
            overallSim
        }

        if (includeFace && a.hasFaceZone && b.hasFaceZone) {
            val fValSim = (1f - abs(a.faceVal - b.faceVal) * 1.55f).coerceIn(0f, 1f)
            val fSatSim = (1f - abs(a.faceSat - b.faceSat) * 1.55f).coerceIn(0f, 1f)
            val rawHueDiff = abs(a.faceHue - b.faceHue)
            val hueDist = minOf(rawHueDiff, 360f - rawHueDiff) / 180f
            val fHueSim = (1f - hueDist * 1.8f).coerceIn(0f, 1f)
            val faceSim = (fValSim * 0.45f + fSatSim * 0.25f + fHueSim * 0.30f).coerceIn(0f, 1f)
            val combined = (outfitSim * 0.72f + faceSim * 0.28f).coerceIn(0f, 1f)
            return if (faceSim < 0.42f) (combined * 0.80f).coerceIn(0f, 1f) else combined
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

    private data class ScoredCandidate(
        val player: PlayerState,
        val baseOutfitScore: Float,
        val fullScore: Float,
        val bearingScore: Float
    )

    /**
     * محرك المطابقة الصارم ومانع قفل المارة:
     * - يرفض أي شخص لا تتطابق ملابسه مع أحد اللاعبين المسجّلين فوق العتبة الصارمة (حتى لو كان هناك خصم واحد فقط!).
     * - يرفض الحالات الغامضة عند تقارب لاعبين اثنين في نفس الزي بدون فرق واضح في اتجاه البوصلة.
     */
    fun matchSpectrumAndBearing(
        liveTorsoSignature: OutfitSignature?,
        myHeadingDeg: Float,
        candidates: List<PlayerState>
    ): SpectrumMatchResult? {
        if (candidates.isEmpty() || liveTorsoSignature == null) return null

        val passing = mutableListOf<ScoredCandidate>()
        for (p in candidates) {
            val stored = OutfitSignature.fromCompactString(p.outfitSigCompact) ?: continue
            val baseOutfit = computeOutfitSimilarity(liveTorsoSignature, stored, includeFace = false)
            if (baseOutfit < MIN_OUTFIT_MATCH_THRESHOLD) continue

            val fullScore = computeOutfitSimilarity(liveTorsoSignature, stored, includeFace = true)
            if (fullScore < MIN_FULL_MATCH_THRESHOLD) continue

            val bearing = computeOppositeHeadingScore(myHeadingDeg, p.headingDeg)
            passing.add(ScoredCandidate(p, baseOutfit, fullScore, bearing))
        }

        if (passing.isEmpty()) return null
        if (passing.size == 1) {
            val only = passing.first()
            return SpectrumMatchResult(
                targetPlayerId = only.player.id,
                slotNumber = only.player.slotNumber,
                confidence = only.fullScore.coerceIn(0f, 1f),
                isFromBearingTieBreak = false
            )
        }

        val sortedByVisual = passing.sortedByDescending { it.fullScore }
        val top1 = sortedByVisual[0]
        val top2 = sortedByVisual[1]
        if ((top1.fullScore - top2.fullScore) >= MIN_DISAMBIGUATION_MARGIN) {
            return SpectrumMatchResult(
                targetPlayerId = top1.player.id,
                slotNumber = top1.player.slotNumber,
                confidence = top1.fullScore.coerceIn(0f, 1f),
                isFromBearingTieBreak = false
            )
        }

        // إذا كان هناك تطابق لوني شبه كامل بين لاعبين، نلجأ للبوصلة فقط عند وجود فرق اتجاه حاسم وواضح جداً
        val tiedGroup = passing.filter { (top1.fullScore - it.fullScore) < MIN_DISAMBIGUATION_MARGIN }
        val sortedByBearing = tiedGroup.sortedByDescending { it.bearingScore }
        val b1 = sortedByBearing[0]
        val b2 = sortedByBearing[1]
        if (b1.bearingScore >= MIN_HEADING_TIEBREAK_SCORE &&
            (b1.bearingScore - b2.bearingScore) >= MIN_HEADING_TIEBREAK_DIFF
        ) {
            return SpectrumMatchResult(
                targetPlayerId = b1.player.id,
                slotNumber = b1.player.slotNumber,
                confidence = (b1.fullScore * 0.85f + b1.bearingScore * 0.15f).coerceIn(0f, 1f),
                isFromBearingTieBreak = true
            )
        }

        // غامض (شخصان بنفس الملابس والاتجاه): نرفض التخمين العشوائي لحماية دقة النتيجة
        return null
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
     * يستخرج بصمة هجينة v2 (نطاق علوي + نطاق سفلي للملابس بترجيح مركزي لتجنب الخلفية
     * + نسبة الألوان المحايدة + تباين الإضاءة + الوجه/الرأس اختيارياً).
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

            val upperBins = FloatArray(OutfitSignature.BIN_COUNT)
            val lowerBins = FloatArray(OutfitSignature.BIN_COUNT)
            var upperSatSum = 0f
            var upperValSum = 0f
            var upperWeightSum = 0f
            var lowerSatSum = 0f
            var lowerValSum = 0f
            var lowerWeightSum = 0f
            var neutralWeightSum = 0f
            var totalWeightSum = 0f
            var valSqSum = 0f
            var valMeanSum = 0f

            val nxMinT = effectiveTorso.left.coerceIn(0.02f, 0.96f)
            val nxMaxT = effectiveTorso.right.coerceIn(nxMinT + 0.04f, 0.98f)
            val nyMinT = effectiveTorso.top.coerceIn(0.02f, 0.96f)
            val nyMaxT = effectiveTorso.bottom.coerceIn(nyMinT + 0.04f, 0.98f)

            val gridN = if (sampleStep >= 8) 8 else 12
            val stepX = (nxMaxT - nxMinT) / gridN
            val stepY = (nyMaxT - nyMinT) / gridN
            val midY = (nyMinT + nyMaxT) * 0.5f

            for (iy in 0 until gridN) {
                val ny = nyMinT + (iy + 0.5f) * stepY
                val normYRel = ((iy + 0.5f) / gridN) - 0.5f
                val isUpper = ny < midY
                for (ix in 0 until gridN) {
                    val nx = nxMinT + (ix + 0.5f) * stepX
                    val normXRel = ((ix + 0.5f) / gridN) - 0.5f
                    // ترجيح مركزي ناعم (المنتصف 1.0، الأطراف 0.35) لتجاهل الجدران والذراعين خلف القميص
                    val dist2 = normXRel * normXRel + normYRel * normYRel
                    val spatialWeight = (1.0f - dist2 * 1.4f).coerceIn(0.30f, 1.0f)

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

                    val pos = (hue / 30f).coerceIn(0f, OutfitSignature.BIN_COUNT.toFloat())
                    val b0 = pos.toInt() % OutfitSignature.BIN_COUNT
                    val b1 = (b0 + 1) % OutfitSignature.BIN_COUNT
                    val frac = (pos - pos.toInt()).coerceIn(0f, 1f)
                    // تقليل ضجيج اللون في البكسلات الداكنة جداً أو المحايدة
                    val chromaticWeight = if (maxC < 0.14f) 0.04f else (0.06f + sat * sat * 0.94f)
                    val binW = spatialWeight * chromaticWeight

                    if (isUpper) {
                        upperBins[b0] += binW * (1f - frac)
                        upperBins[b1] += binW * frac
                        upperSatSum += sat * spatialWeight
                        upperValSum += maxC * spatialWeight
                        upperWeightSum += spatialWeight
                    } else {
                        lowerBins[b0] += binW * (1f - frac)
                        lowerBins[b1] += binW * frac
                        lowerSatSum += sat * spatialWeight
                        lowerValSum += maxC * spatialWeight
                        lowerWeightSum += spatialWeight
                    }

                    if (sat < 0.22f) neutralWeightSum += spatialWeight
                    valMeanSum += maxC * spatialWeight
                    valSqSum += maxC * maxC * spatialWeight
                    totalWeightSum += spatialWeight
                }
            }

            if (totalWeightSum <= 1e-4f || upperWeightSum <= 1e-4f || lowerWeightSum <= 1e-4f) return null

            val uBinTotal = upperBins.sum().coerceAtLeast(1e-4f)
            val lBinTotal = lowerBins.sum().coerceAtLeast(1e-4f)
            val normUpper = upperBins.map { it / uBinTotal }
            val normLower = lowerBins.map { it / lBinTotal }
            val mergedBins = List(OutfitSignature.BIN_COUNT) { idx -> (normUpper[idx] + normLower[idx]) * 0.5f }

            val uSat = (upperSatSum / upperWeightSum).coerceIn(0f, 1f)
            val uVal = (upperValSum / upperWeightSum).coerceIn(0f, 1f)
            val lSat = (lowerSatSum / lowerWeightSum).coerceIn(0f, 1f)
            val lVal = (lowerValSum / lowerWeightSum).coerceIn(0f, 1f)
            val meanVal = valMeanSum / totalWeightSum
            val variance = ((valSqSum / totalWeightSum) - meanVal * meanVal).coerceAtLeast(0f)
            val valContrast = sqrt(variance).coerceIn(0f, 1f)
            val neutralRatio = (neutralWeightSum / totalWeightSum).coerceIn(0f, 1f)

            var avgFaceHue = -1f
            var avgFaceSat = -1f
            var avgFaceVal = -1f

            if (includeFace) {
                var faceSinSum = 0f
                var faceCosSum = 0f
                var faceSatSum = 0f
                var faceValSum = 0f
                var faceWeightSum = 0f
                val nxMinH = effectiveHead.left.coerceIn(0.02f, 0.96f)
                val nxMaxH = effectiveHead.right.coerceIn(nxMinH + 0.04f, 0.98f)
                val nyMinH = effectiveHead.top.coerceIn(0.02f, 0.96f)
                val nyMaxH = effectiveHead.bottom.coerceIn(nyMinH + 0.04f, 0.98f)
                val hGrid = 5
                val hStepX = (nxMaxH - nxMinH) / hGrid
                val hStepY = (nyMaxH - nyMinH) / hGrid
                for (iy in 0 until hGrid) {
                    val ny = nyMinH + (iy + 0.5f) * hStepY
                    val relY = ((iy + 0.5f) / hGrid) - 0.5f
                    for (ix in 0 until hGrid) {
                        val nx = nxMinH + (ix + 0.5f) * hStepX
                        val relX = ((ix + 0.5f) / hGrid) - 0.5f
                        val fw = (1.0f - (relX * relX + relY * relY) * 1.8f).coerceIn(0.25f, 1.0f)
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
                        faceCosSum += cos(rad).toFloat() * fw
                        faceSinSum += sin(rad).toFloat() * fw
                        faceSatSum += sat * fw
                        faceValSum += maxC * fw
                        faceWeightSum += fw
                    }
                }
                if (faceWeightSum > 1e-4f) {
                    val deg = Math.toDegrees(kotlin.math.atan2(faceSinSum.toDouble(), faceCosSum.toDouble())).toFloat()
                    avgFaceHue = if (deg < 0f) deg + 360f else deg
                    avgFaceSat = (faceSatSum / faceWeightSum).coerceIn(0f, 1f)
                    avgFaceVal = (faceValSum / faceWeightSum).coerceIn(0f, 1f)
                }
            }

            OutfitSignature(
                hueBins = mergedBins,
                avgSat = ((uSat + lSat) * 0.5f).coerceIn(0f, 1f),
                avgVal = ((uVal + lVal) * 0.5f).coerceIn(0f, 1f),
                faceHue = avgFaceHue,
                faceSat = avgFaceSat,
                faceVal = avgFaceVal,
                upperHueBins = normUpper,
                upperSat = uSat,
                upperVal = uVal,
                lowerHueBins = normLower,
                lowerSat = lSat,
                lowerVal = lVal,
                neutralRatio = neutralRatio,
                valContrast = valContrast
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

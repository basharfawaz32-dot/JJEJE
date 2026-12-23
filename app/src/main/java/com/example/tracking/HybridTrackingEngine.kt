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
 * بصمة لون ملابس اللاعب (مُضغوطة لـ 12 خانة HSV + تشبع + إضاءة ≈ 55 بايت فقط للشبكة المحلية).
 */
data class OutfitSignature(
    val hueBins: List<Float>,
    val avgSat: Float,
    val avgVal: Float
) {
    fun toCompactString(): String {
        val bins = hueBins.joinToString(",") { String.format(java.util.Locale.US, "%.3f", it) }
        return "$bins|${String.format(java.util.Locale.US, "%.3f", avgSat)}|${String.format(java.util.Locale.US, "%.3f", avgVal)}"
    }

    companion object {
        const val BIN_COUNT = 12

        fun fromCompactString(raw: String): OutfitSignature? {
            if (raw.isBlank()) return null
            return try {
                val parts = raw.split("|")
                if (parts.size != 3) return null
                val bins = parts[0].split(",").map { it.toFloat() }
                if (bins.size != BIN_COUNT) return null
                OutfitSignature(
                    hueBins = bins,
                    avgSat = parts[1].toFloat().coerceIn(0f, 1f),
                    avgVal = parts[2].toFloat().coerceIn(0f, 1f)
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
     * حساب تشابه بصمة لون ملابس شخصين (Cosine Similarity + فرق التشبع والإضاءة).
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

        val satSim = (1f - abs(a.avgSat - b.avgSat)).coerceIn(0f, 1f)
        val valSim = (1f - abs(a.avgVal - b.avgVal)).coerceIn(0f, 1f)

        // إذا كانت الملابس محايدة (أبيض/أسود/رمادي بتشبع منخفض) نعتمد أساساً على درجة الإضاءة لتمييز الأسود عن الأبيض بدقة
        val lowSatMode = (a.avgSat < 0.22f && b.avgSat < 0.22f)
        return if (lowSatMode) {
            (valSim * 0.90f + satSim * 0.10f).coerceIn(0f, 1f)
        } else {
            (histSim * 0.64f + satSim * 0.18f + valSim * 0.18f).coerceIn(0f, 1f)
        }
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
     * الابتكار الهجين للأجهزة غير الداعمة لـ ARCore:
     * يدمج بصمة طيف الملابس (65%) مع زاوية البوصلة النسبية للخصم (35%) لتمييز اللاعب 1، 2، 3، 4.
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

        candidates.forEach { p ->
            val stored = OutfitSignature.fromCompactString(p.outfitSigCompact)
            val outfitScore = if (liveTorsoSignature != null && stored != null) {
                computeOutfitSimilarity(liveTorsoSignature, stored)
            } else 0.5f

            val bearingScore = computeOppositeHeadingScore(myHeadingDeg, p.headingDeg)
            val totalScore = if (liveTorsoSignature != null && stored != null) {
                outfitScore * 0.65f + bearingScore * 0.35f
            } else {
                bearingScore
            }
            if (totalScore > bestScore) {
                bestUsedTieBreak = (stored == null || outfitScore < 0.72f)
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

    /**
     * يستخرج بصمة HSV للملابس (12 خانة لونية) من منتصف إطار الكاميرا مباشرة.
     */
    fun extractOutfitSignatureFromYuv(image: ImageProxy): OutfitSignature? {
        return try {
            val yPlane = image.planes[0]
            val uPlane = image.planes.getOrNull(1) ?: return null
            val vPlane = image.planes.getOrNull(2) ?: return null
            val w = image.width
            val h = image.height
            if (w < 24 || h < 24) return null

            val yBuf = yPlane.buffer
            val uBuf = uPlane.buffer
            val vBuf = vPlane.buffer

            val bins = FloatArray(OutfitSignature.BIN_COUNT)
            var satSum = 0f
            var valSum = 0f
            var samples = 0

            val startX = (w * 0.38f).toInt()
            val endX = (w * 0.62f).toInt()
            val startY = (h * 0.36f).toInt()
            val endY = (h * 0.64f).toInt()

            for (y in startY until endY step 4) {
                for (x in startX until endX step 4) {
                    val yIdx = y * yPlane.rowStride + x * yPlane.pixelStride
                    val uIdx = (y / 2) * uPlane.rowStride + (x / 2) * uPlane.pixelStride
                    val vIdx = (y / 2) * vPlane.rowStride + (x / 2) * vPlane.pixelStride
                    if (yIdx >= yBuf.limit() || uIdx >= uBuf.limit() || vIdx >= vBuf.limit()) continue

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

                    val binIdx = ((hue / 30f).toInt()).coerceIn(0, OutfitSignature.BIN_COUNT - 1)
                    bins[binIdx] += (0.25f + sat * 0.75f)
                    satSum += sat
                    valSum += maxC
                    samples++
                }
            }

            if (samples == 0) return null
            val binTotal = bins.sum().coerceAtLeast(1e-4f)
            OutfitSignature(
                hueBins = bins.map { it / binTotal },
                avgSat = (satSum / samples).coerceIn(0f, 1f),
                avgVal = (valSum / samples).coerceIn(0f, 1f)
            )
        } catch (_: Throwable) {
            null
        }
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

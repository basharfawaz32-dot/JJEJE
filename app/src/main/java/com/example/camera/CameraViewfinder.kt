package com.example.camera

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.PersonSightResult
import com.example.data.ReticleTargetStatus
import com.example.data.Team
import com.example.tracking.HybridTrackingEngine
import com.example.ui.components.RETICLE_CENTER_X
import com.example.ui.components.RETICLE_CENTER_Y
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.VoidBg
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * عارض كاميرا CameraX مباشر (بدون ARCore وبدون سحابة).
 * - في طور اللعب الجماعي (enablePersonDetection = true): يشغل كاشف وضعيات الإنسان المحلي
 *   (ML Kit Pose Detection أوفلاين بالكامل) للتصويب على الأشخاص الحقيقيين في نفس الغرفة،
 *   مع كشف الحواجز المادية (كنبة/جدار/طاولة/وسادة/يد) التي تحجب خط الرؤية فتمنع الإصابة.
 * - في طور اللعب الفردي: يعرض الغرفة الحقيقية بدقة عالية كخلفية حية للدرونات ثلاثية الأبعاد.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun ArenaViewfinder(
    cameraEnabled: Boolean,
    modifier: Modifier = Modifier,
    enablePersonDetection: Boolean = false,
    lowPowerMode: Boolean = false,
    onColorTeamDetected: (Team?) -> Unit = {},
    onPersonSightUpdated: (PersonSightResult) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraFailed by remember { mutableStateOf(false) }
    var viewAspect by remember { mutableFloatStateOf(16f / 10f) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(cameraEnabled) {
        if (cameraEnabled && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (cameraEnabled && hasCameraPermission && !cameraFailed) {
        val previewView = remember {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        }
        val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
        val isAnalyzing = remember { AtomicBoolean(false) }
        val poseDetector = remember(enablePersonDetection) {
            if (enablePersonDetection) {
                val opts = PoseDetectorOptions.Builder()
                    .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                    .build()
                PoseDetection.getClient(opts)
            } else null
        }

        DisposableEffect(lifecycleOwner, previewView, enablePersonDetection, lowPowerMode) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            var providerRef: ProcessCameraProvider? = null
            cameraProviderFuture.addListener({
                try {
                    val provider = cameraProviderFuture.get()
                    providerRef = provider
                    val previewBuilder = Preview.Builder()
                    if (lowPowerMode) {
                        previewBuilder.setResolutionSelector(
                            ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(640, 480),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                        )
                    }
                    val preview = previewBuilder.build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val useCases = mutableListOf<androidx.camera.core.UseCase>(preview)

                    if (enablePersonDetection && poseDetector != null) {
                        val minAnalyzeIntervalMs = if (lowPowerMode) 240L else 70L
                        val targetAnalysisSize = if (lowPowerMode) Size(320, 240) else Size(480, 360)
                        val analysisResSelector = ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    targetAnalysisSize,
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()
                        var lastAnalyzeMs = 0L
                        val analyzer = ImageAnalysis.Builder()
                            .setResolutionSelector(analysisResSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build().apply {
                                setAnalyzer(analyzerExecutor) { imageProxy ->
                                    val nowMs = System.currentTimeMillis()
                                    val mediaImage = imageProxy.image
                                    if (mediaImage == null ||
                                        (nowMs - lastAnalyzeMs) < minAnalyzeIntervalMs ||
                                        !isAnalyzing.compareAndSet(false, true)
                                    ) {
                                        imageProxy.close()
                                        return@setAnalyzer
                                    }
                                    lastAnalyzeMs = nowMs
                                    val rotDeg = imageProxy.imageInfo.rotationDegrees
                                    val frameW = if (rotDeg == 90 || rotDeg == 270) imageProxy.height else imageProxy.width
                                    val frameH = if (rotDeg == 90 || rotDeg == 270) imageProxy.width else imageProxy.height
                                    val teamColor = analyzeCenterBeaconColor(imageProxy)
                                    val centerFlatBlocked = isCenterPatchUniformObstruction(imageProxy)
                                    val inputImage = InputImage.fromMediaImage(mediaImage, rotDeg)

                                    poseDetector.process(inputImage)
                                        .addOnSuccessListener { pose ->
                                            val regions = computePoseFrameRegions(pose, frameW, frameH)
                                            val liveSig = if (regions != null) {
                                                HybridTrackingEngine.extractFaceAndOutfitSignatureFromYuv(
                                                    image = imageProxy,
                                                    headRegion = regions.first,
                                                    torsoRegion = regions.second,
                                                    sampleStep = if (lowPowerMode) 8 else 6
                                                )?.toCompactString().orEmpty()
                                            } else ""

                                            val result = evaluatePoseAgainstReticle(
                                                pose = pose,
                                                frameWidth = frameW,
                                                frameHeight = frameH,
                                                viewAspect = viewAspect,
                                                centerUniformBlocked = centerFlatBlocked,
                                                detectedTeamColor = teamColor,
                                                liveOutfitSigCompact = liveSig
                                            )
                                            onColorTeamDetected(teamColor)
                                            onPersonSightUpdated(result)
                                        }
                                        .addOnFailureListener {
                                            onPersonSightUpdated(
                                                PersonSightResult(
                                                    detectedTeamColor = teamColor
                                                )
                                            )
                                        }
                                        .addOnCompleteListener {
                                            isAnalyzing.set(false)
                                            imageProxy.close()
                                        }
                                }
                            }
                        useCases.add(analyzer)
                    }

                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }
                    if (selector == null) {
                        cameraFailed = true
                    } else {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, *useCases.toTypedArray())
                    }
                } catch (_: Throwable) {
                    cameraFailed = true
                }
            }, ContextCompat.getMainExecutor(context))

            onDispose {
                try {
                    providerRef?.unbindAll()
                } catch (_: Throwable) {
                }
                try {
                    poseDetector?.close()
                } catch (_: Throwable) {
                }
                analyzerExecutor.shutdown()
                onColorTeamDetected(null)
                onPersonSightUpdated(PersonSightResult())
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .onSizeChanged { sz ->
                    if (sz.width > 0 && sz.height > 0) {
                        viewAspect = sz.width.toFloat() / sz.height.toFloat()
                    }
                }
        ) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            // تظليل زوايا خفيف جداً لإبقاء الغرفة الحقيقية واضحة وحادة
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, VoidBg.copy(alpha = 0.34f))
                        )
                    )
            )
        }
    } else {
        CyberArenaBackdrop(modifier = modifier)
    }
}

/**
 * خوارزمية التصويب الحقيقية على الإنسان + كشف الحجب خلف الحواجز (قابلة للاختبار آلياً على JVM).
 */
data class LandmarkSample(val xNorm: Float, val yNorm: Float, val likelihood: Float)

fun evaluateLandmarkSamplesAgainstReticle(
    nose: LandmarkSample?,
    leftShoulder: LandmarkSample?,
    rightShoulder: LandmarkSample?,
    leftHip: LandmarkSample?,
    rightHip: LandmarkSample?,
    centerUniformBlocked: Boolean,
    detectedTeamColor: Team?
): PersonSightResult {
    val headVis = nose?.likelihood ?: 0f
    val shoulderVis = listOfNotNull(leftShoulder?.likelihood, rightShoulder?.likelihood).averageOrZero()
    val hipVis = listOfNotNull(leftHip?.likelihood, rightHip?.likelihood).averageOrZero()

    val validUpperPoints = listOfNotNull(
        nose?.takeIf { it.likelihood >= 0.40f },
        leftShoulder?.takeIf { it.likelihood >= 0.40f },
        rightShoulder?.takeIf { it.likelihood >= 0.40f },
        leftHip?.takeIf { it.likelihood >= 0.40f },
        rightHip?.takeIf { it.likelihood >= 0.40f }
    )

    if (validUpperPoints.isEmpty()) {
        return PersonSightResult(
            status = ReticleTargetStatus.NO_TARGET,
            detectedTeamColor = detectedTeamColor
        )
    }

    val shoulderXs = listOfNotNull(leftShoulder?.xNorm, rightShoulder?.xNorm)
    val shoulderWidth = if (shoulderXs.size == 2) abs(shoulderXs[1] - shoulderXs[0]).coerceAtLeast(0.08f) else 0.14f
    val minX = (validUpperPoints.minOf { it.xNorm } - shoulderWidth * 0.32f).coerceIn(0f, 1f)
    val maxX = (validUpperPoints.maxOf { it.xNorm } + shoulderWidth * 0.32f).coerceIn(0f, 1f)

    val headTopY = ((nose?.yNorm ?: validUpperPoints.minOf { it.yNorm }) - shoulderWidth * 0.55f).coerceIn(0f, 1f)
    val shoulderY = listOfNotNull(leftShoulder?.yNorm, rightShoulder?.yNorm).averageOrNull()
        ?: (headTopY + shoulderWidth * 0.85f).coerceIn(0f, 1f)
    val bodyBottomY = (
        listOfNotNull(leftHip?.yNorm, rightHip?.yNorm).maxOrNull()
            ?: (shoulderY + shoulderWidth * 1.45f)
        ).coerceIn(shoulderY, 1f)

    val rx = RETICLE_CENTER_X
    val ry = RETICLE_CENTER_Y

    val padX = (shoulderWidth * 0.25f).coerceIn(0.03f, 0.08f)
    val inHorizontalRange = rx in (minX - padX)..(maxX + padX)
    val inHeadZone = inHorizontalRange && ry in (headTopY - 0.04f)..(shoulderY - 0.01f)
    val inTorsoZone = inHorizontalRange && ry in (shoulderY - 0.03f)..(bodyBottomY + 0.05f)

    // إذا كان هناك جسم مسطح/حاجز قريب جداً يغطي مركز الكاميرا أثناء وجود الشخص في المشهد -> محجوب بحاجز!
    if (centerUniformBlocked && (inHeadZone || inTorsoZone || headVis >= 0.45f)) {
        return PersonSightResult(
            status = ReticleTargetStatus.BLOCKED_COVER,
            boxLeftNorm = minX,
            boxTopNorm = headTopY,
            boxRightNorm = maxX,
            boxBottomNorm = bodyBottomY,
            hasBox = true,
            visibilityScore = shoulderVis,
            detectedTeamColor = detectedTeamColor
        )
    }

    // إصابة رأس مباشرة عندما يكون الرأس واضحاً غير محجوب
    if (inHeadZone) {
        return if (headVis >= 0.58f) {
            PersonSightResult(
                status = ReticleTargetStatus.HEAD_LOCKED,
                boxLeftNorm = minX,
                boxTopNorm = headTopY,
                boxRightNorm = maxX,
                boxBottomNorm = bodyBottomY,
                hasBox = true,
                isHeadshot = true,
                visibilityScore = headVis,
                detectedTeamColor = detectedTeamColor
            )
        } else {
            PersonSightResult(
                status = ReticleTargetStatus.BLOCKED_COVER,
                boxLeftNorm = minX,
                boxTopNorm = headTopY,
                boxRightNorm = maxX,
                boxBottomNorm = bodyBottomY,
                hasBox = true,
                visibilityScore = headVis,
                detectedTeamColor = detectedTeamColor
            )
        }
    }

    // إصابة الجسد: يتطلب وضوح الكتفين/الجذع؛ إذا اختفى الجذع خلف كنبة/طاولة/حاجز تُمنع الإصابة!
    if (inTorsoZone) {
        val torsoClear = shoulderVis >= 0.54f && (hipVis >= 0.35f || ry <= shoulderY + shoulderWidth * 0.95f)
        return if (torsoClear) {
            PersonSightResult(
                status = ReticleTargetStatus.BODY_LOCKED,
                boxLeftNorm = minX,
                boxTopNorm = headTopY,
                boxRightNorm = maxX,
                boxBottomNorm = bodyBottomY,
                hasBox = true,
                isHeadshot = false,
                visibilityScore = shoulderVis,
                detectedTeamColor = detectedTeamColor
            )
        } else {
            PersonSightResult(
                status = ReticleTargetStatus.BLOCKED_COVER,
                boxLeftNorm = minX,
                boxTopNorm = headTopY,
                boxRightNorm = maxX,
                boxBottomNorm = bodyBottomY,
                hasBox = true,
                visibilityScore = shoulderVis,
                detectedTeamColor = detectedTeamColor
            )
        }
    }

    // الشخص موجود بالمشهد لكن النقطة المركزية موجهة بجانبه
    return PersonSightResult(
        status = ReticleTargetStatus.NO_TARGET,
        boxLeftNorm = minX,
        boxTopNorm = headTopY,
        boxRightNorm = maxX,
        boxBottomNorm = bodyBottomY,
        hasBox = headVis >= 0.55f || shoulderVis >= 0.55f,
        visibilityScore = maxOf(headVis, shoulderVis),
        detectedTeamColor = detectedTeamColor
    )
}

private fun evaluatePoseAgainstReticle(
    pose: Pose,
    frameWidth: Int,
    frameHeight: Int,
    viewAspect: Float,
    centerUniformBlocked: Boolean,
    detectedTeamColor: Team?,
    liveOutfitSigCompact: String = ""
): PersonSightResult {
    if (frameWidth <= 0 || frameHeight <= 0) {
        return PersonSightResult(
            detectedTeamColor = detectedTeamColor,
            liveOutfitSigCompact = liveOutfitSigCompact
        )
    }
    val frameAspect = frameWidth.toFloat() / frameHeight.toFloat()

    // تحويل إحداثيات ML Kit لتطابق FILL_CENTER بدقة البكسل
    fun PoseLandmark?.toSample(): LandmarkSample? {
        if (this == null) return null
        val fx = position.x / frameWidth.toFloat()
        val fy = position.y / frameHeight.toFloat()
        val (sx, sy) = if (frameAspect > viewAspect) {
            val scale = frameAspect / viewAspect
            ((fx - 0.5f) * scale + 0.5f) to fy
        } else {
            val scale = viewAspect / frameAspect
            fx to ((fy - 0.5f) * scale + 0.5f)
        }
        return LandmarkSample(sx.coerceIn(0f, 1f), sy.coerceIn(0f, 1f), inFrameLikelihood)
    }

    return evaluateLandmarkSamplesAgainstReticle(
        nose = pose.getPoseLandmark(PoseLandmark.NOSE).toSample(),
        leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER).toSample(),
        rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER).toSample(),
        leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP).toSample(),
        rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP).toSample(),
        centerUniformBlocked = centerUniformBlocked,
        detectedTeamColor = detectedTeamColor
    ).copy(liveOutfitSigCompact = liveOutfitSigCompact)
}

fun computePoseFrameRegions(
    pose: Pose,
    frameWidth: Int,
    frameHeight: Int
): Pair<HybridTrackingEngine.NormalizedRegion, HybridTrackingEngine.NormalizedRegion>? {
    if (frameWidth <= 0 || frameHeight <= 0) return null
    val nose = pose.getPoseLandmark(PoseLandmark.NOSE)?.takeIf { it.inFrameLikelihood >= 0.35f }
    val lSh = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)?.takeIf { it.inFrameLikelihood >= 0.35f }
    val rSh = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)?.takeIf { it.inFrameLikelihood >= 0.35f }
    val lHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)?.takeIf { it.inFrameLikelihood >= 0.30f }
    val rHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)?.takeIf { it.inFrameLikelihood >= 0.30f }
    if (nose == null && lSh == null && rSh == null) return null

    fun nx(lm: PoseLandmark) = (lm.position.x / frameWidth.toFloat()).coerceIn(0.02f, 0.98f)
    fun ny(lm: PoseLandmark) = (lm.position.y / frameHeight.toFloat()).coerceIn(0.02f, 0.98f)

    val shWidth = if (lSh != null && rSh != null) {
        abs(nx(lSh) - nx(rSh)).coerceIn(0.08f, 0.55f)
    } else 0.16f

    val centerX = listOfNotNull(lSh?.let(::nx), rSh?.let(::nx), nose?.let(::nx)).averageOrZero()
    val shY = listOfNotNull(lSh?.let(::ny), rSh?.let(::ny)).averageOrNull()
        ?: ((nose?.let(::ny) ?: 0.30f) + shWidth * 0.72f)
    val hipY = listOfNotNull(lHip?.let(::ny), rHip?.let(::ny)).averageOrNull()
        ?: (shY + shWidth * 1.35f)

    val headCx = nose?.let(::nx) ?: centerX
    val headCy = nose?.let(::ny) ?: (shY - shWidth * 0.55f)
    val headHalf = (shWidth * 0.32f).coerceIn(0.04f, 0.16f)
    val headRegion = HybridTrackingEngine.NormalizedRegion(
        left = (headCx - headHalf).coerceIn(0.02f, 0.90f),
        top = (headCy - headHalf * 0.95f).coerceIn(0.02f, 0.88f),
        right = (headCx + headHalf).coerceIn(0.08f, 0.98f),
        bottom = (headCy + headHalf * 0.90f).coerceIn(0.08f, 0.96f)
    )

    // تضييق منطقة الصدر/القميص داخل الكتفين لتجنب التقاط الجدار أو الذراعين خلف اللاعب
    val torsoHalfW = (shWidth * 0.30f).coerceIn(0.05f, 0.22f)
    val torsoTop = (shY + shWidth * 0.14f).coerceIn(0.05f, 0.90f)
    val torsoBottom = minOf(hipY, shY + shWidth * 1.15f).coerceIn((torsoTop + 0.06f).coerceAtMost(0.96f), 0.98f)
    val torsoRegion = HybridTrackingEngine.NormalizedRegion(
        left = (centerX - torsoHalfW).coerceIn(0.02f, 0.90f),
        top = torsoTop,
        right = (centerX + torsoHalfW).coerceIn(0.08f, 0.98f),
        bottom = torsoBottom
    )
    return headRegion to torsoRegion
}

private fun List<Float>.averageOrZero(): Float = if (isEmpty()) 0f else (sum() / size)
private fun List<Float>.averageOrNull(): Float? = if (isEmpty()) null else (sum() / size)

/**
 * يتحقق مما إذا كانت هناك يد/وسادة/كتاب/جدار قريب جداً يغطي مركز العدسة بتباين شديد الانخفاض.
 */
private fun isCenterPatchUniformObstruction(image: ImageProxy): Boolean {
    return try {
        val yPlane = image.planes[0]
        val w = image.width
        val h = image.height
        if (w < 24 || h < 24) return false
        val yBuf = yPlane.buffer
        val startX = (w * 0.42f).toInt()
        val endX = (w * 0.58f).toInt()
        val startY = (h * 0.40f).toInt()
        val endY = (h * 0.56f).toInt()
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in startY until endY step 4) {
            for (x in startX until endX step 4) {
                val idx = y * yPlane.rowStride + x * yPlane.pixelStride
                if (idx >= yBuf.limit()) continue
                val luma = (yBuf.get(idx).toInt() and 0xFF).toDouble()
                sum += luma
                sumSq += luma * luma
                count++
            }
        }
        if (count < 10) return false
        val mean = sum / count
        val variance = (sumSq / count) - (mean * mean)
        // تباين منخفض جداً (أقل من 90) أو عتمة شبه كاملة أمام العدسة = حاجز ملاصق!
        variance < 90.0 || mean < 24.0
    } catch (_: Throwable) {
        false
    }
}

@Composable
fun CyberArenaBackdrop(modifier: Modifier = Modifier) {
    com.example.ui.components.StudioBroadcastBackdrop(
        imageRes = R.drawable.img_studio_lobby_bg,
        scrimAlpha = 0.64f,
        modifier = modifier
    )
}

/**
 * يتحقق من لون قميص/إشارة الفريق في المنتصف لدعم التمييز بين فريقي ألفا وبرافو عند ارتداء ألوانهما.
 */
private fun analyzeCenterBeaconColor(image: ImageProxy): Team? {
    return try {
        val yPlane = image.planes[0]
        val uPlane = image.planes.getOrNull(1) ?: return null
        val vPlane = image.planes.getOrNull(2) ?: return null
        val w = image.width
        val h = image.height
        if (w < 16 || h < 16) return null

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val startX = (w * 0.42f).toInt()
        val endX = (w * 0.58f).toInt()
        val startY = (h * 0.42f).toInt()
        val endY = (h * 0.58f).toInt()
        val step = 4

        var alphaHits = 0
        var bravoHits = 0
        var samples = 0

        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val yIdx = y * yPlane.rowStride + x * yPlane.pixelStride
                val uvIdxU = (y / 2) * uPlane.rowStride + (x / 2) * uPlane.pixelStride
                val uvIdxV = (y / 2) * vPlane.rowStride + (x / 2) * vPlane.pixelStride
                if (yIdx >= yBuf.limit() || uvIdxU >= uBuf.limit() || uvIdxV >= vBuf.limit()) continue

                val luma = yBuf.get(yIdx).toInt() and 0xFF
                val u = (uBuf.get(uvIdxU).toInt() and 0xFF) - 128
                val v = (vBuf.get(uvIdxV).toInt() and 0xFF) - 128
                samples++

                if (luma > 90) {
                    if (u > 28 && v < -12) alphaHits++
                    else if (v > 32 && u > -15) bravoHits++
                }
            }
        }
        if (samples == 0) return null
        val alphaRatio = alphaHits.toFloat() / samples
        val bravoRatio = bravoHits.toFloat() / samples
        when {
            alphaRatio > 0.22f && alphaRatio > bravoRatio -> Team.ALPHA
            bravoRatio > 0.22f && bravoRatio > alphaRatio -> Team.BRAVO
            else -> null
        }
    } catch (_: Throwable) {
        null
    }
}

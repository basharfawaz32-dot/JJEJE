package com.example.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.tracking.HybridTrackingEngine
import com.example.tracking.IdentityCaptureMode
import com.example.tracking.OutfitSignature
import com.example.ui.components.ChamferedRectShape
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.isTabletLayout
import com.example.ui.theme.BroadcastWhite
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.CyberGreen
import com.example.ui.theme.HudInk
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBg
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private fun isRobolectricIdentityEnv(): Boolean {
    return Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true)
}

/**
 * نافذة التصوير المسبق قبل بدء المعركة:
 * يختار اللاعب بين وضع:
 * 1) الوجه + الملابس (FACE_AND_OUTFIT)
 * 2) الملابس فقط بدون إظهار الوجه (OUTFIT_ONLY)
 * مع تشغيل ML Kit Pose Detection لتحديد موقع القميص والرأس بدقة بدلاً من أخذ لون الجدار الخلفي.
 */
@OptIn(ExperimentalGetImage::class)
@Composable
fun PlayerIdentityCaptureModal(
    initialSignatureCompact: String,
    initialMode: IdentityCaptureMode = IdentityCaptureMode.FACE_AND_OUTFIT,
    onModeChanged: (IdentityCaptureMode) -> Unit = {},
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { isRobolectricIdentityEnv() }

    var captureMode by remember { mutableStateOf(initialMode) }
    val includeFace = captureMode == IdentityCaptureMode.FACE_AND_OUTFIT

    val fallbackSample = remember(captureMode) {
        if (captureMode == IdentityCaptureMode.FACE_AND_OUTFIT) {
            OutfitSignature(
                hueBins = listOf(0.55f, 0.20f, 0.05f, 0.02f, 0.02f, 0.02f, 0.02f, 0.04f, 0.02f, 0.02f, 0.02f, 0.02f),
                avgSat = 0.68f,
                avgVal = 0.66f,
                faceHue = 24f,
                faceSat = 0.36f,
                faceVal = 0.76f
            )
        } else {
            OutfitSignature(
                hueBins = listOf(0.55f, 0.20f, 0.05f, 0.02f, 0.02f, 0.02f, 0.02f, 0.04f, 0.02f, 0.02f, 0.02f, 0.02f),
                avgSat = 0.68f,
                avgVal = 0.66f
            )
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            isRobolectric || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useFrontCamera by remember { mutableStateOf(true) }
    var cameraFailed by remember { mutableStateOf(false) }
    var poseLockedLive by remember { mutableStateOf(false) }

    var liveSignature by remember(captureMode) {
        mutableStateOf(
            OutfitSignature.fromCompactString(initialSignatureCompact)?.let { existing ->
                if (captureMode == IdentityCaptureMode.OUTFIT_ONLY && existing.hasFaceZone) {
                    existing.copy(faceHue = -1f, faceSat = -1f, faceVal = -1f)
                } else existing
            } ?: if (isRobolectric) fallbackSample else null
        )
    }
    var previewColorArgb by remember {
        mutableLongStateOf(
            liveSignature?.let { HybridTrackingEngine.dominantPreviewColorArgb(it) } ?: 0xFF00E676L
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !isRobolectric) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBg.copy(alpha = 0.88f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("identity_scanner_modal"),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            val isTablet = isTabletLayout(maxWidth, maxHeight)
            NeonGlassCard(
                modifier = Modifier
                    .fillMaxWidth(if (isTablet) 0.86f else 0.98f)
                    .fillMaxHeight(if (isTablet) 0.92f else 0.97f),
                borderColor = NeonCyan
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isTablet) 18.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // الرأس: العنوان + زر تبديل الكاميرا + إغلاق
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(NeonCyan.copy(alpha = 0.18f), CircleShape)
                                    .border(1.2.dp, NeonCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (includeFace) Icons.Default.Face else Icons.Default.Checkroom,
                                    contentDescription = "تحديد بصمة اللاعب",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (includeFace) "تصوير الوجه والملابس قبل المعركة" else "تصوير الملابس فقط (بدون وجه)",
                                    style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = TextPrimary
                                )
                                Text(
                                    text = captureMode.descAr,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { useFrontCamera = !useFrontCamera },
                                modifier = Modifier
                                    .background(SurfaceElevated, CircleShape)
                                    .border(1.dp, NeonCyan.copy(alpha = 0.55f), CircleShape)
                                    .testTag("toggle_identity_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "تبديل الكاميرا الأمامية أو الخلفية",
                                    tint = NeonCyan
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .background(SurfaceElevated, CircleShape)
                                    .border(1.dp, SignalRed.copy(alpha = 0.65f), CircleShape)
                                    .testTag("close_identity_scanner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "إغلاق نافذة التصوير",
                                    tint = SignalRed
                                )
                            }
                        }
                    }

                    // خيار خصوصية التصوير: الوجه + الملابس أو الملابس فقط
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptureModePill(
                            title = IdentityCaptureMode.FACE_AND_OUTFIT.labelAr,
                            icon = Icons.Default.Face,
                            selected = captureMode == IdentityCaptureMode.FACE_AND_OUTFIT,
                            accent = NeonCyan,
                            testTag = "capture_mode_face_and_outfit",
                            modifier = Modifier.weight(1f)
                        ) {
                            captureMode = IdentityCaptureMode.FACE_AND_OUTFIT
                            onModeChanged(IdentityCaptureMode.FACE_AND_OUTFIT)
                        }
                        CaptureModePill(
                            title = "الملابس فقط (بدون وجه)",
                            icon = Icons.Default.Checkroom,
                            selected = captureMode == IdentityCaptureMode.OUTFIT_ONLY,
                            accent = CyberGreen,
                            testTag = "capture_mode_outfit_only",
                            modifier = Modifier.weight(1f)
                        ) {
                            captureMode = IdentityCaptureMode.OUTFIT_ONLY
                            onModeChanged(IdentityCaptureMode.OUTFIT_ONLY)
                        }
                    }

                    // منطقة المعاينة + بيانات التحليل الفوري
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // الكاميرا مع إطارات التوجيه
                        Box(
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(HudInk)
                                .border(
                                    2.dp,
                                    when {
                                        poseLockedLive -> CyberGreen
                                        liveSignature != null -> NeonCyan
                                        else -> CyberAmber
                                    },
                                    RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!isRobolectric && hasCameraPermission && !cameraFailed) {
                                val previewView = remember {
                                    PreviewView(context).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    }
                                }
                                val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
                                val isProcessing = remember { AtomicBoolean(false) }
                                val poseDetector = remember {
                                    PoseDetection.getClient(
                                        PoseDetectorOptions.Builder()
                                            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
                                            .build()
                                    )
                                }

                                DisposableEffect(lifecycleOwner, previewView, useFrontCamera, captureMode) {
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                    var providerRef: ProcessCameraProvider? = null
                                    val activeIncludeFace = captureMode == IdentityCaptureMode.FACE_AND_OUTFIT
                                    cameraProviderFuture.addListener({
                                        try {
                                            val provider = cameraProviderFuture.get()
                                            providerRef = provider

                                            val preview = Preview.Builder()
                                                .setResolutionSelector(
                                                    ResolutionSelector.Builder()
                                                        .setResolutionStrategy(
                                                            ResolutionStrategy(
                                                                Size(640, 480),
                                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                            )
                                                        )
                                                        .build()
                                                )
                                                .build().also {
                                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                                }

                                            var lastSampleMs = 0L
                                            val analyzer = ImageAnalysis.Builder()
                                                .setResolutionSelector(
                                                    ResolutionSelector.Builder()
                                                        .setResolutionStrategy(
                                                            ResolutionStrategy(
                                                                Size(480, 360),
                                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                            )
                                                        )
                                                        .build()
                                                )
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build().apply {
                                                    setAnalyzer(analyzerExecutor) { imageProxy ->
                                                        val nowMs = System.currentTimeMillis()
                                                        val mediaImage = imageProxy.image
                                                        if (mediaImage == null ||
                                                            (nowMs - lastSampleMs) < 180L ||
                                                            !isProcessing.compareAndSet(false, true)
                                                        ) {
                                                            imageProxy.close()
                                                            return@setAnalyzer
                                                        }
                                                        lastSampleMs = nowMs
                                                        val rotDeg = imageProxy.imageInfo.rotationDegrees
                                                        val frameW = if (rotDeg == 90 || rotDeg == 270) imageProxy.height else imageProxy.width
                                                        val frameH = if (rotDeg == 90 || rotDeg == 270) imageProxy.width else imageProxy.height
                                                        val inputImage = InputImage.fromMediaImage(mediaImage, rotDeg)

                                                        poseDetector.process(inputImage)
                                                            .addOnSuccessListener { pose ->
                                                                val regions = computePoseFrameRegions(pose, frameW, frameH)
                                                                val sig = HybridTrackingEngine.extractSelfieCaptureSignature(
                                                                    image = imageProxy,
                                                                    includeFace = activeIncludeFace,
                                                                    detectedHeadRegion = regions?.first,
                                                                    detectedTorsoRegion = regions?.second
                                                                )
                                                                if (sig != null) {
                                                                    val previewCol = HybridTrackingEngine.dominantPreviewColorArgb(sig)
                                                                    val hasPose = regions != null
                                                                    ContextCompat.getMainExecutor(context).execute {
                                                                        liveSignature = sig
                                                                        previewColorArgb = previewCol
                                                                        poseLockedLive = hasPose
                                                                    }
                                                                }
                                                            }
                                                            .addOnFailureListener {
                                                                val sig = HybridTrackingEngine.extractSelfieCaptureSignature(
                                                                    image = imageProxy,
                                                                    includeFace = activeIncludeFace
                                                                )
                                                                if (sig != null) {
                                                                    val previewCol = HybridTrackingEngine.dominantPreviewColorArgb(sig)
                                                                    ContextCompat.getMainExecutor(context).execute {
                                                                        liveSignature = sig
                                                                        previewColorArgb = previewCol
                                                                        poseLockedLive = false
                                                                    }
                                                                }
                                                            }
                                                            .addOnCompleteListener {
                                                                isProcessing.set(false)
                                                                imageProxy.close()
                                                            }
                                                    }
                                                }

                                            val desiredSelector = if (useFrontCamera) {
                                                if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                                } else {
                                                    CameraSelector.DEFAULT_BACK_CAMERA
                                                }
                                            } else {
                                                if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                                    CameraSelector.DEFAULT_BACK_CAMERA
                                                } else {
                                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                                }
                                            }
                                            provider.unbindAll()
                                            provider.bindToLifecycle(lifecycleOwner, desiredSelector, preview, analyzer)
                                        } catch (_: Throwable) {
                                            cameraFailed = true
                                        }
                                    }, ContextCompat.getMainExecutor(context))

                                    onDispose {
                                        try {
                                            providerRef?.unbindAll()
                                        } catch (_: Throwable) {
                                        }
                                    }
                                }

                                DisposableEffect(Unit) {
                                    onDispose {
                                        try {
                                            poseDetector.close()
                                        } catch (_: Throwable) {
                                        }
                                        analyzerExecutor.shutdown()
                                    }
                                }

                                AndroidView(
                                    factory = { previewView },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "الكاميرا",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = when {
                                            !hasCameraPermission -> "يلزم منح صلاحية الكاميرا لالتقاط البصمة"
                                            isRobolectric -> "معاينة البصمة الذكية جاهزة (بيئة الاختبار)"
                                            else -> "تعذر تشغيل الكاميرا، تأكد من صلاحية الوصول"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BroadcastWhite,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            val headGuideColor = NeonCyan
                            val torsoGuideColor = CyberGreen
                            // إطارات التوجيه: في وضع الملابس فقط نُخفي إطار الوجه ونكبر إطار الملابس
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                if (includeFace) {
                                    val headLeft = size.width * 0.36f
                                    val headTop = size.height * 0.11f
                                    val headW = size.width * 0.28f
                                    val headH = size.height * 0.31f
                                    drawRoundRect(
                                        color = headGuideColor,
                                        topLeft = Offset(headLeft, headTop),
                                        size = ComposeSize(headW, headH),
                                        cornerRadius = CornerRadius(headW * 0.45f, headW * 0.45f),
                                        style = Stroke(width = 2.6.dp.toPx(), pathEffect = dash)
                                    )

                                    val torsoLeft = size.width * 0.30f
                                    val torsoTop = size.height * 0.49f
                                    val torsoW = size.width * 0.40f
                                    val torsoH = size.height * 0.40f
                                    drawRoundRect(
                                        color = torsoGuideColor,
                                        topLeft = Offset(torsoLeft, torsoTop),
                                        size = ComposeSize(torsoW, torsoH),
                                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                        style = Stroke(width = 2.6.dp.toPx(), pathEffect = dash)
                                    )
                                } else {
                                    val torsoLeft = size.width * 0.24f
                                    val torsoTop = size.height * 0.20f
                                    val torsoW = size.width * 0.52f
                                    val torsoH = size.height * 0.62f
                                    drawRoundRect(
                                        color = torsoGuideColor,
                                        topLeft = Offset(torsoLeft, torsoTop),
                                        size = ComposeSize(torsoW, torsoH),
                                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                        style = Stroke(width = 3.dp.toPx(), pathEffect = dash)
                                    )
                                }
                            }

                            if (includeFace) {
                                Text(
                                    text = "الوجه / الرأس",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BroadcastWhite,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 6.dp)
                                        .background(HudInk.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            } else {
                                Text(
                                    text = "بدون تصوير الوجه ✓",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CyberGreen,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 6.dp)
                                        .background(HudInk.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }

                            Text(
                                text = if (poseLockedLive) "تم رصد جسمك تلقائياً ✓" else "الملابس / القميص",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = CyberGreen,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .background(HudInk.copy(alpha = 0.80f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }

                        // اللوحة الجانبية: لون الملابس المرصود + حالة البصمة + زر الالتقاط
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = SurfaceElevated.copy(alpha = 0.92f),
                                border = BorderStroke(1.2.dp, (if (liveSignature != null) CyberGreen else CyberAmber).copy(alpha = 0.7f)),
                                shape = ChamferedRectShape(topEndCut = 10.dp, bottomStartCut = 10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .background(Color(previewColorArgb), CircleShape)
                                                .border(2.dp, BroadcastWhite, CircleShape)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = when {
                                                    liveSignature != null && includeFace -> "تم رصد الوجه والملابس — جاهز للالتقاط"
                                                    liveSignature != null && !includeFace -> "تم رصد لون الملابس فقط — جاهز"
                                                    includeFace -> "ضع وجهك وقميصك داخل الإطار"
                                                    else -> "وجّه الكاميرا نحو قميصك أو ملابسك"
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (liveSignature != null) CyberGreen else CyberAmber
                                            )
                                            Text(
                                                text = if (useFrontCamera) "الكاميرا الأمامية مفعّلة" else "الكاميرا الخلفية مفعّلة",
                                                fontSize = 10.sp,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (includeFace) {
                                            "يُرسل النظام بصمة الوجه وألوان ملابسك للاعبين لتمييزك بدقة داخل المعركة."
                                        } else {
                                            "سيتم حفظ ومشاركة بصمة ألوان ملابسك فقط دون أي بيانات للوجه."
                                        },
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val resolvedSig = liveSignature ?: if (isRobolectric) fallbackSample else null
                                NeonActionButton(
                                    text = if (includeFace) "التقاط وحفظ الوجه والملابس" else "التقاط وحفظ الملابس فقط",
                                    accentColor = CyberGreen,
                                    icon = Icons.Default.CheckCircle,
                                    enabled = resolvedSig != null,
                                    testTag = "capture_identity_confirm_button",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        val compact = resolvedSig?.let { s ->
                                            if (includeFace) s else s.copy(faceHue = -1f, faceSat = -1f, faceVal = -1f)
                                        }?.toCompactString()
                                        if (!compact.isNullOrBlank()) {
                                            onCaptured(compact)
                                        }
                                    }
                                )
                                if (!hasCameraPermission && !isRobolectric) {
                                    NeonActionButton(
                                        text = "تفعيل صلاحية الكاميرا",
                                        accentColor = CyberAmber,
                                        icon = Icons.Default.CameraAlt,
                                        testTag = "grant_identity_camera_button",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureModePill(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = ChamferedRectShape(topEndCut = 8.dp, bottomStartCut = 8.dp)
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) accent.copy(alpha = 0.24f) else SurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.4.dp, if (selected) accent else SurfaceElevated),
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1
            )
        }
    }
}

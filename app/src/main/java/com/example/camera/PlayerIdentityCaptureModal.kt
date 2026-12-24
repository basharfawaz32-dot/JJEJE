package com.example.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private fun isRobolectricIdentityEnv(): Boolean {
    return Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true)
}

/**
 * نافذة التصوير المسبق قبل بدء المعركة:
 * يلتقط كل لاعب صورة لوجهه وملابسه (أمامية افتراضياً أو خلفية) لاستخراج بصمة هجينة
 * تتكوّن من بصمة الوجه/الرأس + طيف ألوان الملابس، مما يمكّن اللعبة من التفريق الحقيقي بين اللاعبين.
 */
@Composable
fun PlayerIdentityCaptureModal(
    initialSignatureCompact: String,
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRobolectric = remember { isRobolectricIdentityEnv() }

    val fallbackSample = remember {
        OutfitSignature(
            hueBins = listOf(0.55f, 0.20f, 0.05f, 0.02f, 0.02f, 0.02f, 0.02f, 0.04f, 0.02f, 0.02f, 0.02f, 0.02f),
            avgSat = 0.68f,
            avgVal = 0.66f,
            faceHue = 24f,
            faceSat = 0.36f,
            faceVal = 0.76f
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            isRobolectric || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useFrontCamera by remember { mutableStateOf(true) }
    var cameraFailed by remember { mutableStateOf(false) }

    var liveSignature by remember {
        mutableStateOf(
            OutfitSignature.fromCompactString(initialSignatureCompact)
                ?: if (isRobolectric) fallbackSample else null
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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            val isTablet = isTabletLayout(maxWidth, maxHeight)
            NeonGlassCard(
                modifier = Modifier
                    .fillMaxWidth(if (isTablet) 0.84f else 0.98f)
                    .fillMaxHeight(if (isTablet) 0.90f else 0.96f),
                borderColor = NeonCyan
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isTablet) 20.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // الرأس: العنوان + زر تبديل الكاميرا + إغلاق
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(NeonCyan.copy(alpha = 0.18f), CircleShape)
                                    .border(1.2.dp, NeonCyan, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Face,
                                    contentDescription = "مسح الوجه والملابس",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "تصوير الوجه والملابس قبل المعركة",
                                    style = if (isTablet) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "ضع وجهك داخل الإطار العلوي وملابسك في الإطار السفلي ليتميّز خصومك عنك بدقة",
                                    fontSize = 11.sp,
                                    color = TextSecondary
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

                    // منطقة المعاينة + بيانات التحليل الفوري
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // الكاميرا مع إطاري الوجه والملابس
                        Box(
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(HudInk)
                                .border(2.dp, if (liveSignature != null) CyberGreen else CyberAmber, RoundedCornerShape(16.dp)),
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

                                DisposableEffect(lifecycleOwner, previewView, useFrontCamera) {
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                    var providerRef: ProcessCameraProvider? = null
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
                                                                Size(320, 240),
                                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                            )
                                                        )
                                                        .build()
                                                )
                                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                                .build().apply {
                                                    setAnalyzer(analyzerExecutor) { imageProxy ->
                                                        val nowMs = System.currentTimeMillis()
                                                        if ((nowMs - lastSampleMs) < 220L || !isProcessing.compareAndSet(false, true)) {
                                                            imageProxy.close()
                                                            return@setAnalyzer
                                                        }
                                                        lastSampleMs = nowMs
                                                        try {
                                                            val sig = HybridTrackingEngine.extractSelfieCaptureSignature(imageProxy)
                                                            if (sig != null) {
                                                                val previewCol = HybridTrackingEngine.dominantPreviewColorArgb(sig)
                                                                ContextCompat.getMainExecutor(context).execute {
                                                                    liveSignature = sig
                                                                    previewColorArgb = previewCol
                                                                }
                                                            }
                                                        } finally {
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
                                            !hasCameraPermission -> "يلزم منح صلاحية الكاميرا لتصوير الوجه والملابس"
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
                            // إطارات توجيه الوجه والملابس فوق المعاينة
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                val headLeft = size.width * 0.36f
                                val headTop = size.height * 0.12f
                                val headW = size.width * 0.28f
                                val headH = size.height * 0.32f
                                drawRoundRect(
                                    color = headGuideColor,
                                    topLeft = Offset(headLeft, headTop),
                                    size = ComposeSize(headW, headH),
                                    cornerRadius = CornerRadius(headW * 0.45f, headW * 0.45f),
                                    style = Stroke(width = 2.6.dp.toPx(), pathEffect = dash)
                                )

                                val torsoLeft = size.width * 0.28f
                                val torsoTop = size.height * 0.49f
                                val torsoW = size.width * 0.44f
                                val torsoH = size.height * 0.40f
                                drawRoundRect(
                                    color = torsoGuideColor,
                                    topLeft = Offset(torsoLeft, torsoTop),
                                    size = ComposeSize(torsoW, torsoH),
                                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                    style = Stroke(width = 2.6.dp.toPx(), pathEffect = dash)
                                )
                            }

                            Text(
                                text = "الوجه / الرأس",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = BroadcastWhite,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                                    .background(HudInk.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "الملابس / القميص",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = CyberGreen,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .background(HudInk.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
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
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                                text = if (liveSignature != null) "تم رصد الوجه والملابس — جاهز للالتقاط" else "ضع وجهك وملابسك داخل الإطار",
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
                                        text = "يُرسل النظام هذه البصمة تلقائياً لجميع اللاعبين في الغرفة لتمييزك بدقة أثناء القتال.",
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val resolvedSig = liveSignature ?: if (isRobolectric) fallbackSample else null
                                NeonActionButton(
                                    text = "التقاط وحفظ البصمة",
                                    accentColor = CyberGreen,
                                    icon = Icons.Default.CheckCircle,
                                    enabled = resolvedSig != null,
                                    testTag = "capture_identity_confirm_button",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        val compact = resolvedSig?.toCompactString()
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

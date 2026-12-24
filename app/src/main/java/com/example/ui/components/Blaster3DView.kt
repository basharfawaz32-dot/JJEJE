package com.example.ui.components

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Build
import android.view.TextureView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem
import com.example.data.BlasterSoundType
import com.example.data.FireMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun isRobolectricEnvironment(): Boolean {
    return Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true)
}

/**
 * عارض الأسلحة ثلاثي الأبعاد بالمنظور الأول (OpenGL ES 2.0 على TextureView شفاف).
 * يحاكي محرك ARKit/SceneKit في نسخة الآيفون بدقة: أيدي مصفّحة، ارتداد الشريحة، تصويب ADS،
 * دوران فحص 360°، وميض فوهة متوهج، وتعليقة متأرجحة.
 */
@Composable
fun FirstPerson3DBlasterView(
    weapon: BlasterLoadoutItem,
    customization: BlasterCustomization,
    muzzleFlashAlpha: Float = 0f,
    isAds: Boolean = false,
    inspectProgress: Float = 0f,
    recoilKick: Float = 0f,
    swayX: Float = 0f,
    swayY: Float = 0f,
    isReloading: Boolean = false,
    lowPowerMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (isRobolectricEnvironment()) {
        Box(modifier = modifier.testTag("first_person_blaster"))
        return
    }

    val controller = remember { Blaster3DController(isPreviewMode = false) }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    AndroidView(
        factory = { ctx ->
            Blaster3DTextureView(ctx, controller)
        },
        update = {
            controller.updateFirstPerson(
                blaster = weapon,
                customization = customization,
                muzzleFlashAlpha = muzzleFlashAlpha,
                isAds = isAds,
                inspectProgress = inspectProgress,
                recoilKick = recoilKick,
                swayX = swayX,
                swayY = swayY,
                isReloading = isReloading,
                lowPowerMode = lowPowerMode
            )
        },
        modifier = modifier.testTag("first_person_blaster")
    )
}

/**
 * منصة استوديو تفاعلية ثلاثية الأبعاد قابلة للتدوير باللمس (GunsmithPreviewView).
 */
@Composable
fun Gunsmith3DPreview(
    weapon: BlasterLoadoutItem,
    customization: BlasterCustomization,
    autoSpin: Boolean = true,
    interactive: Boolean = true,
    lowPowerMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (isRobolectricEnvironment()) {
        Box(modifier = modifier.testTag("gunsmith_3d_preview"))
        return
    }

    val controller = remember { Blaster3DController(isPreviewMode = true) }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    val dragModifier = if (interactive) {
        Modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                controller.addPreviewDrag(dragAmount.x, dragAmount.y)
            }
        }
    } else {
        Modifier
    }

    AndroidView(
        factory = { ctx ->
            Blaster3DTextureView(ctx, controller)
        },
        update = {
            controller.updatePreview(
                blaster = weapon,
                customization = customization,
                autoSpin = autoSpin,
                lowPowerMode = lowPowerMode
            )
        },
        modifier = modifier
            .then(dragModifier)
            .testTag("gunsmith_3d_preview")
    )
}

private class TracerBolt(
    var zPos: Float,
    val startX: Float,
    val startY: Float,
    val colorArgb: Long,
    val isRocket: Boolean = false,
    val isSniper: Boolean = false,
    var ageSec: Float = 0f
)

private class Blaster3DController(private val isPreviewMode: Boolean) {
    @Volatile var blaster: BlasterLoadoutItem? = null
    @Volatile var customization: BlasterCustomization = BlasterCustomization()
    @Volatile var muzzleFlashAlpha: Float = 0f
    @Volatile var isAds: Boolean = false
    @Volatile var inspectProgress: Float = 0f
    @Volatile var recoilKick: Float = 0f
    @Volatile var swayX: Float = 0f
    @Volatile var swayY: Float = 0f
    @Volatile var isReloading: Boolean = false
    @Volatile var autoSpin: Boolean = true
    @Volatile var lowPowerMode: Boolean = false

    @Volatile private var previewYawOffset: Float = -0.65f
    @Volatile private var previewPitchOffset: Float = 0.08f
    @Volatile private var lastDragMs: Long = 0L

    private var prevMuzzleAlpha = 0f
    private val tracers = mutableListOf<TracerBolt>()
    private val tracersOut = ArrayList<TracerBolt>(12)
    private var rendererRef: BlasterGlThread? = null

    fun attachRenderer(thread: BlasterGlThread) {
        rendererRef = thread
    }

    fun updateFirstPerson(
        blaster: BlasterLoadoutItem,
        customization: BlasterCustomization,
        muzzleFlashAlpha: Float,
        isAds: Boolean,
        inspectProgress: Float,
        recoilKick: Float,
        swayX: Float,
        swayY: Float,
        isReloading: Boolean,
        lowPowerMode: Boolean
    ) {
        if (muzzleFlashAlpha > 0.72f && prevMuzzleAlpha <= 0.65f) {
            synchronized(tracers) {
                val startX = if (isAds) 0f else 0.048f
                val startY = if (isAds) -0.055f else -0.115f
                val isRocket = blaster.fireMode == FireMode.ROCKET
                val isSniper = blaster.soundType == BlasterSoundType.SNIPER
                tracers.add(
                    TracerBolt(
                        zPos = -0.46f,
                        startX = startX,
                        startY = startY,
                        colorArgb = blaster.bulletColorHex,
                        isRocket = isRocket,
                        isSniper = isSniper
                    )
                )
                if (tracers.size > 10) tracers.removeAt(0)
            }
        }
        prevMuzzleAlpha = muzzleFlashAlpha
        this.blaster = blaster
        this.customization = customization
        this.muzzleFlashAlpha = muzzleFlashAlpha
        this.isAds = isAds
        this.inspectProgress = inspectProgress
        this.recoilKick = recoilKick
        this.swayX = swayX
        this.swayY = swayY
        this.isReloading = isReloading
        this.lowPowerMode = lowPowerMode
    }

    fun updatePreview(
        blaster: BlasterLoadoutItem,
        customization: BlasterCustomization,
        autoSpin: Boolean,
        lowPowerMode: Boolean
    ) {
        this.blaster = blaster
        this.customization = customization
        this.autoSpin = autoSpin
        this.lowPowerMode = lowPowerMode
    }

    fun addPreviewDrag(dx: Float, dy: Float) {
        previewYawOffset += dx * 0.009f
        previewPitchOffset = (previewPitchOffset + dy * 0.007f).coerceIn(-0.65f, 0.75f)
        lastDragMs = System.currentTimeMillis()
    }

    fun stepPreviewYaw(dtSec: Float): Pair<Float, Float> {
        val now = System.currentTimeMillis()
        if (autoSpin && now - lastDragMs > 1800L) {
            previewYawOffset += dtSec * (if (lowPowerMode) 0.45f else 0.68f)
        }
        return previewYawOffset to previewPitchOffset
    }

    fun drainAndAdvanceTracers(dtSec: Float, outList: MutableList<TracerBolt>) {
        outList.clear()
        synchronized(tracers) {
            val it = tracers.iterator()
            while (it.hasNext()) {
                val t = it.next()
                t.ageSec += dtSec
                val speed = when {
                    t.isRocket -> 16f
                    t.isSniper -> 48f
                    else -> 32f
                }
                t.zPos -= dtSec * speed
                if (t.ageSec > 0.22f) {
                    it.remove()
                } else {
                    outList.add(t)
                }
            }
        }
    }

    fun isPreview(): Boolean = isPreviewMode

    fun release() {
        rendererRef?.requestStop()
        rendererRef = null
    }
}

private class Blaster3DTextureView(
    context: Context,
    private val controller: Blaster3DController
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var glThread: BlasterGlThread? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        glThread?.requestStop()
        val thread = BlasterGlThread(surface, width.coerceAtLeast(1), height.coerceAtLeast(1), controller)
        glThread = thread
        controller.attachRenderer(thread)
        thread.start()
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        glThread?.onResize(width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        glThread?.requestStop()
        glThread?.interrupt()
        glThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

private class GlMeshHandle(
    val vboId: Int,
    val iboId: Int,
    val indexCount: Int
)

private class TransparentDraw3D(
    val node: WeaponNode3D,
    val modelMat: FloatArray,
    val effOpacity: Float
)

private class BlasterGlThread(
    private val surfaceTexture: SurfaceTexture,
    @Volatile private var viewW: Int,
    @Volatile private var viewH: Int,
    private val controller: Blaster3DController
) : Thread("Blaster3D-GL") {

    @Volatile private var running = true
    @Volatile private var sizeDirty = true

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var programId: Int = 0

    // Shader locations
    private var aPos = 0
    private var aNorm = 0
    private var uMvp = 0
    private var uModel = 0
    private var uBaseColor = 0
    private var uMetalRough = 0
    private var uEmission = 0
    private var uAlpha = 0
    private var uUnlit = 0
    private var uCamPos = 0
    private var uFlashPos = 0
    private var uFlashColor = 0
    private var uFlashIntensity = 0

    private val meshCache = HashMap<MeshGeometry3D, GlMeshHandle>()
    private var tracerCoreMesh: MeshGeometry3D? = null
    private var tracerGlowMesh: MeshGeometry3D? = null

    private var builtBlasterId = ""
    private var builtCustom = BlasterCustomization()
    private var rig: WeaponRig3D? = null

    // Animation state (first person)
    private var anchorX = 0f
    private var anchorY = -0.18f
    private var anchorZ = -0.45f
    private var anchorRx = 0.02f
    private var anchorRy = 0f
    private var anchorRz = 0f
    private var handsAlpha = 1f
    private var elapsedSec = 0f

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val rootMatrix = FloatArray(16)
    private val localMatrix = FloatArray(16)
    private val boltMatrix = FloatArray(16)
    private val worldMatrixPool = Array(16) { FloatArray(16) }
    private val transparentQueue = ArrayList<TransparentDraw3D>(16)
    private val activeTracersScratch = ArrayList<TracerBolt>(12)
    private val coreBoltMaterial = PbrMaterial3D(
        colorArgb = 0xFFFFFFFFL,
        emissionArgb = 0xFFFFFFFFL,
        emissionIntensity = 1.0f,
        alpha = 0.98f,
        unlit = true,
        additive = true
    )

    fun onResize(w: Int, h: Int) {
        viewW = w
        viewH = h
        sizeDirty = true
    }

    fun requestStop() {
        running = false
    }

    override fun run() {
        if (!initEgl()) return
        try {
            initGl()
            var lastNs = System.nanoTime()
            while (running) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.08f)
                lastNs = nowNs
                elapsedSec += dt

                if (sizeDirty) {
                    GLES20.glViewport(0, 0, viewW, viewH)
                    sizeDirty = false
                }
                renderFrame(dt)
                EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                val sleepMs = when {
                    controller.lowPowerMode && controller.isPreview() -> 55L
                    controller.lowPowerMode -> 42L
                    else -> 16L
                }
                sleep(sleepMs)
            }
        } catch (_: Throwable) {
        } finally {
            releaseGl()
            releaseEgl()
        }
    }

    private fun initEgl(): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

        val attribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numCfg = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numCfg, 0) || numCfg[0] <= 0) {
            return false
        }
        val config = configs[0] ?: return false
        eglContext = EGL14.eglCreateContext(
            eglDisplay,
            config,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
            0
        )
        if (eglContext == EGL14.EGL_NO_CONTEXT) return false
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surfaceTexture, intArrayOf(EGL14.EGL_NONE), 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) return false
        return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
    }

    private fun initGl() {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glClearColor(0f, 0f, 0f, 0f)

        programId = compileProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPos = GLES20.glGetAttribLocation(programId, "aPosition")
        aNorm = GLES20.glGetAttribLocation(programId, "aNormal")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModel = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uBaseColor = GLES20.glGetUniformLocation(programId, "uBaseColor")
        uMetalRough = GLES20.glGetUniformLocation(programId, "uMetalRough")
        uEmission = GLES20.glGetUniformLocation(programId, "uEmission")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
        uUnlit = GLES20.glGetUniformLocation(programId, "uUnlit")
        uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
        uFlashPos = GLES20.glGetUniformLocation(programId, "uFlashPos")
        uFlashColor = GLES20.glGetUniformLocation(programId, "uFlashColor")
        uFlashIntensity = GLES20.glGetUniformLocation(programId, "uFlashIntensity")

        tracerCoreMesh = Blaster3DMeshes.createCylinder(0.0065f, 0.0065f, 0.56f, 8)
        tracerGlowMesh = Blaster3DMeshes.createCylinder(0.017f, 0.017f, 0.64f, 8)
    }

    private fun rebuildRigIfNeeded() {
        val blaster = controller.blaster ?: return
        val custom = controller.customization
        if (rig == null || builtBlasterId != blaster.id || builtCustom != custom) {
            clearMeshCache()
            rig = Blaster3DMeshes.buildWeapon(
                blaster = blaster,
                customization = custom,
                forPreview = controller.isPreview(),
                showHands = !controller.isPreview()
            )
            builtBlasterId = blaster.id
            builtCustom = custom
        }
    }

    private fun renderFrame(dt: Float) {
        GLES20.glDepthMask(true)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        rebuildRigIfNeeded()
        val activeRig = rig ?: return

        val aspect = (viewW.toFloat() / viewH.coerceAtLeast(1).toFloat()).coerceIn(0.4f, 3.0f)
        val isPreview = controller.isPreview()

        val flashAlpha: Float
        val camX: Float
        val camY: Float
        val camZ: Float

        if (isPreview) {
            val fov = 36f
            Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.04f, 20f)
            val dist = maxOf(0.40f, activeRig.totalLength * 0.96f)
            camX = dist * 0.28f
            camY = dist * 0.16f
            camZ = dist * 0.95f
            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, -0.005f, 0.02f, 0f, 1f, 0f)

            val (yaw, pitch) = controller.stepPreviewYaw(dt)
            activeRig.root.setPos(0f, 0.01f, 0f)
            activeRig.root.setEuler(pitch, yaw, 0f)
            activeRig.recoilPivot.setPos(0f, 0f, 0f).setEuler(0f, 0f, 0f)
            activeRig.slideNode.setPos(0f, 0f, 0f)
            activeRig.muzzleFlashNode.opacity = 0f
            flashAlpha = 0f
        } else {
            Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.02f, 40f)
            camX = 0f; camY = 0f; camZ = 0f
            Matrix.setLookAtM(viewMatrix, 0, 0f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)

            val lerpRate = (dt * 14f).coerceIn(0f, 1f)
            val targetX: Float
            val targetY: Float
            val targetZ: Float
            val targetRx: Float
            val targetRy: Float
            val targetRz: Float
            when {
                controller.isReloading -> {
                    targetX = 0.04f; targetY = -0.25f; targetZ = -0.47f
                    targetRx = -0.40f; targetRy = 0.30f; targetRz = -0.26f
                }
                controller.isAds -> {
                    targetX = 0f; targetY = -0.108f; targetZ = -0.38f
                    targetRx = 0f; targetRy = 0f; targetRz = 0f
                }
                else -> {
                    targetX = 0.055f; targetY = -0.175f; targetZ = -0.48f
                    targetRx = 0.02f; targetRy = 0.04f; targetRz = 0f
                }
            }
            anchorX += (targetX - anchorX) * lerpRate
            anchorY += (targetY - anchorY) * lerpRate
            anchorZ += (targetZ - anchorZ) * lerpRate
            anchorRx += (targetRx - anchorRx) * lerpRate
            anchorRy += (targetRy - anchorRy) * lerpRate
            anchorRz += (targetRz - anchorRz) * lerpRate

            val insp = controller.inspectProgress.coerceIn(0f, 1f)
            val idleMul = if (controller.isAds) 0.25f else 1f
            val breathX = sin(elapsedSec * 2.2f) * 0.004f * idleMul
            val breathY = sin(elapsedSec * 4.4f) * 0.004f * idleMul
            val swayRoll = -controller.swayX.coerceIn(-0.08f, 0.08f) * 0.55f * idleMul
            val swayPitch = controller.swayY.coerceIn(-0.08f, 0.08f) * 0.45f * idleMul

            activeRig.root.setPos(
                anchorX + breathX,
                anchorY + breathY + insp * 0.12f,
                anchorZ - insp * 0.11f
            )
            activeRig.root.setEuler(
                anchorRx + swayPitch,
                anchorRy + insp * (2f * PI.toFloat()),
                anchorRz + swayRoll
            )

            handsAlpha += ((if (insp > 0.05f) 0f else 1f) - handsAlpha) * (dt * 12f).coerceIn(0f, 1f)
            activeRig.handsRoot.opacity = handsAlpha

            val kick = controller.recoilKick.coerceIn(0f, 1.4f)
            activeRig.recoilPivot.setPos(0f, kick * 0.014f, kick * 0.038f)
            activeRig.recoilPivot.setEuler(kick * 0.085f, 0f, 0f)
            activeRig.slideNode.setPos(0f, 0f, kick * 0.036f)
            activeRig.charmNode.setEuler(0f, 0f, sin(elapsedSec * 3.1f + controller.swayX * 12f) * 0.26f)

            flashAlpha = controller.muzzleFlashAlpha.coerceIn(0f, 1f)
            activeRig.muzzleFlashNode.opacity = flashAlpha
            val flashScale = 0.78f + flashAlpha * 0.52f
            activeRig.muzzleFlashNode.setScale(flashScale).setEuler(0f, 0f, elapsedSec * 14f)
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(programId)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform3f(
            uFlashPos,
            activeRig.root.posX + activeRig.muzzleNode.posX,
            activeRig.root.posY + activeRig.muzzleNode.posY,
            activeRig.root.posZ + activeRig.muzzleNode.posZ
        )
        setColorUniform(uFlashColor, activeRig.beamHex)
        GLES20.glUniform1f(uFlashIntensity, flashAlpha * 3.1f)

        transparentQueue.clear()
        Matrix.setIdentityM(rootMatrix, 0)

        // Pass 1: Opaque geometry (zero per-frame heap allocation)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        drawNodeHierarchy(activeRig.root, rootMatrix, 1f, 0)

        // Pass 2: Translucent glass & additive muzzle flashes / lasers
        if (transparentQueue.isNotEmpty()) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glDepthMask(false)
            for (i in 0 until transparentQueue.size) {
                val item = transparentQueue[i]
                val mat = item.node.material ?: continue
                if (mat.additive) {
                    GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
                } else {
                    GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                }
                drawSingleMesh(item.node.geometry!!, mat, item.effOpacity, item.modelMat)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 3: Dual-layer luminous 3D plasma/sniper/rocket tracer bolts
        if (!isPreview) {
            controller.drainAndAdvanceTracers(dt, activeTracersScratch)
            val coreMesh = tracerCoreMesh
            val glowMesh = tracerGlowMesh
            if (activeTracersScratch.isNotEmpty() && coreMesh != null && glowMesh != null) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glDepthMask(false)
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
                for (i in 0 until activeTracersScratch.size) {
                    val b = activeTracersScratch[i]
                    val fade = (1f - b.ageSec / 0.22f).coerceIn(0.15f, 1f)
                    val lenScale = when {
                        b.isSniper -> 2.4f
                        b.isRocket -> 1.3f
                        else -> 1.15f
                    }
                    val radScale = if (b.isRocket) 1.55f else if (b.isSniper) 1.3f else 1.0f
                    Matrix.setIdentityM(boltMatrix, 0)
                    Matrix.translateM(boltMatrix, 0, b.startX, b.startY, b.zPos)
                    Matrix.rotateM(boltMatrix, 0, 90f, 1f, 0f, 0f)
                    Matrix.scaleM(boltMatrix, 0, radScale, lenScale, radScale)

                    val glowMat = PbrMaterial3D(
                        colorArgb = b.colorArgb,
                        emissionArgb = b.colorArgb,
                        emissionIntensity = 1.0f,
                        alpha = 0.72f * fade,
                        unlit = true,
                        additive = true
                    )
                    drawSingleMesh(glowMesh, glowMat, 1f, boltMatrix)
                    drawSingleMesh(coreMesh, coreBoltMaterial, fade, boltMatrix)
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }
    }

    private fun drawNodeHierarchy(
        node: WeaponNode3D,
        parentMat: FloatArray,
        parentOpacity: Float,
        depth: Int
    ) {
        val effOpacity = (parentOpacity * node.opacity).coerceIn(0f, 1f)
        if (effOpacity <= 0.01f) return

        Matrix.setIdentityM(localMatrix, 0)
        Matrix.translateM(localMatrix, 0, node.posX, node.posY, node.posZ)
        if (node.rotYRad != 0f) Matrix.rotateM(localMatrix, 0, node.rotYRad * RAD_TO_DEG, 0f, 1f, 0f)
        if (node.rotXRad != 0f) Matrix.rotateM(localMatrix, 0, node.rotXRad * RAD_TO_DEG, 1f, 0f, 0f)
        if (node.rotZRad != 0f) Matrix.rotateM(localMatrix, 0, node.rotZRad * RAD_TO_DEG, 0f, 0f, 1f)
        if (node.scaleX != 1f || node.scaleY != 1f || node.scaleZ != 1f) {
            Matrix.scaleM(localMatrix, 0, node.scaleX, node.scaleY, node.scaleZ)
        }

        val worldMat = if (depth < worldMatrixPool.size) worldMatrixPool[depth] else FloatArray(16)
        Matrix.multiplyMM(worldMat, 0, parentMat, 0, localMatrix, 0)

        val geo = node.geometry
        val mat = node.material
        if (geo != null && mat != null) {
            val totalAlpha = mat.alpha * effOpacity
            if (totalAlpha < 0.99f || mat.additive) {
                transparentQueue.add(TransparentDraw3D(node, worldMat.copyOf(), effOpacity))
            } else {
                drawSingleMesh(geo, mat, effOpacity, worldMat)
            }
        }
        val nextDepth = depth + 1
        val children = node.children
        for (i in 0 until children.size) {
            drawNodeHierarchy(children[i], worldMat, effOpacity, nextDepth)
        }
    }

    private fun drawSingleMesh(
        geo: MeshGeometry3D,
        mat: PbrMaterial3D,
        nodeOpacity: Float,
        modelMat: FloatArray
    ) {
        val handle = meshCache.getOrPut(geo) { uploadMesh(geo) }
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMat, 0)

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMat, 0)
        setColorUniform(uBaseColor, mat.colorArgb)
        GLES20.glUniform2f(uMetalRough, mat.metalness, mat.roughness)
        GLES20.glUniform1f(uAlpha, (mat.alpha * nodeOpacity).coerceIn(0f, 1f))
        GLES20.glUniform1f(uUnlit, if (mat.unlit) 1f else 0f)
        val emR = ((mat.emissionArgb ushr 16) and 0xFF) / 255f * mat.emissionIntensity
        val emG = ((mat.emissionArgb ushr 8) and 0xFF) / 255f * mat.emissionIntensity
        val emB = (mat.emissionArgb and 0xFF) / 255f * mat.emissionIntensity
        GLES20.glUniform3f(uEmission, emR, emG, emB)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, handle.vboId)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 24, 0)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, 24, 12)

        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, handle.iboId)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, handle.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun setColorUniform(location: Int, argb: Long) {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        GLES20.glUniform3f(location, r, g, b)
    }

    private fun uploadMesh(geo: MeshGeometry3D): GlMeshHandle {
        val bufs = IntArray(2)
        GLES20.glGenBuffers(2, bufs, 0)
        val vbo = bufs[0]
        val ibo = bufs[1]

        val fb: FloatBuffer = ByteBuffer.allocateDirect(geo.vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(geo.vertices)
                position(0)
            }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, geo.vertices.size * 4, fb, GLES20.GL_STATIC_DRAW)

        val sb: ShortBuffer = ByteBuffer.allocateDirect(geo.indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                put(geo.indices)
                position(0)
            }
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, geo.indices.size * 2, sb, GLES20.GL_STATIC_DRAW)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        return GlMeshHandle(vbo, ibo, geo.indices.size)
    }

    private fun clearMeshCache() {
        if (meshCache.isEmpty()) return
        val ids = IntArray(meshCache.size * 2)
        var i = 0
        meshCache.values.forEach {
            ids[i++] = it.vboId
            ids[i++] = it.iboId
        }
        GLES20.glDeleteBuffers(ids.size, ids, 0)
        meshCache.clear()
    }

    private fun releaseGl() {
        clearMeshCache()
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
            programId = 0
        }
    }

    private fun releaseEgl() {
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglSurface = EGL14.EGL_NO_SURFACE
        eglContext = EGL14.EGL_NO_CONTEXT
        eglDisplay = EGL14.EGL_NO_DISPLAY
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val RAD_TO_DEG = (180.0 / PI).toFloat()

        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = mat3(uModelMatrix) * aNormal;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uBaseColor;
            uniform vec2 uMetalRough;
            uniform vec3 uEmission;
            uniform float uAlpha;
            uniform float uUnlit;
            uniform vec3 uCamPos;
            uniform vec3 uFlashPos;
            uniform vec3 uFlashColor;
            uniform float uFlashIntensity;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            void main() {
                if (uUnlit > 0.5) {
                    vec3 unlitCol = clamp(uBaseColor + uEmission * 0.65, 0.0, 1.0);
                    gl_FragColor = vec4(unlitCol * uAlpha, uAlpha);
                    return;
                }
                vec3 N = normalize(vNormal);
                vec3 V = normalize(uCamPos - vWorldPos);
                float metalness = clamp(uMetalRough.x, 0.0, 1.0);
                float roughness = clamp(uMetalRough.y, 0.06, 1.0);

                // Key Directional Studio Light + Cool Cyan Rim Light
                vec3 Lkey = normalize(vec3(0.48, 0.76, 0.44));
                vec3 Lrim = normalize(vec3(-0.55, 0.35, -0.75));
                float diffKey = max(dot(N, Lkey), 0.0);
                float diffRim = max(dot(N, Lrim), 0.0);

                vec3 Hkey = normalize(Lkey + V);
                float shininess = mix(96.0, 12.0, roughness);
                float specKey = pow(max(dot(N, Hkey), 0.0), shininess) * mix(0.28, 1.15, metalness);

                vec3 F0 = mix(vec3(0.04), uBaseColor, metalness);
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 4.0);
                vec3 rimCyan = vec3(0.0, 0.83, 1.0) * (diffRim * 0.32 + fresnel * 0.42);

                // Dynamic muzzle flash illumination
                vec3 toFlash = uFlashPos - vWorldPos;
                float fDist = length(toFlash);
                float fAtten = uFlashIntensity / (1.0 + fDist * fDist * 14.0);
                float fDiff = max(dot(N, normalize(toFlash)), 0.0);
                vec3 flashTerm = uFlashColor * (fDiff * fAtten);

                vec3 ambient = uBaseColor * mix(0.32, 0.46, N.y * 0.5 + 0.5);
                vec3 diffuse = uBaseColor * (1.0 - metalness * 0.65) * diffKey * 0.92;
                vec3 spec = mix(vec3(1.0), F0, metalness) * specKey;

                vec3 finalCol = ambient + diffuse + spec + rimCyan + flashTerm + uEmission;
                finalCol = clamp(finalCol, 0.0, 1.0);
                gl_FragColor = vec4(finalCol * uAlpha, uAlpha);
            }
        """
    }
}

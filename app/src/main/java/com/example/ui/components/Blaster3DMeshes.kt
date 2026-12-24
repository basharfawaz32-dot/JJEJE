package com.example.ui.components

import com.example.data.BlasterCustomization
import com.example.data.BlasterLoadoutItem
import com.example.data.FireMode
import com.example.data.GunsmithCatalog
import com.example.data.WeaponCategory
import com.example.data.WeaponVisualType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * باني المجسمات ثلاثية الأبعاد للأسلحة (منقول بدقة من محرك Light Wars AR على الآيفون).
 * يبني هيكلاً هرمياً كاملاً للسلاح (الهيكل، الشريحة المتحركة، الأيدي المصفّحة، المنظار الزجاجي،
 * الليزر، التعليقة، ووميض الفوهة) بمواد PBR معدنية وخشنة وإضاءة ذاتية.
 */
data class PbrMaterial3D(
    val colorArgb: Long,
    val metalness: Float = 0.45f,
    val roughness: Float = 0.32f,
    val emissionArgb: Long = 0x00000000L,
    val emissionIntensity: Float = 0f,
    val alpha: Float = 1f,
    val unlit: Boolean = false,
    val additive: Boolean = false
)

class MeshGeometry3D(
    val vertices: FloatArray, // interleaved [px, py, pz, nx, ny, nz]
    val indices: ShortArray
)

enum class RigPartRole {
    GENERIC,
    ROOT,
    RECOIL_PIVOT,
    SLIDE,
    HANDS,
    MUZZLE_ANCHOR,
    MUZZLE_FLASH,
    CHARM,
    LASER_BEAM,
    OPTIC_RETICLE
}

class WeaponNode3D(
    val name: String = "",
    val role: RigPartRole = RigPartRole.GENERIC,
    val geometry: MeshGeometry3D? = null,
    val material: PbrMaterial3D? = null,
    var posX: Float = 0f,
    var posY: Float = 0f,
    var posZ: Float = 0f,
    var rotXRad: Float = 0f,
    var rotYRad: Float = 0f,
    var rotZRad: Float = 0f,
    var scaleX: Float = 1f,
    var scaleY: Float = 1f,
    var scaleZ: Float = 1f,
    var opacity: Float = 1f
) {
    val children = mutableListOf<WeaponNode3D>()

    fun addChild(node: WeaponNode3D): WeaponNode3D {
        children.add(node)
        return node
    }

    fun setPos(x: Float, y: Float, z: Float): WeaponNode3D {
        posX = x; posY = y; posZ = z
        return this
    }

    fun setEuler(rx: Float, ry: Float, rz: Float): WeaponNode3D {
        rotXRad = rx; rotYRad = ry; rotZRad = rz
        return this
    }

    fun setScale(s: Float): WeaponNode3D {
        scaleX = s; scaleY = s; scaleZ = s
        return this
    }

    fun countMeshNodes(): Int {
        var c = if (geometry != null) 1 else 0
        for (ch in children) c += ch.countMeshNodes()
        return c
    }
}

class WeaponRig3D(
    val root: WeaponNode3D,
    val recoilPivot: WeaponNode3D,
    val slideNode: WeaponNode3D,
    val handsRoot: WeaponNode3D,
    val muzzleNode: WeaponNode3D,
    val muzzleFlashNode: WeaponNode3D,
    val laserBeamNode: WeaponNode3D,
    val charmNode: WeaponNode3D,
    val opticReticleNode: WeaponNode3D,
    val totalLength: Float,
    val beamHex: Long
)

object Blaster3DMeshes {

    private data class CategoryDims(
        val w: Float,
        val h: Float,
        val len: Float,
        val barrelLen: Float,
        val barrelR: Float
    )

    fun buildWeapon(
        blaster: BlasterLoadoutItem,
        customization: BlasterCustomization,
        forPreview: Boolean = false,
        showHands: Boolean = false
    ): WeaponRig3D {
        val root = WeaponNode3D("root", RigPartRole.ROOT)
        val recoilPivot = WeaponNode3D("recoilPivot", RigPartRole.RECOIL_PIVOT)
        val slideNode = WeaponNode3D("slideNode", RigPartRole.SLIDE)
        val handsRoot = WeaponNode3D("handsRoot", RigPartRole.HANDS)
        val muzzleNode = WeaponNode3D("muzzleNode", RigPartRole.MUZZLE_ANCHOR)
        val muzzleFlashNode = WeaponNode3D("muzzleFlashNode", RigPartRole.MUZZLE_FLASH, opacity = 0f)
        val laserBeamNode = WeaponNode3D("laserBeamNode", RigPartRole.LASER_BEAM)
        val charmNode = WeaponNode3D("charmNode", RigPartRole.CHARM)
        val opticReticleNode = WeaponNode3D("opticReticleNode", RigPartRole.OPTIC_RETICLE)

        root.addChild(recoilPivot)

        val finishItem = GunsmithCatalog.itemById(customization.finishId)
        val bodyHex = finishItem?.colorHex ?: 0xFFE8E4DCL
        val trimHex = finishItem?.accentHex ?: 0xFF14171DL
        val cellGlowHex = when (customization.cellId) {
            "cell_cryo" -> 0xFF00F0FFL
            "cell_overdrive" -> 0xFFFFC83DL
            else -> blaster.bulletColorHex
        }
        val beamHex = blaster.bulletColorHex

        val bodyMat = PbrMaterial3D(
            colorArgb = bodyHex,
            metalness = when (customization.finishId) {
                "finish_gold" -> 0.92f
                "finish_titanium" -> 0.78f
                else -> 0.44f
            },
            roughness = when (customization.finishId) {
                "finish_ceramic" -> 0.14f
                "finish_carbon" -> 0.52f
                else -> 0.30f
            }
        )
        val frameMat = PbrMaterial3D(colorArgb = trimHex, metalness = 0.72f, roughness = 0.32f)
        val darkSteelMat = PbrMaterial3D(colorArgb = 0xFF181C24L, metalness = 0.85f, roughness = 0.28f)
        val brassMat = PbrMaterial3D(colorArgb = 0xFFE9C46AL, metalness = 0.88f, roughness = 0.24f)
        val accentMat = PbrMaterial3D(
            colorArgb = beamHex,
            metalness = 0.35f,
            roughness = 0.20f,
            emissionArgb = beamHex,
            emissionIntensity = 0.55f
        )
        val glowMat = PbrMaterial3D(
            colorArgb = cellGlowHex,
            emissionArgb = cellGlowHex,
            emissionIntensity = 1.0f,
            unlit = true
        )

        val baseDims = when (blaster.category) {
            WeaponCategory.PISTOL -> CategoryDims(0.044f, 0.056f, 0.22f, 0.085f, 0.011f)
            WeaponCategory.SMG -> CategoryDims(0.050f, 0.068f, 0.32f, 0.13f, 0.013f)
            WeaponCategory.RIFLE -> CategoryDims(0.052f, 0.072f, 0.46f, 0.22f, 0.014f)
            WeaponCategory.SHOTGUN -> CategoryDims(0.062f, 0.076f, 0.44f, 0.20f, 0.019f)
            WeaponCategory.HEAVY -> CategoryDims(0.072f, 0.088f, 0.54f, 0.25f, 0.024f)
        }
        val dims = when (blaster.visualType) {
            WeaponVisualType.KESTREL_SNIPER -> baseDims.copy(len = 0.50f, barrelLen = 0.29f)
            WeaponVisualType.LONGBOW_DMR -> baseDims.copy(len = 0.48f, barrelLen = 0.26f)
            WeaponVisualType.HAVOC_ROCKET -> baseDims.copy(w = 0.078f, h = 0.094f, len = 0.56f, barrelLen = 0.26f, barrelR = 0.030f)
            WeaponVisualType.CONDOR_MAGNUM -> baseDims.copy(len = 0.25f, barrelLen = 0.11f, barrelR = 0.013f)
            WeaponVisualType.MANTIS_SMG -> baseDims.copy(len = 0.28f, barrelLen = 0.10f)
            else -> baseDims
        }

        // 1) Lower sculpted chassis
        recoilPivot.addChild(
            WeaponNode3D("lowerChassis", geometry = createBeveledBox(dims.w, dims.h * 0.56f, dims.len, 0.006f), material = frameMat)
                .setPos(0f, -dims.h * 0.22f, 0f)
        )

        // 2) Beveled side flanks + glowing energy rails
        for (side in listOf(-1f, 1f)) {
            recoilPivot.addChild(
                WeaponNode3D("flank_$side", geometry = createBeveledBox(0.009f, dims.h * 0.46f, dims.len * 0.86f, 0.0025f), material = bodyMat)
                    .setPos(side * dims.w * 0.52f, dims.h * 0.04f, -dims.len * 0.03f)
            )
            recoilPivot.addChild(
                WeaponNode3D("railGlow_$side", geometry = createBeveledBox(0.0032f, 0.008f, dims.len * 0.68f, 0.0008f), material = glowMat)
                    .setPos(side * dims.w * 0.60f, dims.h * 0.05f, -dims.len * 0.05f)
            )
        }

        // 3) Upper reciprocating slide / receiver shroud + spine + rear plate
        slideNode.addChild(
            WeaponNode3D("upperSlide", geometry = createBeveledBox(dims.w * 0.94f, dims.h * 0.48f, dims.len * 0.88f, 0.007f), material = bodyMat)
                .setPos(0f, dims.h * 0.28f, dims.len * 0.02f)
        )
        slideNode.addChild(
            WeaponNode3D("rearSpine", geometry = createBeveledBox(dims.w * 0.34f, 0.009f, dims.len * 0.26f, 0.002f), material = glowMat)
                .setPos(0f, dims.h * 0.53f, dims.len * 0.30f)
        )
        slideNode.addChild(
            WeaponNode3D("backPlate", geometry = createBeveledBox(dims.w * 0.82f, dims.h * 0.64f, 0.012f, 0.003f), material = darkSteelMat)
                .setPos(0f, dims.h * 0.14f, dims.len * 0.46f)
        )
        recoilPivot.addChild(slideNode)

        // Rear shoulder stock for rifles/shotguns/heavy (for clean 3D studio silhouette too!)
        if (blaster.category == WeaponCategory.RIFLE || blaster.category == WeaponCategory.SHOTGUN || blaster.category == WeaponCategory.HEAVY) {
            recoilPivot.addChild(
                WeaponNode3D("stockArm", geometry = createBeveledBox(dims.w * 0.58f, dims.h * 0.44f, dims.len * 0.28f, 0.005f), material = darkSteelMat)
                    .setPos(0f, -dims.h * 0.04f, dims.len * 0.60f)
            )
            recoilPivot.addChild(
                WeaponNode3D("stockPad", geometry = createBeveledBox(dims.w * 0.66f, dims.h * 0.86f, 0.026f, 0.005f), material = frameMat)
                    .setPos(0f, -dims.h * 0.12f, dims.len * 0.73f)
            )
        }

        // Revolver drum for Volt
        if (blaster.visualType == WeaponVisualType.VOLT_REVOLVER) {
            recoilPivot.addChild(
                WeaponNode3D("voltDrum", geometry = createCylinder(dims.w * 0.64f, dims.w * 0.64f, 0.056f, 16), material = darkSteelMat)
                    .setEuler(PI.toFloat() / 2f, 0f, 0f)
                    .setPos(0f, dims.h * 0.12f, -0.02f)
            )
        }

        // Carry handle for Mammoth LMG
        if (blaster.visualType == WeaponVisualType.MAMMOTH_LMG) {
            recoilPivot.addChild(
                WeaponNode3D("mammothHandle", geometry = createBeveledBox(0.018f, 0.014f, 0.16f, 0.003f), material = darkSteelMat)
                    .setPos(0f, dims.h * 0.92f, -0.04f)
            )
        }

        // 4) Top Picatinny rail teeth
        recoilPivot.addChild(
            WeaponNode3D("railBase", geometry = createBeveledBox(dims.w * 0.42f, 0.008f, dims.len * 0.72f, 0.001f), material = darkSteelMat)
                .setPos(0f, dims.h * 0.53f, -dims.len * 0.06f)
        )
        val tickCount = if (blaster.category == WeaponCategory.PISTOL) 5 else 9
        for (i in 0 until tickCount) {
            val t = i.toFloat() / (tickCount - 1).coerceAtLeast(1)
            val zPos = -dims.len * 0.36f + t * dims.len * 0.54f
            recoilPivot.addChild(
                WeaponNode3D("railTick_$i", geometry = createBeveledBox(dims.w * 0.46f, 0.006f, 0.010f, 0.001f), material = frameMat)
                    .setPos(0f, dims.h * 0.57f, zPos)
            )
        }

        // 5) Barrel & Emitter (double barrel Warthog, suppressed Osprey/Mongoose, rocket cone Havoc, plasma rings)
        val barrelZ = -dims.len * 0.50f - dims.barrelLen * 0.42f
        if (blaster.visualType == WeaponVisualType.WARTHOG_DOUBLE) {
            for (side in listOf(-1f, 1f)) {
                recoilPivot.addChild(
                    WeaponNode3D("barrel_$side", geometry = createCylinder(dims.barrelR * 0.72f, dims.barrelR * 0.72f, dims.barrelLen, 16), material = darkSteelMat)
                        .setEuler(PI.toFloat() / 2f, 0f, 0f)
                        .setPos(side * dims.barrelR * 0.85f, dims.h * 0.14f, barrelZ)
                )
            }
        } else {
            val baseBarrelR = if (blaster.visualType == WeaponVisualType.OSPREY_SUPPRESSED || blaster.visualType == WeaponVisualType.MONGOOSE_SMG) {
                dims.barrelR * 1.28f
            } else dims.barrelR
            recoilPivot.addChild(
                WeaponNode3D("barrel", geometry = createCylinder(baseBarrelR, baseBarrelR, dims.barrelLen, 18), material = darkSteelMat)
                    .setEuler(PI.toFloat() / 2f, 0f, 0f)
                    .setPos(0f, dims.h * 0.16f, barrelZ)
            )
        }

        val muzzleZ = -dims.len * 0.50f - dims.barrelLen * 0.90f
        when {
            customization.emitterId == "emit_suppress" -> {
                recoilPivot.addChild(
                    WeaponNode3D("suppressor", geometry = createCylinder(dims.barrelR * 1.48f, dims.barrelR * 1.48f, dims.barrelLen * 0.65f, 18), material = frameMat)
                        .setEuler(PI.toFloat() / 2f, 0f, 0f)
                        .setPos(0f, dims.h * 0.16f, muzzleZ)
                )
            }
            customization.emitterId == "emit_plasma" || customization.emitterId == "emit_apex" -> {
                recoilPivot.addChild(
                    WeaponNode3D("plasmaRing", geometry = createTorus(dims.barrelR * 1.38f, 0.0042f, 20, 10), material = glowMat)
                        .setEuler(PI.toFloat() / 2f, 0f, 0f)
                        .setPos(0f, dims.h * 0.16f, muzzleZ)
                )
            }
            blaster.fireMode == FireMode.ROCKET -> {
                recoilPivot.addChild(
                    WeaponNode3D("rocketCone", geometry = createCylinder(dims.barrelR * 1.45f, dims.barrelR * 1.10f, 0.055f, 20), material = accentMat)
                        .setEuler(PI.toFloat() / 2f, 0f, 0f)
                        .setPos(0f, dims.h * 0.16f, muzzleZ)
                )
            }
            else -> {
                recoilPivot.addChild(
                    WeaponNode3D("muzzleCrown", geometry = createTorus(dims.barrelR * 1.08f, 0.003f, 18, 8), material = accentMat)
                        .setEuler(PI.toFloat() / 2f, 0f, 0f)
                        .setPos(0f, dims.h * 0.16f, muzzleZ)
                )
            }
        }

        // 6) Underslung energy cell, drum, & optional foregrip + pistol grip (always visible in preview too!)
        val cellScale = when (customization.cellId) {
            "cell_overdrive" -> 1.25f
            "cell_ext" -> 1.15f
            else -> 1.0f
        }
        val cellGeo = if (blaster.visualType == WeaponVisualType.LOCUST_SMG || blaster.visualType == WeaponVisualType.MAMMOTH_LMG) {
            createCylinder(dims.w * 0.56f * cellScale, dims.w * 0.56f * cellScale, dims.len * 0.24f, 16)
        } else {
            createBeveledBox(dims.w * 0.62f, 0.022f * cellScale, dims.len * 0.28f, 0.0035f)
        }
        recoilPivot.addChild(
            WeaponNode3D("energyCell", geometry = cellGeo, material = darkSteelMat)
                .setPos(0f, -dims.h * 0.52f, -dims.len * 0.10f)
        )
        recoilPivot.addChild(
            WeaponNode3D("energyCellGlow", geometry = createBeveledBox(dims.w * 0.66f, 0.0055f, dims.len * 0.20f, 0.001f), material = glowMat)
                .setPos(0f, -dims.h * 0.52f, -dims.len * 0.10f)
        )
        if (blaster.visualType == WeaponVisualType.MAMMOTH_LMG) {
            for (b in 0..2) {
                recoilPivot.addChild(
                    WeaponNode3D("brassLink_$b", geometry = createBeveledBox(0.012f, 0.024f, 0.009f, 0.0015f), material = brassMat)
                        .setPos(dims.w * 0.54f, -dims.h * 0.16f, -dims.len * 0.12f + b * 0.016f)
                )
            }
        }

        // Studio pistol grip so 3D Gunsmith preview always looks like a complete firearm
        recoilPivot.addChild(
            WeaponNode3D("pistolGrip", geometry = createBeveledBox(dims.w * 0.68f, 0.088f, 0.042f, 0.006f), material = frameMat)
                .setEuler(-0.24f, 0f, 0f)
                .setPos(0f, -dims.h * 0.78f, dims.len * 0.28f)
        )

        if (customization.gripId == "grip_angled" || customization.gripId == "grip_carbon") {
            val gripMat = if (customization.gripId == "grip_carbon") frameMat else darkSteelMat
            val tilt = if (customization.gripId == "grip_angled") 0.52f else 0.14f
            recoilPivot.addChild(
                WeaponNode3D("foregrip", geometry = createBeveledBox(0.024f, 0.050f, 0.036f, 0.004f), material = gripMat)
                    .setEuler(tilt, 0f, 0f)
                    .setPos(0f, -dims.h * 0.62f, -dims.len * 0.28f)
            )
        }

        // 7) Transparent glass optic & holographic reticle
        buildOptic(customization.opticId, dims, darkSteelMat, glowMat, recoilPivot, opticReticleNode)

        // 8) Tactical laser module & forward beam
        if (customization.laserId != "laser_off") {
            recoilPivot.addChild(
                WeaponNode3D("laserBox", geometry = createBeveledBox(0.018f, 0.018f, 0.052f, 0.003f), material = darkSteelMat)
                    .setPos(dims.w * 0.62f, -dims.h * 0.06f, -dims.len * 0.30f)
            )
            val beamLen = if (forPreview) 0.36f else 2.8f
            val laserHex = when (customization.laserId) {
                "laser_tac" -> 0xFF16A35BL
                "laser_dual" -> 0xFFF5B700L
                else -> 0xFFFF3B52L
            }
            val beamMat = PbrMaterial3D(
                colorArgb = laserHex,
                emissionArgb = laserHex,
                emissionIntensity = 1.0f,
                alpha = 0.68f,
                unlit = true,
                additive = true
            )
            val beamMesh = createCylinder(0.0018f, 0.0018f, beamLen, 8)
            recoilPivot.addChild(
                WeaponNode3D("laserRay", geometry = beamMesh, material = beamMat, role = RigPartRole.LASER_BEAM)
                    .setEuler(PI.toFloat() / 2f, 0f, 0f)
                    .setPos(dims.w * 0.62f, -dims.h * 0.06f, -dims.len * 0.30f - beamLen * 0.5f)
            )
        }

        // 9) Swaying charm gem
        if (customization.charmId != "charm_none") {
            val charmHex = GunsmithCatalog.itemById(customization.charmId)?.colorHex ?: 0xFFF5B700L
            val charmMat = PbrMaterial3D(
                colorArgb = charmHex,
                metalness = 0.90f,
                roughness = 0.18f,
                emissionArgb = charmHex,
                emissionIntensity = 0.55f
            )
            charmNode.addChild(
                WeaponNode3D("charmRing", geometry = createTorus(0.007f, 0.0016f, 14, 8), material = darkSteelMat)
            )
            charmNode.addChild(
                WeaponNode3D("charmGem", geometry = createOctahedron(0.012f), material = charmMat)
                    .setPos(0f, -0.019f, 0f)
            )
            charmNode.setPos(-dims.w * 0.62f, dims.h * 0.04f, dims.len * 0.16f)
            recoilPivot.addChild(charmNode)
        }

        // 10) Muzzle anchor & cross flash burst
        muzzleNode.setPos(0f, dims.h * 0.16f, muzzleZ - 0.03f)
        recoilPivot.addChild(muzzleNode)

        val flashMat = PbrMaterial3D(
            colorArgb = beamHex,
            emissionArgb = 0xFFFFFFFFL,
            emissionIntensity = 1.0f,
            alpha = 0.96f,
            unlit = true,
            additive = true
        )
        val flashCoreMat = PbrMaterial3D(
            colorArgb = 0xFFFFFFFFL,
            emissionArgb = 0xFFFFFFFFL,
            emissionIntensity = 1.0f,
            alpha = 0.98f,
            unlit = true,
            additive = true
        )
        muzzleFlashNode.addChild(WeaponNode3D("flashH", geometry = createPlane(0.21f, 0.085f), material = flashMat))
        muzzleFlashNode.addChild(
            WeaponNode3D("flashV", geometry = createPlane(0.21f, 0.085f), material = flashMat)
                .setEuler(0f, 0f, PI.toFloat() / 2f)
        )
        muzzleFlashNode.addChild(
            WeaponNode3D("flashDiag", geometry = createPlane(0.17f, 0.065f), material = flashMat)
                .setEuler(0f, 0f, PI.toFloat() / 4f)
        )
        muzzleFlashNode.addChild(
            WeaponNode3D("flashDepth", geometry = createPlane(0.18f, 0.14f), material = flashMat)
                .setEuler(0f, PI.toFloat() / 2f, 0f)
        )
        muzzleFlashNode.addChild(WeaponNode3D("flashCore", geometry = createSphere(0.036f, 8, 12), material = flashCoreMat))
        muzzleNode.addChild(muzzleFlashNode)

        // 11) First-person armored tactical hands & cuffs (in AR battle)
        if (showHands && !forPreview) {
            buildTacticalHands(blaster, dims, glowMat, handsRoot)
            recoilPivot.addChild(handsRoot)
        }

        return WeaponRig3D(
            root = root,
            recoilPivot = recoilPivot,
            slideNode = slideNode,
            handsRoot = handsRoot,
            muzzleNode = muzzleNode,
            muzzleFlashNode = muzzleFlashNode,
            laserBeamNode = laserBeamNode,
            charmNode = charmNode,
            opticReticleNode = opticReticleNode,
            totalLength = dims.len + dims.barrelLen,
            beamHex = beamHex
        )
    }

    private fun buildTacticalHands(
        blaster: BlasterLoadoutItem,
        dims: CategoryDims,
        glowMat: PbrMaterial3D,
        handsRoot: WeaponNode3D
    ) {
        val gloveMat = PbrMaterial3D(0xFF151A24L, metalness = 0.28f, roughness = 0.65f)
        val armorMat = PbrMaterial3D(0xFF2B3445L, metalness = 0.62f, roughness = 0.34f)
        val forearmMat = PbrMaterial3D(0xFF1A212EL, metalness = 0.35f, roughness = 0.55f)

        // Right armored trigger hand + wrist cuff + forearm
        handsRoot.addChild(
            WeaponNode3D("rightPalm", geometry = createBeveledBox(dims.w * 1.18f, 0.056f, 0.068f, 0.010f), material = gloveMat)
                .setPos(dims.w * 0.16f, -dims.h * 0.76f, dims.len * 0.27f)
        )
        handsRoot.addChild(
            WeaponNode3D("rightArmor", geometry = createBeveledBox(dims.w * 0.88f, 0.022f, 0.054f, 0.005f), material = armorMat)
                .setPos(dims.w * 0.32f, -dims.h * 0.62f, dims.len * 0.27f)
        )
        for (f in 0 until 3) {
            handsRoot.addChild(
                WeaponNode3D("finger_$f", geometry = createCylinder(0.0085f, 0.0085f, dims.w * 1.15f, 10), material = gloveMat)
                    .setEuler(0f, 0f, PI.toFloat() / 2f)
                    .setPos(-dims.w * 0.08f, -dims.h * 0.72f - f * 0.018f, dims.len * 0.22f)
            )
        }
        handsRoot.addChild(
            WeaponNode3D("rightForearm", geometry = createCylinder(0.028f, 0.031f, 0.26f, 14), material = forearmMat)
                .setEuler(1.12f, -0.22f, 0.28f)
                .setPos(0.065f, -0.115f, dims.len * 0.56f)
        )
        handsRoot.addChild(
            WeaponNode3D("rightCuff", geometry = createTorus(0.030f, 0.0032f, 18, 8), material = glowMat)
                .setEuler(1.12f, -0.22f, 0.28f)
                .setPos(0.032f, -0.075f, dims.len * 0.38f)
        )

        // Left tactical support glove + forearm
        val isPistol = blaster.category == WeaponCategory.PISTOL
        val supportZ = if (isPistol) dims.len * 0.22f else -dims.len * 0.26f
        val supportY = if (isPistol) -dims.h * 1.05f else -dims.h * 0.62f
        val supportX = if (isPistol) -dims.w * 0.14f else -dims.w * 0.22f

        handsRoot.addChild(
            WeaponNode3D("leftPalm", geometry = createBeveledBox(dims.w * 1.05f, 0.044f, 0.062f, 0.009f), material = gloveMat)
                .setPos(supportX, supportY, supportZ)
        )
        handsRoot.addChild(
            WeaponNode3D("leftGuard", geometry = createBeveledBox(dims.w * 0.72f, 0.016f, 0.052f, 0.004f), material = armorMat)
                .setPos(supportX - dims.w * 0.28f, supportY, supportZ)
        )
        handsRoot.addChild(
            WeaponNode3D("leftForearm", geometry = createCylinder(0.026f, 0.029f, 0.28f, 14), material = forearmMat)
                .setEuler(1.06f, 0.42f, -0.34f)
                .setPos(-0.095f, -0.125f, supportZ + 0.16f)
        )
    }

    private fun buildOptic(
        id: String,
        dims: CategoryDims,
        frameMat: PbrMaterial3D,
        glowMat: PbrMaterial3D,
        recoilPivot: WeaponNode3D,
        opticReticleNode: WeaponNode3D
    ) {
        val baseY = dims.h * 0.58f
        val baseZ = dims.len * 0.08f

        if (id == "optic_iron") {
            for (side in listOf(-1f, 1f)) {
                recoilPivot.addChild(
                    WeaponNode3D("ironPost_$side", geometry = createBeveledBox(0.006f, 0.016f, 0.012f, 0.001f), material = frameMat)
                        .setPos(side * 0.014f, baseY + 0.008f, baseZ + 0.08f)
                )
                recoilPivot.addChild(
                    WeaponNode3D("ironPip_$side", geometry = createSphere(0.0024f, 8, 10), material = glowMat)
                        .setPos(side * 0.014f, baseY + 0.013f, baseZ + 0.087f)
                )
            }
            recoilPivot.addChild(
                WeaponNode3D("ironFront", geometry = createBeveledBox(0.005f, 0.020f, 0.010f, 0.001f), material = glowMat)
                    .setPos(0f, baseY + 0.010f, -dims.len * 0.40f)
            )
            return
        }

        val isLong = id == "optic_scout" || id == "optic_thermal"
        val glassMat = PbrMaterial3D(
            colorArgb = if (id == "optic_thermal") 0xFF1A2B3CL else 0xFF99E6FFL,
            metalness = 0.15f,
            roughness = 0.06f,
            alpha = if (id == "optic_thermal") 0.34f else 0.22f
        )

        if (isLong) {
            recoilPivot.addChild(
                WeaponNode3D("scopeTube", geometry = createCylinder(0.021f, 0.021f, 0.14f, 18), material = frameMat)
                    .setEuler(PI.toFloat() / 2f, 0f, 0f)
                    .setPos(0f, baseY + 0.026f, baseZ)
            )
            recoilPivot.addChild(
                WeaponNode3D("scopeLens", geometry = createCylinder(0.017f, 0.017f, 0.003f, 16), material = glassMat)
                    .setEuler(PI.toFloat() / 2f, 0f, 0f)
                    .setPos(0f, baseY + 0.026f, baseZ + 0.069f)
            )
        } else {
            val hoodW = if (id == "optic_holo") 0.044f else 0.036f
            val hoodH = if (id == "optic_holo") 0.032f else 0.026f
            recoilPivot.addChild(
                WeaponNode3D("hoodBase", geometry = createBeveledBox(hoodW, 0.010f, 0.044f, 0.0015f), material = frameMat)
                    .setPos(0f, baseY + 0.004f, baseZ)
            )
            for (side in listOf(-1f, 1f)) {
                recoilPivot.addChild(
                    WeaponNode3D("hoodWall_$side", geometry = createBeveledBox(0.004f, hoodH, 0.038f, 0.001f), material = frameMat)
                        .setPos(side * hoodW * 0.46f, baseY + hoodH * 0.56f, baseZ)
                )
            }
            recoilPivot.addChild(
                WeaponNode3D("hoodTop", geometry = createBeveledBox(hoodW, 0.004f, 0.038f, 0.001f), material = frameMat)
                    .setPos(0f, baseY + hoodH * 1.06f, baseZ)
            )
            recoilPivot.addChild(
                WeaponNode3D("hoodGlass", geometry = createPlane(hoodW * 0.84f, hoodH * 0.84f), material = glassMat)
                    .setPos(0f, baseY + hoodH * 0.56f, baseZ)
            )
        }

        val retHex = when (id) {
            "optic_reddot" -> 0xFFFF3B52L
            "optic_holo" -> 0xFF00E5FFL
            else -> 0xFFF5B700L
        }
        val retMat = PbrMaterial3D(colorArgb = retHex, emissionArgb = retHex, emissionIntensity = 1.0f, unlit = true)
        val retY = baseY + if (isLong) 0.026f else 0.017f
        val retZ = baseZ + if (isLong) 0.071f else 0.002f
        opticReticleNode.addChild(
            WeaponNode3D("reticleDot", geometry = createSphere(0.0022f, 8, 10), material = retMat)
                .setPos(0f, retY, retZ)
        )
        if (id == "optic_holo") {
            opticReticleNode.addChild(
                WeaponNode3D("reticleRing", geometry = createTorus(0.0075f, 0.0009f, 18, 6), material = retMat)
                    .setEuler(PI.toFloat() / 2f, 0f, 0f)
                    .setPos(0f, retY, retZ)
            )
        }
        recoilPivot.addChild(opticReticleNode)
    }

    // ==================== 3D Geometry Generators ====================

    /**
     * Beveled chamfered box for metallic highlights along every industrial edge.
     */
    fun createBeveledBox(w: Float, h: Float, l: Float, chamfer: Float): MeshGeometry3D {
        val hx = w * 0.5f
        val hy = h * 0.5f
        val hz = l * 0.5f
        val c = chamfer.coerceIn(0f, minOf(hx, hy, hz) * 0.42f)
        if (c < 0.0003f) return createFlatBox(hx, hy, hz)

        val ix = hx - c
        val iy = hy - c
        val iz = hz - c
        val verts = ArrayList<Float>(192)
        val inds = ArrayList<Short>(264)

        fun pushQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            val base = (verts.size / 6).toShort()
            verts.addAll(listOf(ax, ay, az, nx, ny, nz))
            verts.addAll(listOf(bx, by, bz, nx, ny, nz))
            verts.addAll(listOf(cx, cy, cz, nx, ny, nz))
            verts.addAll(listOf(dx, dy, dz, nx, ny, nz))
            inds.add(base); inds.add((base + 1).toShort()); inds.add((base + 2).toShort())
            inds.add(base); inds.add((base + 2).toShort()); inds.add((base + 3).toShort())
        }

        // 6 Main inset faces
        pushQuad(-ix, -iy, hz, ix, -iy, hz, ix, iy, hz, -ix, iy, hz, 0f, 0f, 1f)     // +Z
        pushQuad(ix, -iy, -hz, -ix, -iy, -hz, -ix, iy, -hz, ix, iy, -hz, 0f, 0f, -1f)  // -Z
        pushQuad(hx, -iy, iz, hx, -iy, -iz, hx, iy, -iz, hx, iy, iz, 1f, 0f, 0f)       // +X
        pushQuad(-hx, -iy, -iz, -hx, -iy, iz, -hx, iy, iz, -hx, iy, -iz, -1f, 0f, 0f)  // -X
        pushQuad(-ix, hy, iz, ix, hy, iz, ix, hy, -iz, -ix, hy, -iz, 0f, 1f, 0f)       // +Y
        pushQuad(-ix, -hy, -iz, ix, -hy, -iz, ix, -hy, iz, -ix, -hy, iz, 0f, -1f, 0f)  // -Y

        // 12 45-degree chamfer strips along edges
        val invSq2 = 0.70710677f
        // Top edges
        pushQuad(-ix, iy, hz, ix, iy, hz, ix, hy, iz, -ix, hy, iz, 0f, invSq2, invSq2)
        pushQuad(ix, iy, -hz, -ix, iy, -hz, -ix, hy, -iz, ix, hy, -iz, 0f, invSq2, -invSq2)
        pushQuad(hx, iy, iz, hx, iy, -iz, ix, hy, -iz, ix, hy, iz, invSq2, invSq2, 0f)
        pushQuad(-hx, iy, -iz, -hx, iy, iz, -ix, hy, iz, -ix, hy, -iz, -invSq2, invSq2, 0f)
        // Bottom edges
        pushQuad(ix, -iy, hz, -ix, -iy, hz, -ix, -hy, iz, ix, -hy, iz, 0f, -invSq2, invSq2)
        pushQuad(-ix, -iy, -hz, ix, -iy, -hz, ix, -hy, -iz, -ix, -hy, -iz, 0f, -invSq2, -invSq2)
        pushQuad(hx, -iy, -iz, hx, -iy, iz, ix, -hy, iz, ix, -hy, -iz, invSq2, -invSq2, 0f)
        pushQuad(-hx, -iy, iz, -hx, -iy, -iz, -ix, -hy, -iz, -ix, -hy, iz, -invSq2, -invSq2, 0f)
        // Vertical corner chamfers
        pushQuad(ix, -iy, hz, hx, -iy, iz, hx, iy, iz, ix, iy, hz, invSq2, 0f, invSq2)
        pushQuad(-hx, -iy, iz, -ix, -iy, hz, -ix, iy, hz, -hx, iy, iz, -invSq2, 0f, invSq2)
        pushQuad(hx, -iy, -iz, ix, -iy, -hz, ix, iy, -hz, hx, iy, -iz, invSq2, 0f, -invSq2)
        pushQuad(-ix, -iy, -hz, -hx, -iy, -iz, -hx, iy, -iz, -ix, iy, -hz, -invSq2, 0f, -invSq2)

        return MeshGeometry3D(verts.toFloatArray(), inds.toShortArray())
    }

    private fun createFlatBox(hx: Float, hy: Float, hz: Float): MeshGeometry3D {
        val verts = floatArrayOf(
            -hx, -hy, hz, 0f, 0f, 1f, hx, -hy, hz, 0f, 0f, 1f, hx, hy, hz, 0f, 0f, 1f, -hx, hy, hz, 0f, 0f, 1f,
            hx, -hy, -hz, 0f, 0f, -1f, -hx, -hy, -hz, 0f, 0f, -1f, -hx, hy, -hz, 0f, 0f, -1f, hx, hy, -hz, 0f, 0f, -1f,
            hx, -hy, hz, 1f, 0f, 0f, hx, -hy, -hz, 1f, 0f, 0f, hx, hy, -hz, 1f, 0f, 0f, hx, hy, hz, 1f, 0f, 0f,
            -hx, -hy, -hz, -1f, 0f, 0f, -hx, -hy, hz, -1f, 0f, 0f, -hx, hy, hz, -1f, 0f, 0f, -hx, hy, -hz, -1f, 0f, 0f,
            -hx, hy, hz, 0f, 1f, 0f, hx, hy, hz, 0f, 1f, 0f, hx, hy, -hz, 0f, 1f, 0f, -hx, hy, -hz, 0f, 1f, 0f,
            -hx, -hy, -hz, 0f, -1f, 0f, hx, -hy, -hz, 0f, -1f, 0f, hx, -hy, hz, 0f, -1f, 0f, -hx, -hy, hz, 0f, -1f, 0f
        )
        val inds = shortArrayOf(
            0, 1, 2, 0, 2, 3, 4, 5, 6, 4, 6, 7, 8, 9, 10, 8, 10, 11,
            12, 13, 14, 12, 14, 15, 16, 17, 18, 16, 18, 19, 20, 21, 22, 20, 22, 23
        )
        return MeshGeometry3D(verts, inds)
    }

    fun createCylinder(radiusTop: Float, radiusBottom: Float, height: Float, segments: Int = 16): MeshGeometry3D {
        val hy = height * 0.5f
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        val dy = radiusBottom - radiusTop
        val slopeLen = sqrt(height * height + dy * dy).coerceAtLeast(0.0001f)
        val nySlope = dy / slopeLen
        val nrSlope = height / slopeLen

        val sideBase = 0
        for (i in 0..segments) {
            val a = (2.0 * PI * i / segments).toFloat()
            val ca = cos(a)
            val sa = sin(a)
            val nx = ca * nrSlope
            val nz = sa * nrSlope
            verts.addAll(listOf(ca * radiusTop, hy, sa * radiusTop, nx, nySlope, nz))
            verts.addAll(listOf(ca * radiusBottom, -hy, sa * radiusBottom, nx, nySlope, nz))
        }
        for (i in 0 until segments) {
            val b = (sideBase + i * 2).toShort()
            inds.add(b); inds.add((b + 1).toShort()); inds.add((b + 3).toShort())
            inds.add(b); inds.add((b + 3).toShort()); inds.add((b + 2).toShort())
        }

        // Top & bottom caps
        val topCenter = (verts.size / 6).toShort()
        verts.addAll(listOf(0f, hy, 0f, 0f, 1f, 0f))
        for (i in 0..segments) {
            val a = (2.0 * PI * i / segments).toFloat()
            verts.addAll(listOf(cos(a) * radiusTop, hy, sin(a) * radiusTop, 0f, 1f, 0f))
        }
        for (i in 0 until segments) {
            inds.add(topCenter); inds.add((topCenter + 1 + i + 1).toShort()); inds.add((topCenter + 1 + i).toShort())
        }

        val botCenter = (verts.size / 6).toShort()
        verts.addAll(listOf(0f, -hy, 0f, 0f, -1f, 0f))
        for (i in 0..segments) {
            val a = (2.0 * PI * i / segments).toFloat()
            verts.addAll(listOf(cos(a) * radiusBottom, -hy, sin(a) * radiusBottom, 0f, -1f, 0f))
        }
        for (i in 0 until segments) {
            inds.add(botCenter); inds.add((botCenter + 1 + i).toShort()); inds.add((botCenter + 1 + i + 1).toShort())
        }

        return MeshGeometry3D(verts.toFloatArray(), inds.toShortArray())
    }

    fun createTorus(ringRadius: Float, pipeRadius: Float, ringSegs: Int = 18, pipeSegs: Int = 8): MeshGeometry3D {
        val verts = ArrayList<Float>((ringSegs + 1) * (pipeSegs + 1) * 6)
        val inds = ArrayList<Short>(ringSegs * pipeSegs * 6)
        for (i in 0..ringSegs) {
            val u = (2.0 * PI * i / ringSegs).toFloat()
            val cu = cos(u); val su = sin(u)
            for (j in 0..pipeSegs) {
                val v = (2.0 * PI * j / pipeSegs).toFloat()
                val cv = cos(v); val sv = sin(v)
                val r = ringRadius + pipeRadius * cv
                val x = r * cu
                val y = pipeRadius * sv
                val z = r * su
                verts.addAll(listOf(x, y, z, cv * cu, sv, cv * su))
            }
        }
        val stride = pipeSegs + 1
        for (i in 0 until ringSegs) {
            for (j in 0 until pipeSegs) {
                val a = (i * stride + j).toShort()
                val b = ((i + 1) * stride + j).toShort()
                val c = ((i + 1) * stride + j + 1).toShort()
                val d = (i * stride + j + 1).toShort()
                inds.add(a); inds.add(b); inds.add(c)
                inds.add(a); inds.add(c); inds.add(d)
            }
        }
        return MeshGeometry3D(verts.toFloatArray(), inds.toShortArray())
    }

    fun createSphere(radius: Float, rings: Int = 8, sectors: Int = 12): MeshGeometry3D {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (r in 0..rings) {
            val v = (PI * r / rings).toFloat()
            val sv = sin(v); val cv = cos(v)
            for (s in 0..sectors) {
                val u = (2.0 * PI * s / sectors).toFloat()
                val nx = sv * cos(u)
                val ny = cv
                val nz = sv * sin(u)
                verts.addAll(listOf(nx * radius, ny * radius, nz * radius, nx, ny, nz))
            }
        }
        val stride = sectors + 1
        for (r in 0 until rings) {
            for (s in 0 until sectors) {
                val a = (r * stride + s).toShort()
                val b = ((r + 1) * stride + s).toShort()
                val c = ((r + 1) * stride + s + 1).toShort()
                val d = (r * stride + s + 1).toShort()
                inds.add(a); inds.add(b); inds.add(c)
                inds.add(a); inds.add(c); inds.add(d)
            }
        }
        return MeshGeometry3D(verts.toFloatArray(), inds.toShortArray())
    }

    fun createOctahedron(radius: Float): MeshGeometry3D {
        val pts = arrayOf(
            floatArrayOf(0f, radius, 0f),
            floatArrayOf(radius, 0f, 0f),
            floatArrayOf(0f, 0f, radius),
            floatArrayOf(-radius, 0f, 0f),
            floatArrayOf(0f, 0f, -radius),
            floatArrayOf(0f, -radius, 0f)
        )
        val faces = arrayOf(
            intArrayOf(0, 2, 1), intArrayOf(0, 1, 4), intArrayOf(0, 4, 3), intArrayOf(0, 3, 2),
            intArrayOf(5, 1, 2), intArrayOf(5, 4, 1), intArrayOf(5, 3, 4), intArrayOf(5, 2, 3)
        )
        val verts = ArrayList<Float>(faces.size * 18)
        val inds = ArrayList<Short>(faces.size * 3)
        for (f in faces) {
            val a = pts[f[0]]; val b = pts[f[1]]; val c = pts[f[2]]
            val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
            val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
            nx /= len; ny /= len; nz /= len
            val base = (verts.size / 6).toShort()
            verts.addAll(listOf(a[0], a[1], a[2], nx, ny, nz))
            verts.addAll(listOf(b[0], b[1], b[2], nx, ny, nz))
            verts.addAll(listOf(c[0], c[1], c[2], nx, ny, nz))
            inds.add(base); inds.add((base + 1).toShort()); inds.add((base + 2).toShort())
        }
        return MeshGeometry3D(verts.toFloatArray(), inds.toShortArray())
    }

    fun createPlane(w: Float, h: Float): MeshGeometry3D {
        val hx = w * 0.5f; val hy = h * 0.5f
        val verts = floatArrayOf(
            -hx, -hy, 0f, 0f, 0f, 1f, hx, -hy, 0f, 0f, 0f, 1f,
            hx, hy, 0f, 0f, 0f, 1f, -hx, hy, 0f, 0f, 0f, 1f,
            hx, -hy, 0f, 0f, 0f, -1f, -hx, -hy, 0f, 0f, 0f, -1f,
            -hx, hy, 0f, 0f, 0f, -1f, hx, hy, 0f, 0f, 0f, -1f
        )
        val inds = shortArrayOf(0, 1, 2, 0, 2, 3, 4, 5, 6, 4, 6, 7)
        return MeshGeometry3D(verts, inds)
    }
}

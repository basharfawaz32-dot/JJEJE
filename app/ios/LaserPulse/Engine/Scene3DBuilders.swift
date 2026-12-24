import SceneKit
import UIKit

// MARK: - Weapon Rig (Light Wars AR PBR Geometry + Optional Tactical Armored Hands)

final class WeaponRig {
    let root = SCNNode()
    let recoilPivot = SCNNode()
    let slideNode = SCNNode()
    let handsRoot = SCNNode()
    let muzzleNode = SCNNode()
    let muzzleFlashNode = SCNNode()
    let muzzleLight = SCNLight()
    let laserBeamNode = SCNNode()
    let charmNode = SCNNode()
    let opticReticleNode = SCNNode()
    var accentMaterial = SCNMaterial()
    var glowMaterial = SCNMaterial()
}

enum Scene3DBuilders {

    static func buildWeapon(
        blaster: BlasterItem,
        customization: BlasterCustomization,
        forPreview: Bool = false,
        showHands: Bool = false
    ) -> WeaponRig {
        let rig = WeaponRig()
        rig.root.addChildNode(rig.recoilPivot)

        // Resolve finish & beam colors from GunsmithCatalog
        let finishItem = GunsmithCatalog.item(id: customization.finishId)
        let bodyHex: UInt64 = finishItem?.colorHex ?? 0xE8E4DC
        let trimHex: UInt64 = finishItem?.accentHex ?? 0x14171D
        let beamHex: UInt64 = blaster.bulletHex

        let bodyMat = makePbrMaterial(
            color: UIColor(hex: bodyHex),
            metalness: customization.finishId == "finish_gold" ? 0.92 : (customization.finishId == "finish_titanium" ? 0.78 : 0.42),
            roughness: customization.finishId == "finish_ceramic" ? 0.14 : (customization.finishId == "finish_carbon" ? 0.52 : 0.30)
        )
        let frameMat = makePbrMaterial(
            color: UIColor(hex: trimHex),
            metalness: 0.72,
            roughness: 0.32
        )
        let darkSteelMat = makePbrMaterial(
            color: UIColor(hex: 0x181C24),
            metalness: 0.85,
            roughness: 0.28
        )
        let accentMat = makePbrMaterial(
            color: UIColor(hex: beamHex),
            metalness: 0.35,
            roughness: 0.20,
            emission: UIColor(hex: beamHex)
        )
        let glowMat = SCNMaterial()
        glowMat.lightingModel = .constant
        glowMat.diffuse.contents = UIColor(hex: beamHex)
        glowMat.emission.contents = UIColor(hex: beamHex)

        rig.accentMaterial = accentMat
        rig.glowMaterial = glowMat

        // Category proportions (front points strictly toward -Z like Light Wars AR)
        let dims: (w: CGFloat, h: CGFloat, len: CGFloat, barrelLen: CGFloat, barrelR: CGFloat) = {
            switch blaster.category {
            case .pistol:  return (0.044, 0.056, 0.22, 0.08, 0.011)
            case .smg:     return (0.050, 0.068, 0.32, 0.13, 0.013)
            case .rifle:   return (0.052, 0.072, 0.46, 0.22, 0.014)
            case .shotgun: return (0.062, 0.076, 0.44, 0.20, 0.019)
            case .heavy:   return (0.072, 0.088, 0.54, 0.25, 0.024)
            }
        }()

        // 1) Lower sculpted chassis (no hand, no glove — phone itself is the grip)
        let lowerGeo = SCNBox(width: dims.w, height: dims.h * 0.56, length: dims.len, chamferRadius: 0.008)
        lowerGeo.materials = [frameMat]
        let lowerNode = SCNNode(geometry: lowerGeo)
        lowerNode.position = SCNVector3(Float(0), Float(-dims.h * 0.22), Float(0))
        rig.recoilPivot.addChildNode(lowerNode)

        // 2) Beveled side flanks (Light Wars AR industrial twin-plate silhouette)
        let flankThickness: CGFloat = 0.009
        for side in [-1.0, 1.0] {
            let flankGeo = SCNBox(width: flankThickness, height: dims.h * 0.46, length: dims.len * 0.86, chamferRadius: 0.003)
            flankGeo.materials = [bodyMat]
            let flankNode = SCNNode(geometry: flankGeo)
            flankNode.position = SCNVector3(Float(side * Double(dims.w * 0.52)), Float(dims.h * 0.04), Float(-dims.len * 0.03))
            rig.recoilPivot.addChildNode(flankNode)

            // Recessed glowing energy rail along each flank
            let railGlowGeo = SCNBox(width: 0.003, height: 0.008, length: dims.len * 0.68, chamferRadius: 0.001)
            railGlowGeo.materials = [glowMat]
            let railGlowNode = SCNNode(geometry: railGlowGeo)
            railGlowNode.position = SCNVector3(Float(side * Double(dims.w * 0.60)), Float(dims.h * 0.05), Float(-dims.len * 0.05))
            rig.recoilPivot.addChildNode(railGlowNode)
        }

        // 3) Upper reciprocating slide / receiver shroud
        let upperGeo = SCNBox(width: dims.w * 0.94, height: dims.h * 0.48, length: dims.len * 0.88, chamferRadius: 0.009)
        upperGeo.materials = [bodyMat]
        let upperNode = SCNNode(geometry: upperGeo)
        upperNode.position = SCNVector3(Float(0), Float(dims.h * 0.28), Float(dims.len * 0.02))
        rig.slideNode.addChildNode(upperNode)

        // Rear glowing energy spine (ammo/heat strip facing player)
        let spineGeo = SCNBox(width: dims.w * 0.34, height: 0.009, length: dims.len * 0.26, chamferRadius: 0.003)
        spineGeo.materials = [glowMat]
        let spineNode = SCNNode(geometry: spineGeo)
        spineNode.position = SCNVector3(Float(0), Float(dims.h * 0.53), Float(dims.len * 0.30))
        rig.slideNode.addChildNode(spineNode)

        // Rear bevel plate facing camera so weapon reads crisp from first-person angle
        let backPlateGeo = SCNBox(width: dims.w * 0.82, height: dims.h * 0.64, length: 0.012, chamferRadius: 0.004)
        backPlateGeo.materials = [darkSteelMat]
        let backPlate = SCNNode(geometry: backPlateGeo)
        backPlate.position = SCNVector3(Float(0), Float(dims.h * 0.14), Float(dims.len * 0.46))
        rig.slideNode.addChildNode(backPlate)

        rig.recoilPivot.addChildNode(rig.slideNode)

        // 4) Top Picatinny rail teeth
        let railBaseGeo = SCNBox(width: dims.w * 0.42, height: 0.008, length: dims.len * 0.72, chamferRadius: 0.001)
        railBaseGeo.materials = [darkSteelMat]
        let railBase = SCNNode(geometry: railBaseGeo)
        railBase.position = SCNVector3(Float(0), Float(dims.h * 0.53), Float(-dims.len * 0.06))
        rig.recoilPivot.addChildNode(railBase)

        let tickCount = blaster.category == .pistol ? 5 : 9
        for i in 0..<tickCount {
            let t = CGFloat(i) / CGFloat(max(1, tickCount - 1))
            let zPos = Float(-dims.len * 0.36 + t * dims.len * 0.54)
            let tickGeo = SCNBox(width: dims.w * 0.46, height: 0.006, length: 0.010, chamferRadius: 0.001)
            tickGeo.materials = [frameMat]
            let tickNode = SCNNode(geometry: tickGeo)
            tickNode.position = SCNVector3(Float(0), Float(dims.h * 0.57), zPos)
            rig.recoilPivot.addChildNode(tickNode)
        }

        // 5) Barrel & Emitter (customizable via Gunsmith)
        let barrelZ = Float(-dims.len * 0.50 - dims.barrelLen * 0.42)
        if blaster.id == "warthog" {
            // Double-barrel shotgun
            for side in [-1.0, 1.0] {
                let bGeo = SCNCylinder(radius: dims.barrelR * 0.72, height: dims.barrelLen)
                bGeo.materials = [darkSteelMat]
                let bNode = SCNNode(geometry: bGeo)
                bNode.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
                bNode.position = SCNVector3(Float(side * Double(dims.barrelR * 0.85)), Float(dims.h * 0.14), barrelZ)
                rig.recoilPivot.addChildNode(bNode)
            }
        } else {
            let bGeo = SCNCylinder(radius: dims.barrelR, height: dims.barrelLen)
            bGeo.materials = [darkSteelMat]
            let bNode = SCNNode(geometry: bGeo)
            bNode.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            bNode.position = SCNVector3(Float(0), Float(dims.h * 0.16), barrelZ)
            rig.recoilPivot.addChildNode(bNode)
        }

        let muzzleZ = Float(-dims.len * 0.50 - dims.barrelLen * 0.90)
        // Emitter tip style
        if customization.emitterId == "emit_suppress" {
            let supGeo = SCNCylinder(radius: dims.barrelR * 1.48, height: dims.barrelLen * 0.65)
            supGeo.materials = [frameMat]
            let sup = SCNNode(geometry: supGeo)
            sup.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            sup.position = SCNVector3(Float(0), Float(dims.h * 0.16), muzzleZ)
            rig.recoilPivot.addChildNode(sup)
        } else if customization.emitterId == "emit_plasma" || customization.emitterId == "emit_apex" {
            let ringGeo = SCNTorus(ringRadius: dims.barrelR * 1.38, pipeRadius: 0.004)
            ringGeo.materials = [glowMat]
            let ring = SCNNode(geometry: ringGeo)
            ring.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            ring.position = SCNVector3(Float(0), Float(dims.h * 0.16), muzzleZ)
            rig.recoilPivot.addChildNode(ring)
        } else if blaster.fireMode == .rocket {
            let coneGeo = SCNCone(topRadius: dims.barrelR * 1.45, bottomRadius: dims.barrelR * 1.15, height: 0.055)
            coneGeo.materials = [accentMat]
            let cone = SCNNode(geometry: coneGeo)
            cone.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            cone.position = SCNVector3(Float(0), Float(dims.h * 0.16), muzzleZ)
            rig.recoilPivot.addChildNode(cone)
        } else {
            let crownGeo = SCNTorus(ringRadius: dims.barrelR * 1.08, pipeRadius: 0.003)
            crownGeo.materials = [accentMat]
            let crown = SCNNode(geometry: crownGeo)
            crown.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            crown.position = SCNVector3(Float(0), Float(dims.h * 0.16), muzzleZ)
            rig.recoilPivot.addChildNode(crown)
        }

        // 6) Clean Underslung Cell & Optional Foregrip (no floating hands!)
        let cellScale: CGFloat = customization.cellId == "cell_overdrive" ? 1.25 : (customization.cellId == "cell_ext" ? 1.15 : 1.0)
        let cellGeo = SCNBox(width: dims.w * 0.62, height: 0.022 * cellScale, length: dims.len * 0.28, chamferRadius: 0.004)
        cellGeo.materials = [darkSteelMat]
        let cellNode = SCNNode(geometry: cellGeo)
        cellNode.position = SCNVector3(Float(0), Float(-dims.h * 0.52), Float(-dims.len * 0.10))
        rig.recoilPivot.addChildNode(cellNode)

        let cellGlow = SCNBox(width: dims.w * 0.66, height: 0.005, length: dims.len * 0.20, chamferRadius: 0.001)
        cellGlow.materials = [glowMat]
        let cellGlowNode = SCNNode(geometry: cellGlow)
        cellGlowNode.position = SCNVector3(Float(0), Float(-dims.h * 0.52), Float(-dims.len * 0.10))
        rig.recoilPivot.addChildNode(cellGlowNode)

        if customization.gripId == "grip_angled" || customization.gripId == "grip_carbon" {
            let foreGeo = SCNBox(width: 0.024, height: 0.050, length: 0.036, chamferRadius: 0.005)
            foreGeo.materials = [customization.gripId == "grip_carbon" ? frameMat : darkSteelMat]
            let fore = SCNNode(geometry: foreGeo)
            fore.eulerAngles = SCNVector3(Float(customization.gripId == "grip_angled" ? 0.52 : 0.14), Float(0), Float(0))
            fore.position = SCNVector3(Float(0), Float(-dims.h * 0.62), Float(-dims.len * 0.28))
            rig.recoilPivot.addChildNode(fore)
        }

        // 7) Transparent Glass Optic with Glowing Reticle Dot/Ring
        buildOptic(id: customization.opticId, dims: dims, frameMat: darkSteelMat, glowMat: glowMat, rig: rig)

        // 8) Tactical Laser Box & Forward Beam
        if customization.laserId != "laser_off" {
            let boxGeo = SCNBox(width: 0.018, height: 0.018, length: 0.052, chamferRadius: 0.003)
            boxGeo.materials = [darkSteelMat]
            let laserBox = SCNNode(geometry: boxGeo)
            laserBox.position = SCNVector3(Float(dims.w * 0.62), Float(-dims.h * 0.06), Float(-dims.len * 0.30))
            rig.recoilPivot.addChildNode(laserBox)

            let beamLen: CGFloat = forPreview ? 0.45 : 3.2
            let beamHexVal: UInt64 = customization.laserId == "laser_tac" ? 0x16A35B : (customization.laserId == "laser_dual" ? 0xF5B700 : 0xFF3B52)
            let beamMat = SCNMaterial()
            beamMat.lightingModel = .constant
            beamMat.diffuse.contents = UIColor(hex: beamHexVal, alpha: 0.62)
            beamMat.emission.contents = UIColor(hex: beamHexVal, alpha: 0.90)
            let beamGeo = SCNCylinder(radius: 0.0018, height: beamLen)
            beamGeo.materials = [beamMat]
            rig.laserBeamNode.geometry = beamGeo
            rig.laserBeamNode.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            rig.laserBeamNode.position = SCNVector3(Float(dims.w * 0.62), Float(-dims.h * 0.06), Float(-dims.len * 0.30) - Float(beamLen * 0.5))
            rig.recoilPivot.addChildNode(rig.laserBeamNode)
        }

        // 9) Swaying Charm
        if customization.charmId != "charm_none" {
            let charmColorHex = GunsmithCatalog.item(id: customization.charmId)?.colorHex ?? 0xF5B700
            let charmMat = makePbrMaterial(color: UIColor(hex: charmColorHex), metalness: 0.9, roughness: 0.18, emission: UIColor(hex: charmColorHex))
            let ring = SCNNode(geometry: SCNTorus(ringRadius: 0.007, pipeRadius: 0.0016))
            ring.geometry?.materials = [darkSteelMat]
            let gem = SCNNode(geometry: SCNOctahedron(radius: 0.011))
            gem.geometry?.materials = [charmMat]
            gem.position = SCNVector3(Float(0), Float(-0.018), Float(0))
            rig.charmNode.addChildNode(ring)
            rig.charmNode.addChildNode(gem)
            rig.charmNode.position = SCNVector3(Float(-dims.w * 0.62), Float(dims.h * 0.04), Float(dims.len * 0.16))
            rig.recoilPivot.addChildNode(rig.charmNode)
        }

        // 10) Muzzle Anchor, Multi-Ray Additive Star Flash & Light
        rig.muzzleNode.position = SCNVector3(Float(0), Float(dims.h * 0.16), muzzleZ - Float(0.03))
        rig.recoilPivot.addChildNode(rig.muzzleNode)

        let flashMat = SCNMaterial()
        flashMat.lightingModel = .constant
        flashMat.diffuse.contents = UIColor(hex: beamHex, alpha: 0.96)
        flashMat.emission.contents = UIColor.white
        flashMat.blendMode = .add
        flashMat.isDoubleSided = true

        let auraMat = SCNMaterial()
        auraMat.lightingModel = .constant
        auraMat.diffuse.contents = UIColor(hex: beamHex, alpha: 0.70)
        auraMat.emission.contents = UIColor(hex: beamHex)
        auraMat.blendMode = .add
        auraMat.isDoubleSided = true

        for rotZ in [Float(0), Float.pi / 4, -Float.pi / 4] {
            let ray = SCNNode(geometry: SCNPlane(width: 0.18, height: 0.045))
            ray.geometry?.materials = [flashMat]
            ray.eulerAngles = SCNVector3(Float(0), Float(0), rotZ)
            rig.muzzleFlashNode.addChildNode(ray)
        }
        let fSide = SCNNode(geometry: SCNPlane(width: 0.16, height: 0.14))
        fSide.geometry?.materials = [auraMat]
        fSide.eulerAngles = SCNVector3(Float(0), Float.pi / 2, Float(0))
        let fCore = SCNNode(geometry: SCNSphere(radius: 0.034))
        fCore.geometry?.materials = [flashMat]
        let fRing = SCNNode(geometry: SCNTorus(ringRadius: 0.052, pipeRadius: 0.005))
        fRing.geometry?.materials = [auraMat]
        fRing.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))

        rig.muzzleFlashNode.addChildNode(fSide)
        rig.muzzleFlashNode.addChildNode(fCore)
        rig.muzzleFlashNode.addChildNode(fRing)
        rig.muzzleFlashNode.opacity = 0
        rig.muzzleNode.addChildNode(rig.muzzleFlashNode)

        rig.muzzleLight.type = .omni
        rig.muzzleLight.color = UIColor(hex: beamHex)
        rig.muzzleLight.intensity = 0
        rig.muzzleLight.attenuationEndDistance = 2.6
        rig.muzzleNode.light = rig.muzzleLight

        // 11) Tactical Armored First-Person Hand & Foregrip System (in live AR battle only)
        if showHands && !forPreview {
            buildTacticalHandsNode(blaster: blaster, dims: dims, glowMat: glowMat, rig: rig)
            rig.recoilPivot.addChildNode(rig.handsRoot)
        }

        return rig
    }

    private static func buildTacticalHandsNode(
        blaster: BlasterItem,
        dims: (w: CGFloat, h: CGFloat, len: CGFloat, barrelLen: CGFloat, barrelR: CGFloat),
        glowMat: SCNMaterial,
        rig: WeaponRig
    ) {
        let gloveMat = makePbrMaterial(color: UIColor(hex: 0x151A24), metalness: 0.28, roughness: 0.65)
        let armorMat = makePbrMaterial(color: UIColor(hex: 0x2B3445), metalness: 0.62, roughness: 0.34)
        let forearmMat = makePbrMaterial(color: UIColor(hex: 0x1A212E), metalness: 0.35, roughness: 0.55)

        // Pistol grip frame attached below rear receiver
        let gripGeo = SCNBox(width: dims.w * 0.72, height: 0.088, length: 0.044, chamferRadius: 0.008)
        gripGeo.materials = [armorMat]
        let gripNode = SCNNode(geometry: gripGeo)
        gripNode.eulerAngles = SCNVector3(Float(-0.24), Float(0), Float(0))
        gripNode.position = SCNVector3(Float(0), Float(-dims.h * 0.78), Float(dims.len * 0.28))
        rig.handsRoot.addChildNode(gripNode)

        // Right Armored Trigger Hand + Forearm
        let rightPalm = SCNNode(geometry: SCNBox(width: dims.w * 1.18, height: 0.056, length: 0.068, chamferRadius: 0.012))
        rightPalm.geometry?.materials = [gloveMat]
        rightPalm.position = SCNVector3(Float(dims.w * 0.16), Float(-dims.h * 0.76), Float(dims.len * 0.27))
        rig.handsRoot.addChildNode(rightPalm)

        let rightArmor = SCNNode(geometry: SCNBox(width: dims.w * 0.88, height: 0.022, length: 0.054, chamferRadius: 0.006))
        rightArmor.geometry?.materials = [armorMat]
        rightArmor.position = SCNVector3(Float(dims.w * 0.32), Float(-dims.h * 0.62), Float(dims.len * 0.27))
        rig.handsRoot.addChildNode(rightArmor)

        for f in 0..<3 {
            let finger = SCNNode(geometry: SCNCylinder(radius: 0.0085, height: dims.w * 1.15))
            finger.geometry?.materials = [gloveMat]
            finger.eulerAngles = SCNVector3(Float(0), Float(0), Float.pi / 2)
            finger.position = SCNVector3(Float(-dims.w * 0.08), Float(-dims.h * 0.72) - Float(f) * 0.018, Float(dims.len * 0.22))
            rig.handsRoot.addChildNode(finger)
        }

        let rightArm = SCNNode(geometry: SCNCylinder(radius: 0.028, height: 0.26))
        rightArm.geometry?.materials = [forearmMat]
        rightArm.eulerAngles = SCNVector3(Float(1.12), Float(-0.22), Float(0.28))
        rightArm.position = SCNVector3(Float(0.065), Float(-0.115), Float(dims.len * 0.56))
        rig.handsRoot.addChildNode(rightArm)

        let cuff = SCNNode(geometry: SCNTorus(ringRadius: 0.030, pipeRadius: 0.0032))
        cuff.geometry?.materials = [glowMat]
        cuff.eulerAngles = SCNVector3(Float(1.12), Float(-0.22), Float(0.28))
        cuff.position = SCNVector3(Float(0.032), Float(-0.075), Float(dims.len * 0.38))
        rig.handsRoot.addChildNode(cuff)

        // Left Tactical Support Glove + Forearm (foregrip for rifles/SMGs/shotguns, cupped grip for pistols)
        let supportZ = blaster.category == .pistol ? Float(dims.len * 0.22) : Float(-dims.len * 0.26)
        let supportY = blaster.category == .pistol ? Float(-dims.h * 1.05) : Float(-dims.h * 0.62)
        let supportX = blaster.category == .pistol ? Float(-dims.w * 0.14) : Float(-dims.w * 0.22)

        let leftPalm = SCNNode(geometry: SCNBox(width: dims.w * 1.05, height: 0.044, length: 0.062, chamferRadius: 0.011))
        leftPalm.geometry?.materials = [gloveMat]
        leftPalm.position = SCNVector3(supportX, supportY, supportZ)
        rig.handsRoot.addChildNode(leftPalm)

        let leftGuard = SCNNode(geometry: SCNBox(width: dims.w * 0.72, height: 0.016, length: 0.052, chamferRadius: 0.005))
        leftGuard.geometry?.materials = [armorMat]
        leftGuard.position = SCNVector3(supportX - Float(dims.w * 0.28), supportY, supportZ)
        rig.handsRoot.addChildNode(leftGuard)

        let leftArm = SCNNode(geometry: SCNCylinder(radius: 0.026, height: 0.28))
        leftArm.geometry?.materials = [forearmMat]
        leftArm.eulerAngles = SCNVector3(Float(1.06), Float(0.42), Float(-0.34))
        leftArm.position = SCNVector3(Float(-0.095), Float(-0.125), supportZ + Float(0.16))
        rig.handsRoot.addChildNode(leftArm)
    }

    private static func buildOptic(
        id: String,
        dims: (w: CGFloat, h: CGFloat, len: CGFloat, barrelLen: CGFloat, barrelR: CGFloat),
        frameMat: SCNMaterial,
        glowMat: SCNMaterial,
        rig: WeaponRig
    ) {
        let baseY = Float(dims.h * 0.58)
        let baseZ = Float(dims.len * 0.08)

        if id == "optic_iron" {
            // Clean dual rear glow-pip iron sights
            for side in [-1.0, 1.0] {
                let post = SCNNode(geometry: SCNBox(width: 0.006, height: 0.016, length: 0.012, chamferRadius: 0.001))
                post.geometry?.materials = [frameMat]
                post.position = SCNVector3(Float(side * 0.014), baseY + 0.008, baseZ + 0.08)
                rig.recoilPivot.addChildNode(post)

                let dot = SCNNode(geometry: SCNSphere(radius: 0.0024))
                dot.geometry?.materials = [glowMat]
                dot.position = SCNVector3(Float(side * 0.014), baseY + 0.013, baseZ + 0.087)
                rig.recoilPivot.addChildNode(dot)
            }
            let frontPost = SCNNode(geometry: SCNBox(width: 0.005, height: 0.020, length: 0.010, chamferRadius: 0.001))
            frontPost.geometry?.materials = [glowMat]
            frontPost.position = SCNVector3(Float(0), baseY + 0.010, Float(-dims.len * 0.40))
            rig.recoilPivot.addChildNode(frontPost)
            return
        }

        let isLong = id == "optic_scout" || id == "optic_thermal"
        let glassMat = SCNMaterial()
        glassMat.lightingModel = .physicallyBased
        glassMat.diffuse.contents = id == "optic_thermal" ? UIColor(hex: 0x1A2B3C, alpha: 0.28) : UIColor(hex: 0x99E6FF, alpha: 0.16)
        glassMat.roughness.contents = 0.06
        glassMat.metalness.contents = 0.15
        glassMat.isDoubleSided = true

        if isLong {
            let tube = SCNNode(geometry: SCNCylinder(radius: 0.021, height: 0.14))
            tube.geometry?.materials = [frameMat]
            tube.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            tube.position = SCNVector3(Float(0), baseY + 0.026, baseZ)
            rig.recoilPivot.addChildNode(tube)

            let lens = SCNNode(geometry: SCNCylinder(radius: 0.017, height: 0.003))
            lens.geometry?.materials = [glassMat]
            lens.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            lens.position = SCNVector3(Float(0), baseY + 0.026, baseZ + 0.069)
            rig.recoilPivot.addChildNode(lens)
        } else {
            // Open reflex/holo hood frame
            let hoodW: CGFloat = id == "optic_holo" ? 0.044 : 0.036
            let hoodH: CGFloat = id == "optic_holo" ? 0.032 : 0.026
            let base = SCNNode(geometry: SCNBox(width: hoodW, height: 0.010, length: 0.044, chamferRadius: 0.002))
            base.geometry?.materials = [frameMat]
            base.position = SCNVector3(Float(0), baseY + 0.004, baseZ)
            rig.recoilPivot.addChildNode(base)

            for side in [-1.0, 1.0] {
                let wall = SCNNode(geometry: SCNBox(width: 0.004, height: hoodH, length: 0.038, chamferRadius: 0.001))
                wall.geometry?.materials = [frameMat]
                wall.position = SCNVector3(Float(side * Double(hoodW * 0.46)), baseY + Float(hoodH * 0.56), baseZ)
                rig.recoilPivot.addChildNode(wall)
            }
            let top = SCNNode(geometry: SCNBox(width: hoodW, height: 0.004, length: 0.038, chamferRadius: 0.001))
            top.geometry?.materials = [frameMat]
            top.position = SCNVector3(Float(0), baseY + Float(hoodH * 1.06), baseZ)
            rig.recoilPivot.addChildNode(top)

            let glass = SCNNode(geometry: SCNPlane(width: hoodW * 0.84, height: hoodH * 0.84))
            glass.geometry?.materials = [glassMat]
            glass.position = SCNVector3(Float(0), baseY + Float(hoodH * 0.56), baseZ)
            rig.recoilPivot.addChildNode(glass)
        }

        // Holographic reticle inside glass
        let reticleColorHex: UInt64 = id == "optic_reddot" ? 0xFF3B52 : (id == "optic_holo" ? 0x00E5FF : 0xF5B700)
        let retMat = SCNMaterial()
        retMat.lightingModel = .constant
        retMat.diffuse.contents = UIColor(hex: reticleColorHex)
        retMat.emission.contents = UIColor(hex: reticleColorHex)
        let dot = SCNNode(geometry: SCNSphere(radius: 0.0022))
        dot.geometry?.materials = [retMat]
        dot.position = SCNVector3(Float(0), baseY + Float(isLong ? 0.026 : 0.017), baseZ + (isLong ? 0.071 : 0.002))
        rig.opticReticleNode.addChildNode(dot)
        if id == "optic_holo" {
            let ring = SCNNode(geometry: SCNTorus(ringRadius: 0.0075, pipeRadius: 0.0009))
            ring.geometry?.materials = [retMat]
            ring.eulerAngles = SCNVector3(Float.pi / 2, Float(0), Float(0))
            ring.position = dot.position
            rig.opticReticleNode.addChildNode(ring)
        }
        rig.recoilPivot.addChildNode(rig.opticReticleNode)
    }

    private static func makePbrMaterial(
        color: UIColor,
        metalness: CGFloat,
        roughness: CGFloat,
        emission: UIColor? = nil
    ) -> SCNMaterial {
        let m = SCNMaterial()
        m.lightingModel = .physicallyBased
        m.diffuse.contents = color
        m.metalness.contents = metalness
        m.roughness.contents = roughness
        if let em = emission {
            m.emission.contents = em
            m.emission.intensity = 0.55
        }
        return m
    }
}

// Helper gem geometry for charm
private extension SCNGeometry {
    static func octahedronGeometry(radius: CGFloat) -> SCNGeometry {
        let r = Float(radius)
        let vertices: [SCNVector3] = [
            SCNVector3(0, r, 0),
            SCNVector3(r, 0, 0),
            SCNVector3(0, 0, r),
            SCNVector3(-r, 0, 0),
            SCNVector3(0, 0, -r),
            SCNVector3(0, -r, 0)
        ]
        let indices: [Int32] = [
            0, 2, 1,  0, 1, 4,  0, 4, 3,  0, 3, 2,
            5, 1, 2,  5, 4, 1,  5, 3, 4,  5, 2, 3
        ]
        let src = SCNGeometrySource(vertices: vertices)
        let elm = SCNGeometryElement(indices: indices, primitiveType: .triangles)
        return SCNGeometry(sources: [src], elements: [elm])
    }
}

private func SCNOctahedron(radius: CGFloat) -> SCNGeometry {
    SCNGeometry.octahedronGeometry(radius: radius)
}

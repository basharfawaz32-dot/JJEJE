import Foundation
import SceneKit
import UIKit

struct WeaponRig {
    let root: SCNNode
    let muzzleFlash: SCNNode
    let muzzleLight: SCNLight
    let muzzleTip: SCNNode
    let laserBeam: SCNNode?
    let charmNode: SCNNode?
    let cellGlowColor: UIColor
}

struct DroneRig {
    let root: SCNNode
    let shieldNode: SCNNode?
    let eyeNode: SCNNode
    let chassisMaterials: [SCNMaterial]
}

enum Scene3DBuilders {

    // MARK: - Materials

    static func pbrMaterial(color: UIColor, metalness: CGFloat = 0.45, roughness: CGFloat = 0.38, emission: UIColor? = nil, emissionIntensity: CGFloat = 0.0, transparency: CGFloat = 1.0) -> SCNMaterial {
        let mat = SCNMaterial()
        mat.lightingModel = .physicallyBased
        mat.diffuse.contents = color
        mat.metalness.contents = metalness
        mat.roughness.contents = roughness
        mat.transparency = transparency
        if let em = emission, emissionIntensity > 0 {
            mat.emission.contents = em
            mat.emission.intensity = emissionIntensity
        }
        return mat
    }

    static func emissiveMaterial(color: UIColor, transparency: CGFloat = 1.0, doubleSided: Bool = false) -> SCNMaterial {
        let mat = SCNMaterial()
        mat.lightingModel = .constant
        mat.diffuse.contents = color
        mat.emission.contents = color
        mat.transparency = transparency
        mat.isDoubleSided = doubleSided
        return mat
    }

    // MARK: - First-Person 3D Weapon Rig (pointing along -Z)

    static func buildWeapon(blaster: BlasterItem, custom: BlasterCustomization) -> WeaponRig {
        let root = SCNNode()
        root.name = "weapon_root"

        let finishItem = GunsmithCatalog.item(byId: custom.finishId)
        let primaryHex: UInt32 = finishItem?.colorHex ?? 0xFAF8F4
        let accentHex: UInt32 = finishItem?.accentHex ?? 0xD31F3C
        let isMatte = custom.finishId == "finish_carbon"
        let isGold = custom.finishId == "finish_gold"

        let bodyMat = pbrMaterial(
            color: UIColor(hex: primaryHex),
            metalness: isGold ? 0.92 : (isMatte ? 0.25 : 0.42),
            roughness: isGold ? 0.22 : (isMatte ? 0.62 : 0.32)
        )
        let darkMetalMat = pbrMaterial(
            color: UIColor(hex: 0x1A1F29),
            metalness: 0.72,
            roughness: 0.35
        )
        let accentMat = pbrMaterial(
            color: UIColor(hex: accentHex),
            metalness: isGold ? 0.95 : 0.55,
            roughness: 0.28,
            emission: UIColor(hex: accentHex),
            emissionIntensity: 0.12
        )
        let beamColor = UIColor(hex: blaster.beamColorHex)
        let glowMat = emissiveMaterial(color: beamColor)
        let gloveMat = pbrMaterial(color: UIColor(hex: 0x15181F), metalness: 0.12, roughness: 0.78)
        let gloveAccentMat = pbrMaterial(color: UIColor(hex: accentHex), metalness: 0.35, roughness: 0.5)

        // Category-based dimensions
        let bodyW: CGFloat
        let bodyH: CGFloat
        let bodyL: CGFloat
        let barrelLen: CGFloat
        let barrelRad: CGFloat
        let hasStock: Bool
        let hasHandguard: Bool

        switch blaster.category {
        case .pistol:
            bodyW = 0.044; bodyH = 0.056; bodyL = 0.20; barrelLen = 0.08; barrelRad = 0.011; hasStock = false; hasHandguard = false
        case .smg:
            bodyW = 0.052; bodyH = 0.068; bodyL = 0.28; barrelLen = 0.12; barrelRad = 0.012; hasStock = true; hasHandguard = true
        case .rifle:
            bodyW = 0.054; bodyH = 0.072; bodyL = 0.38; barrelLen = 0.20; barrelRad = 0.012; hasStock = true; hasHandguard = true
        case .shotgun:
            bodyW = 0.066; bodyH = 0.076; bodyL = 0.36; barrelLen = 0.18; barrelRad = 0.019; hasStock = true; hasHandguard = true
        case .heavy:
            bodyW = 0.084; bodyH = 0.092; bodyL = 0.42; barrelLen = blaster.fireMode == .rocket ? 0.24 : 0.22; barrelRad = blaster.fireMode == .rocket ? 0.036 : 0.018; hasStock = true; hasHandguard = true
        }

        // Main Receiver
        let receiverGeo = SCNBox(width: bodyW, height: bodyH, length: bodyL, chamferRadius: 0.008)
        receiverGeo.materials = [bodyMat]
        let receiver = SCNNode(geometry: receiverGeo)
        receiver.position = SCNVector3(0, 0, -bodyL * 0.42)
        root.addChildNode(receiver)

        // Side accent armor stripes
        let stripeGeo = SCNBox(width: bodyW + 0.005, height: 0.013, length: bodyL * 0.68, chamferRadius: 0.003)
        stripeGeo.materials = [accentMat]
        let stripe = SCNNode(geometry: stripeGeo)
        stripe.position = SCNVector3(0, 0.008, -bodyL * 0.44)
        root.addChildNode(stripe)

        // Top Picatinny Rail
        let railGeo = SCNBox(width: bodyW * 0.62, height: 0.012, length: bodyL * 0.86, chamferRadius: 0.002)
        railGeo.materials = [darkMetalMat]
        let rail = SCNNode(geometry: railGeo)
        rail.position = SCNVector3(0, bodyH * 0.5 + 0.005, -bodyL * 0.42)
        root.addChildNode(rail)

        // Handguard / Forend
        if hasHandguard {
            let hgGeo = SCNBox(width: bodyW * 0.92, height: bodyH * 0.72, length: barrelLen * 0.75, chamferRadius: 0.007)
            hgGeo.materials = [darkMetalMat]
            let hg = SCNNode(geometry: hgGeo)
            hg.position = SCNVector3(0, 0.002, -bodyL * 0.92 - barrelLen * 0.25)
            root.addChildNode(hg)

            // Vented energy strip inside handguard
            let ventGeo = SCNBox(width: bodyW * 0.96, height: 0.009, length: barrelLen * 0.55, chamferRadius: 0.002)
            ventGeo.materials = [glowMat]
            let vent = SCNNode(geometry: ventGeo)
            vent.position = SCNVector3(0, 0.006, -bodyL * 0.92 - barrelLen * 0.25)
            root.addChildNode(vent)
        }

        // Barrel (or twin barrel for warthog / heavy)
        let barrelZ = Float(-bodyL * 0.92 - barrelLen * 0.55)
        let isTwin = blaster.id == "warthog" || blaster.id == "mammoth"
        if isTwin {
            for dx in [-0.018, 0.018] {
                let bGeo = SCNCylinder(radius: barrelRad * 0.72, height: barrelLen)
                bGeo.materials = [darkMetalMat]
                let bNode = SCNNode(geometry: bGeo)
                bNode.eulerAngles.x = Float.pi / 2
                bNode.position = SCNVector3(Float(dx), 0.010, barrelZ)
                root.addChildNode(bNode)
            }
        } else {
            let bGeo = SCNCylinder(radius: barrelRad, height: barrelLen)
            bGeo.materials = [darkMetalMat]
            let bNode = SCNNode(geometry: bGeo)
            bNode.eulerAngles.x = Float.pi / 2
            bNode.position = SCNVector3(0, 0.010, barrelZ)
            root.addChildNode(bNode)
        }

        // Rear Stock
        if hasStock {
            let stGeo = SCNBox(width: bodyW * 0.78, height: bodyH * 0.85, length: 0.14, chamferRadius: 0.008)
            stGeo.materials = [darkMetalMat]
            let stock = SCNNode(geometry: stGeo)
            stock.position = SCNVector3(0, -0.012, 0.06)
            root.addChildNode(stock)
        }

        // Rear Pistol Grip
        let pGripGeo = SCNBox(width: 0.036, height: 0.10, length: 0.046, chamferRadius: 0.007)
        pGripGeo.materials = [darkMetalMat]
        let pGrip = SCNNode(geometry: pGripGeo)
        pGrip.eulerAngles.x = 0.28
        pGrip.position = SCNVector3(0, -bodyH * 0.5 - 0.042, -0.02)
        root.addChildNode(pGrip)

        // First-Person Armored Right Hand gripping rear handle (Light Wars AR tactical hold)
        let handNode = SCNNode()
        handNode.position = SCNVector3(0.010, -bodyH * 0.5 - 0.046, -0.012)
        let palmGeo = SCNBox(width: 0.056, height: 0.070, length: 0.064, chamferRadius: 0.018)
        palmGeo.materials = [gloveMat]
        handNode.addChildNode(SCNNode(geometry: palmGeo))
        let knuckleGeo = SCNBox(width: 0.058, height: 0.016, length: 0.050, chamferRadius: 0.006)
        knuckleGeo.materials = [gloveAccentMat]
        let knuckle = SCNNode(geometry: knuckleGeo)
        knuckle.position = SCNVector3(0.004, 0.020, -0.016)
        handNode.addChildNode(knuckle)
        let wristGeo = SCNCylinder(radius: 0.030, height: 0.13)
        wristGeo.materials = [gloveMat]
        let wrist = SCNNode(geometry: wristGeo)
        wrist.eulerAngles = SCNVector3(Float.pi / 2 + 0.22, 0, -0.15)
        wrist.position = SCNVector3(0.018, -0.030, 0.075)
        handNode.addChildNode(wrist)
        root.addChildNode(handNode)

        // Magazine / Energy Cell (Slot: CELL)
        let cellItem = GunsmithCatalog.item(byId: custom.cellId)
        let cellColor = UIColor(hex: cellItem?.colorHex ?? blaster.beamColorHex)
        let isExtCell = custom.cellId == "cell_ext" || custom.cellId == "cell_overdrive"
        let magH: CGFloat = isExtCell ? 0.115 : 0.082
        let magGeo = SCNBox(width: bodyW * 0.62, height: magH, length: 0.048, chamferRadius: 0.005)
        magGeo.materials = [darkMetalMat]
        let mag = SCNNode(geometry: magGeo)
        mag.position = SCNVector3(0, -bodyH * 0.5 - magH * 0.42, -bodyL * 0.62)
        mag.eulerAngles.x = -0.18
        root.addChildNode(mag)

        // Glowing side energy strips
        let cellGlowMat = emissiveMaterial(color: cellItem?.id == "cell_cryo" ? UIColor(hex: 0x00E5FF) : beamColor)
        let cellStripGeo = SCNBox(width: bodyW + 0.008, height: 0.012, length: 0.056, chamferRadius: 0.003)
        cellStripGeo.materials = [cellGlowMat]
        let cellStrip = SCNNode(geometry: cellStripGeo)
        cellStrip.position = SCNVector3(0, -bodyH * 0.14, -bodyL * 0.58)
        root.addChildNode(cellStrip)

        if custom.cellId == "cell_overdrive" {
            let goldRingGeo = SCNTorus(ringRadius: 0.028, pipeRadius: 0.004)
            goldRingGeo.materials = [emissiveMaterial(color: UIColor(hex: 0xFFC83D))]
            let gRing = SCNNode(geometry: goldRingGeo)
            gRing.eulerAngles.z = Float.pi / 2
            gRing.position = SCNVector3(0, -bodyH * 0.05, -bodyL * 0.62)
            root.addChildNode(gRing)
        } else if custom.cellId == "cell_cryo" {
            let cryoMat = emissiveMaterial(color: cellColor)
            let cryoGeo = SCNCylinder(radius: 0.010, height: 0.075)
            cryoGeo.materials = [cryoMat]
            let cryo = SCNNode(geometry: cryoGeo)
            cryo.eulerAngles.x = Float.pi / 2
            cryo.position = SCNVector3(Float(bodyW * 0.55), -0.010, Float(-bodyL * 0.60))
            root.addChildNode(cryo)
        }

        // Optic (Slot: OPTIC)
        let opticY = Float(bodyH * 0.5 + 0.016)
        let opticZ = Float(-bodyL * 0.36)
        switch custom.opticId {
        case "optic_reddot":
            let base = SCNNode(geometry: SCNBox(width: 0.030, height: 0.010, length: 0.044, chamferRadius: 0.002))
            base.geometry?.materials = [darkMetalMat]
            base.position = SCNVector3(0, opticY, opticZ)
            root.addChildNode(base)
            let hood = SCNNode(geometry: SCNBox(width: 0.032, height: 0.026, length: 0.006, chamferRadius: 0.002))
            hood.geometry?.materials = [pbrMaterial(color: UIColor(hex: 0x1A222E), transparency: 0.45)]
            hood.position = SCNVector3(0, opticY + 0.016, opticZ)
            root.addChildNode(hood)
            let dot = SCNNode(geometry: SCNSphere(radius: 0.0038))
            dot.geometry?.materials = [emissiveMaterial(color: UIColor(hex: 0xFF2A4F))]
            dot.position = SCNVector3(0, opticY + 0.016, opticZ + 0.004)
            root.addChildNode(dot)

        case "optic_holo":
            let housing = SCNNode(geometry: SCNBox(width: 0.040, height: 0.032, length: 0.056, chamferRadius: 0.004))
            housing.geometry?.materials = [darkMetalMat]
            housing.position = SCNVector3(0, opticY + 0.010, opticZ)
            root.addChildNode(housing)
            let lens = SCNNode(geometry: SCNBox(width: 0.030, height: 0.020, length: 0.004, chamferRadius: 0.002))
            lens.geometry?.materials = [emissiveMaterial(color: UIColor(hex: 0x00D4FF), transparency: 0.28)]
            lens.position = SCNVector3(0, opticY + 0.012, opticZ - 0.026)
            root.addChildNode(lens)
            let ring = SCNNode(geometry: SCNTorus(ringRadius: 0.007, pipeRadius: 0.0014))
            ring.geometry?.materials = [emissiveMaterial(color: UIColor(hex: 0x00E5FF))]
            ring.eulerAngles.x = Float.pi / 2
            ring.position = SCNVector3(0, opticY + 0.012, opticZ - 0.010)
            root.addChildNode(ring)

        case "optic_scout":
            let scope = SCNNode(geometry: SCNCylinder(radius: 0.016, height: 0.145))
            scope.geometry?.materials = [darkMetalMat]
            scope.eulerAngles.x = Float.pi / 2
            scope.position = SCNVector3(0, opticY + 0.020, opticZ - 0.01)
            root.addChildNode(scope)
            let glowLens = SCNNode(geometry: SCNCylinder(radius: 0.013, height: 0.006))
            glowLens.geometry?.materials = [emissiveMaterial(color: UIColor(hex: 0xA855F7), transparency: 0.78)]
            glowLens.eulerAngles.x = Float.pi / 2
            glowLens.position = SCNVector3(0, opticY + 0.020, opticZ - 0.082)
            root.addChildNode(glowLens)

        case "optic_thermal":
            let box = SCNNode(geometry: SCNBox(width: 0.044, height: 0.038, length: 0.095, chamferRadius: 0.005))
            box.geometry?.materials = [pbrMaterial(color: UIColor(hex: 0x241F14), metalness: 0.7, roughness: 0.3)]
            box.position = SCNVector3(0, opticY + 0.018, opticZ - 0.01)
            root.addChildNode(box)
            let lens = SCNNode(geometry: SCNCylinder(radius: 0.014, height: 0.008))
            lens.geometry?.materials = [emissiveMaterial(color: UIColor(hex: 0xFFB703))]
            lens.eulerAngles.x = Float.pi / 2
            lens.position = SCNVector3(0, opticY + 0.018, opticZ - 0.058)
            root.addChildNode(lens)

        default: // optic_iron
            let rear = SCNNode(geometry: SCNBox(width: 0.024, height: 0.014, length: 0.014, chamferRadius: 0.002))
            rear.geometry?.materials = [darkMetalMat]
            rear.position = SCNVector3(0, opticY + 0.002, -0.06)
            root.addChildNode(rear)
            let front = SCNNode(geometry: SCNBox(width: 0.006, height: 0.016, length: 0.008, chamferRadius: 0.001))
            front.geometry?.materials = [emissiveMaterial(color: beamColor)]
            front.position = SCNVector3(0, opticY + 0.003, Float(-bodyL * 0.85))
            root.addChildNode(front)
        }

        // Emitter / Suppressor (Slot: EMITTER)
        var muzzleZ = barrelZ - Float(barrelLen * 0.5)
        switch custom.emitterId {
        case "emit_suppress":
            let sup = SCNNode(geometry: SCNCylinder(radius: barrelRad * 1.45, height: 0.13))
            sup.geometry?.materials = [pbrMaterial(color: UIColor(hex: 0x162229), metalness: 0.8, roughness: 0.35)]
            sup.eulerAngles.x = Float.pi / 2
            sup.position = SCNVector3(0, 0.010, muzzleZ - 0.06)
            root.addChildNode(sup)
            muzzleZ -= 0.125
        case "emit_focus":
            let cone = SCNNode(geometry: SCNCone(topRadius: barrelRad * 0.9, bottomRadius: barrelRad * 1.75, height: 0.06))
            cone.geometry?.materials = [accentMat]
            cone.eulerAngles.x = -Float.pi / 2
            cone.position = SCNVector3(0, 0.010, muzzleZ - 0.025)
            root.addChildNode(cone)
            muzzleZ -= 0.055
        case "emit_plasma":
            let core = SCNNode(geometry: SCNCylinder(radius: barrelRad * 1.6, height: 0.075))
            core.geometry?.materials = [emissiveMaterial(color: UIColor(hex: 0xA855F7), transparency: 0.88)]
            core.eulerAngles.x = Float.pi / 2
            core.position = SCNVector3(0, 0.010, muzzleZ - 0.032)
            root.addChildNode(core)
            muzzleZ -= 0.07
        case "emit_apex":
            let apex = SCNNode(geometry: SCNBox(width: barrelRad * 3.4, height: barrelRad * 3.2, length: 0.08, chamferRadius: 0.005))
            apex.geometry?.materials = [pbrMaterial(color: UIColor(hex: 0xF5B700), metalness: 0.95, roughness: 0.18, emission: UIColor(hex: 0xF5B700), emissionIntensity: 0.25)]
            apex.position = SCNVector3(0, 0.010, muzzleZ - 0.036)
            root.addChildNode(apex)
            muzzleZ -= 0.076
        default:
            let cap = SCNNode(geometry: SCNCylinder(radius: barrelRad * 1.25, height: 0.024))
            cap.geometry?.materials = [accentMat]
            cap.eulerAngles.x = Float.pi / 2
            cap.position = SCNVector3(0, 0.010, muzzleZ - 0.008)
            root.addChildNode(cap)
            muzzleZ -= 0.02
        }

        // Foregrip (Slot: GRIP)
        if blaster.category != .pistol && custom.gripId != "grip_std" {
            let gripZ = Float(-bodyL * 0.86)
            let gripMat = pbrMaterial(
                color: UIColor(hex: custom.gripId == "grip_angled" ? 0x0B4F8A : (custom.gripId == "grip_carbon" ? 0x1D222B : 0x242934)),
                metalness: custom.gripId == "grip_carbon" ? 0.55 : 0.2,
                roughness: 0.55
            )
            let fgGeo = SCNBox(width: 0.028, height: custom.gripId == "grip_angled" ? 0.048 : 0.085, length: 0.034, chamferRadius: 0.006)
            fgGeo.materials = [gripMat]
            let fg = SCNNode(geometry: fgGeo)
            let fgOffsetY = Float(-bodyH * 0.5) - (custom.gripId == "grip_angled" ? Float(0.022) : Float(0.040))
            fg.position = SCNVector3(0, fgOffsetY, gripZ)
            fg.eulerAngles.x = custom.gripId == "grip_angled" ? -0.58 : -0.10
            root.addChildNode(fg)

            // Support left-hand silhouette holding the foregrip
            let leftHand = SCNNode(geometry: SCNBox(width: 0.050, height: 0.052, length: 0.054, chamferRadius: 0.016))
            leftHand.geometry?.materials = [gloveMat]
            leftHand.position = SCNVector3(-0.014, Float(-bodyH * 0.5) - 0.032, gripZ)
            root.addChildNode(leftHand)
        }

        // Laser Module & Live 3D Laser Sight Beam (Slot: LASER)
        var laserBeamNode: SCNNode? = nil
        if custom.laserId != "laser_off" {
            let laserHex: UInt32
            switch custom.laserId {
            case "laser_lock": laserHex = 0xFF2A4F
            case "laser_dual": laserHex = 0xFFC83D
            default: laserHex = 0x22C574
            }
            let laserColor = UIColor(hex: laserHex)
            let modX = Float(bodyW * 0.5 + 0.012)
            let modZ = Float(-bodyL * 0.72)

            let modNode = SCNNode(geometry: SCNBox(width: 0.020, height: 0.020, length: 0.056, chamferRadius: 0.004))
            modNode.geometry?.materials = [darkMetalMat]
            modNode.position = SCNVector3(modX, 0.004, modZ)
            root.addChildNode(modNode)

            let diode = SCNNode(geometry: SCNSphere(radius: 0.005))
            diode.geometry?.materials = [emissiveMaterial(color: laserColor)]
            diode.position = SCNVector3(modX, 0.004, modZ - 0.028)
            root.addChildNode(diode)

            // Live 3D Laser Sight beam shooting forward along -Z
            let beamContainer = SCNNode()
            let beamLen: CGFloat = 6.0
            let offsets: [Float] = custom.laserId == "laser_dual" ? [-0.008, 0.008] : [0]
            for offY in offsets {
                let lGeo = SCNCylinder(radius: 0.0014, height: beamLen)
                lGeo.materials = [emissiveMaterial(color: laserColor, transparency: 0.52)]
                let lNode = SCNNode(geometry: lGeo)
                lNode.eulerAngles.x = Float.pi / 2
                lNode.position = SCNVector3(modX, 0.004 + offY, modZ - 0.028 - Float(beamLen * 0.5))
                beamContainer.addChildNode(lNode)
            }
            root.addChildNode(beamContainer)
            laserBeamNode = beamContainer
        }

        // Swaying 3D Weapon Charm (Slot: CHARM)
        var charmNodeOut: SCNNode? = nil
        if custom.charmId != "charm_none" {
            let charmItem = GunsmithCatalog.item(byId: custom.charmId)
            let charmColor = UIColor(hex: charmItem?.colorHex ?? 0x0088FF)
            let anchor = SCNNode()
            anchor.position = SCNVector3(Float(-bodyW * 0.5 - 0.010), 0.0, Float(-bodyL * 0.28))
            let ring = SCNNode(geometry: SCNTorus(ringRadius: 0.008, pipeRadius: 0.0018))
            ring.geometry?.materials = [pbrMaterial(color: UIColor(hex: 0xFFC83D), metalness: 0.9, roughness: 0.2)]
            anchor.addChildNode(ring)

            let badgeGeo: SCNGeometry
            switch custom.charmId {
            case "charm_bolt": badgeGeo = SCNCone(topRadius: 0.002, bottomRadius: 0.011, height: 0.028)
            case "charm_star": badgeGeo = SCNPyramid(width: 0.022, height: 0.024, length: 0.022)
            case "charm_crown": badgeGeo = SCNCylinder(radius: 0.014, height: 0.016)
            default: badgeGeo = SCNBox(width: 0.018, height: 0.024, length: 0.006, chamferRadius: 0.003)
            }
            badgeGeo.materials = [pbrMaterial(color: charmColor, metalness: 0.85, roughness: 0.22, emission: charmColor, emissionIntensity: 0.25)]
            let badge = SCNNode(geometry: badgeGeo)
            badge.position = SCNVector3(0, -0.022, 0)
            anchor.addChildNode(badge)

            let swayL = SCNAction.rotateTo(x: 0.08, y: 0, z: 0.22, duration: 0.85)
            swayL.timingMode = .easeInEaseOut
            let swayR = SCNAction.rotateTo(x: -0.08, y: 0, z: -0.22, duration: 0.85)
            swayR.timingMode = .easeInEaseOut
            anchor.runAction(SCNAction.repeatForever(SCNAction.sequence([swayL, swayR])))

            root.addChildNode(anchor)
            charmNodeOut = anchor
        }

        // Muzzle Tip & Flash
        let muzzleTip = SCNNode()
        muzzleTip.position = SCNVector3(0, 0.010, muzzleZ)
        root.addChildNode(muzzleTip)

        let muzzleFlash = SCNNode()
        muzzleFlash.position = SCNVector3(0, 0.010, muzzleZ - 0.04)
        muzzleFlash.opacity = 0.0
        for rot in [Float(0), Float.pi / 4, Float.pi / 2] {
            let pGeo = SCNPlane(width: 0.14, height: 0.042)
            pGeo.materials = [emissiveMaterial(color: beamColor, transparency: 0.92, doubleSided: true)]
            let pNode = SCNNode(geometry: pGeo)
            pNode.eulerAngles.z = rot
            muzzleFlash.addChildNode(pNode)
        }
        let coreFlash = SCNNode(geometry: SCNSphere(radius: 0.028))
        coreFlash.geometry?.materials = [emissiveMaterial(color: .white, transparency: 0.95)]
        muzzleFlash.addChildNode(coreFlash)

        let muzzleLight = SCNLight()
        muzzleLight.type = .omni
        muzzleLight.color = beamColor
        muzzleLight.intensity = 0
        muzzleLight.attenuationEndDistance = 2.6
        muzzleFlash.light = muzzleLight
        root.addChildNode(muzzleFlash)

        return WeaponRig(
            root: root,
            muzzleFlash: muzzleFlash,
            muzzleLight: muzzleLight,
            muzzleTip: muzzleTip,
            laserBeam: laserBeamNode,
            charmNode: charmNodeOut,
            cellGlowColor: beamColor
        )
    }

    // MARK: - 3D Room Drones (5 Classes + 11 Bosses)

    static func buildDrone(
        droneClass: DroneClass,
        isBoss: Bool,
        bossIndex: Int,
        hasShield: Bool,
        accentHex: UInt32,
        eyeHex: UInt32
    ) -> DroneRig {
        let root = SCNNode()
        let scale: Float = isBoss ? 1.65 : (droneClass == .bulwark ? 1.18 : (droneClass == .scout ? 0.88 : 1.0))
        root.scale = SCNVector3(scale, scale, scale)

        let armorMat = pbrMaterial(color: UIColor(hex: isBoss ? 0x1A1E28 : 0x222938), metalness: 0.78, roughness: 0.28)
        let accentMat = pbrMaterial(
            color: UIColor(hex: accentHex),
            metalness: 0.65,
            roughness: 0.25,
            emission: UIColor(hex: accentHex),
            emissionIntensity: isBoss ? 0.45 : 0.28
        )
        let eyeMat = emissiveMaterial(color: UIColor(hex: eyeHex))
        let rotorMat = emissiveMaterial(color: UIColor(hex: accentHex), transparency: 0.55, doubleSided: true)

        // Central Hull
        let hullGeo: SCNGeometry
        if isBoss {
            hullGeo = SCNBox(width: 0.56, height: 0.30, length: 0.44, chamferRadius: 0.08)
        } else if droneClass == .hunter {
            hullGeo = SCNPyramid(width: 0.34, height: 0.20, length: 0.36)
        } else {
            hullGeo = SCNSphere(radius: 0.19)
        }
        hullGeo.materials = [armorMat]
        let hull = SCNNode(geometry: hullGeo)
        if droneClass == .hunter && !isBoss {
            hull.eulerAngles.x = -Float.pi / 2
        }
        root.addChildNode(hull)

        // Trim collar / armored belt
        let beltGeo = SCNTorus(ringRadius: isBoss ? 0.31 : 0.19, pipeRadius: isBoss ? 0.028 : 0.018)
        beltGeo.materials = [accentMat]
        let belt = SCNNode(geometry: beltGeo)
        root.addChildNode(belt)

        // Glowing Visor Eye(s) facing camera (+Z toward player when lookAt applied)
        let eyeNode = SCNNode()
        if isBoss {
            for dx in [-0.13, 0.0, 0.13] {
                let eGeo = SCNBox(width: dx == 0 ? 0.14 : 0.07, height: 0.045, length: 0.03, chamferRadius: 0.01)
                eGeo.materials = [eyeMat]
                let e = SCNNode(geometry: eGeo)
                e.position = SCNVector3(Float(dx), 0.03, 0.22)
                eyeNode.addChildNode(e)
            }
            // Crown horns scaling with bossIndex
            let hornCount = min(4, 2 + (bossIndex / 4))
            for i in 0..<hornCount {
                let t = Float(i) / Float(max(1, hornCount - 1)) - 0.5
                let hornHeight = CGFloat(0.18 + Float(bossIndex) * 0.008)
                let horn = SCNNode(geometry: SCNCone(topRadius: 0.006, bottomRadius: 0.042, height: hornHeight))
                horn.geometry?.materials = [accentMat]
                horn.position = SCNVector3(t * 0.38, 0.22, 0.02)
                horn.eulerAngles.z = -t * 0.55
                root.addChildNode(horn)
            }
            // Twin side plasma cannons
            for side in [-1.0, 1.0] {
                let pod = SCNNode(geometry: SCNCylinder(radius: 0.055, height: 0.36))
                pod.geometry?.materials = [armorMat]
                pod.eulerAngles.x = Float.pi / 2
                pod.position = SCNVector3(Float(side * 0.36), -0.08, 0.12)
                root.addChildNode(pod)

                let tip = SCNNode(geometry: SCNSphere(radius: 0.038))
                tip.geometry?.materials = [eyeMat]
                tip.position = SCNVector3(Float(side * 0.36), -0.08, 0.30)
                root.addChildNode(tip)
            }
        } else {
            let eGeo = SCNBox(width: 0.16, height: 0.046, length: 0.04, chamferRadius: 0.016)
            eGeo.materials = [eyeMat]
            let e = SCNNode(geometry: eGeo)
            e.position = SCNVector3(0, 0.02, 0.17)
            eyeNode.addChildNode(e)
        }
        root.addChildNode(eyeNode)

        // Class-specific wings/shoulders/sniper barrel
        if droneClass == .striker && !isBoss {
            let barrel = SCNNode(geometry: SCNCylinder(radius: 0.018, height: 0.38))
            barrel.geometry?.materials = [armorMat]
            barrel.eulerAngles.x = Float.pi / 2
            barrel.position = SCNVector3(0, -0.10, 0.20)
            root.addChildNode(barrel)
        } else if droneClass == .bulwark && !isBoss {
            for side in [-1.0, 1.0] {
                let shoulder = SCNNode(geometry: SCNBox(width: 0.08, height: 0.22, length: 0.22, chamferRadius: 0.02))
                shoulder.geometry?.materials = [accentMat]
                shoulder.position = SCNVector3(Float(side * 0.24), 0.02, 0)
                root.addChildNode(shoulder)
            }
        } else if droneClass == .hunter && !isBoss {
            for side in [-1.0, 1.0] {
                let wing = SCNNode(geometry: SCNBox(width: 0.28, height: 0.025, length: 0.18, chamferRadius: 0.008))
                wing.geometry?.materials = [accentMat]
                wing.position = SCNVector3(Float(side * 0.24), 0.0, -0.04)
                wing.eulerAngles.z = Float(side * -0.28)
                root.addChildNode(wing)
            }
        }

        // Spinning Quad-Rotors (or Twin Heavy Turbines for Boss)
        let rotorPositions: [SCNVector3] = isBoss ? [
            SCNVector3(-0.46, 0.12, 0),
            SCNVector3(0.46, 0.12, 0)
        ] : [
            SCNVector3(-0.24, 0.10, 0.16),
            SCNVector3(0.24, 0.10, 0.16),
            SCNVector3(-0.24, 0.10, -0.16),
            SCNVector3(0.24, 0.10, -0.16)
        ]

        for pos in rotorPositions {
            let shroud = SCNNode(geometry: SCNTorus(ringRadius: isBoss ? 0.14 : 0.085, pipeRadius: isBoss ? 0.018 : 0.010))
            shroud.geometry?.materials = [armorMat]
            shroud.position = pos
            root.addChildNode(shroud)

            let blade = SCNNode(geometry: SCNBox(width: isBoss ? 0.25 : 0.15, height: 0.006, length: 0.022, chamferRadius: 0.002))
            blade.geometry?.materials = [rotorMat]
            blade.position = pos
            blade.runAction(SCNAction.repeatForever(SCNAction.rotateBy(x: 0, y: CGFloat.pi * 2, z: 0, duration: isBoss ? 0.18 : 0.12)))
            root.addChildNode(blade)
        }

        // Energy Shield Dome
        var shieldNodeOut: SCNNode? = nil
        if hasShield {
            let sRadius: CGFloat = isBoss ? 0.50 : 0.31
            let sGeo = SCNSphere(radius: sRadius)
            let sMat = emissiveMaterial(color: UIColor(hex: isBoss ? 0x00E5FF : 0x22C574), transparency: 0.22, doubleSided: true)
            sGeo.materials = [sMat]
            let sNode = SCNNode(geometry: sGeo)
            let pulseUp = SCNAction.scale(to: 1.04, duration: 0.7)
            let pulseDown = SCNAction.scale(to: 0.96, duration: 0.7)
            sNode.runAction(SCNAction.repeatForever(SCNAction.sequence([pulseUp, pulseDown])))
            root.addChildNode(sNode)
            shieldNodeOut = sNode
        }

        return DroneRig(
            root: root,
            shieldNode: shieldNodeOut,
            eyeNode: eyeNode,
            chassisMaterials: [armorMat, accentMat]
        )
    }

    // MARK: - 3D Room Drops (PATCH & L-Bucks)

    static func buildDrop(type: RoomDropType) -> SCNNode {
        let root = SCNNode()
        let color = UIColor(hex: type.colorHex)
        let mat = emissiveMaterial(color: color, transparency: 0.95)

        if type == .patch {
            let vBar = SCNNode(geometry: SCNBox(width: 0.08, height: 0.22, length: 0.06, chamferRadius: 0.015))
            vBar.geometry?.materials = [mat]
            let hBar = SCNNode(geometry: SCNBox(width: 0.22, height: 0.08, length: 0.06, chamferRadius: 0.015))
            hBar.geometry?.materials = [mat]
            root.addChildNode(vBar)
            root.addChildNode(hBar)
        } else {
            let coin = SCNNode(geometry: SCNCylinder(radius: 0.11, height: 0.036))
            coin.geometry?.materials = [pbrMaterial(color: color, metalness: 0.95, roughness: 0.16, emission: color, emissionIntensity: 0.45)]
            coin.eulerAngles.x = Float.pi / 2
            root.addChildNode(coin)
        }

        let halo = SCNNode(geometry: SCNTorus(ringRadius: 0.18, pipeRadius: 0.008))
        halo.geometry?.materials = [emissiveMaterial(color: color, transparency: 0.55)]
        root.addChildNode(halo)

        root.runAction(SCNAction.repeatForever(SCNAction.rotateBy(x: 0, y: CGFloat.pi * 2, z: 0, duration: 2.2)))
        return root
    }

    // MARK: - Orbiting Companion Helper Drone

    static func buildCompanionDrone() -> SCNNode {
        let root = SCNNode()
        let goldMat = pbrMaterial(color: UIColor(hex: 0xFFC83D), metalness: 0.92, roughness: 0.2, emission: UIColor(hex: 0xFFC83D), emissionIntensity: 0.35)
        let eyeMat = emissiveMaterial(color: UIColor(hex: 0x00E5FF))

        let core = SCNNode(geometry: SCNSphere(radius: 0.10))
        core.geometry?.materials = [goldMat]
        root.addChildNode(core)

        let ring = SCNNode(geometry: SCNTorus(ringRadius: 0.15, pipeRadius: 0.012))
        ring.geometry?.materials = [eyeMat]
        ring.runAction(SCNAction.repeatForever(SCNAction.rotateBy(x: CGFloat.pi * 2, y: CGFloat.pi * 2, z: 0, duration: 1.8)))
        root.addChildNode(ring)

        return root
    }
}

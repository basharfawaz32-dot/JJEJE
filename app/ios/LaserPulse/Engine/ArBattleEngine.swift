import SwiftUI
import SceneKit
import ARKit
import CoreMotion
import ImageIO

// MARK: - Battle Controller (Shared Bridge Between SwiftUI HUD & ARKit 3D Blaster)

final class ArBattleController: ObservableObject {
    fileprivate weak var coordinator: ArLanBattleView.Coordinator?

    func triggerShot(blaster: BlasterItem) {
        coordinator?.playShotFX(blaster: blaster)
    }

    func setAds(_ enabled: Bool) {
        coordinator?.setAds(enabled)
    }

    func setInspect(_ enabled: Bool) {
        coordinator?.setInspect(enabled)
    }

    func setReloading(_ reloading: Bool) {
        coordinator?.setReloading(reloading)
    }

    func resetWeapon() {
        coordinator?.rebuildWeapon()
    }
}

// MARK: - ARKit 360° Live LAN Battle View (Vision Real-Person Detection + Upgraded 3D Combat VFX)

struct ArLanBattleView: UIViewRepresentable {
    let blaster: BlasterItem
    let customization: BlasterCustomization
    let cameraEnabled: Bool
    let gyroEnabled: Bool
    let isAds: Bool
    let inspectActive: Bool
    let isReloading: Bool
    let controller: ArBattleController
    var onPersonSightUpdated: ((PersonSightResult) -> Void)? = nil

    func makeCoordinator() -> Coordinator {
        Coordinator(parent: self)
    }

    func makeUIView(context: Context) -> ARSCNView {
        let view = ARSCNView(frame: .zero)
        view.autoenablesDefaultLighting = true
        view.automaticallyUpdatesLighting = true
        view.antialiasingMode = .multisampling2X
        view.backgroundColor = UIColor(hex: 0x0D1117)
        view.session.delegate = context.coordinator

        let scene = SCNScene()
        view.scene = scene

        let keyLight = SCNNode()
        keyLight.light = SCNLight()
        keyLight.light?.type = .directional
        keyLight.light?.intensity = 1150
        keyLight.light?.color = UIColor.white
        keyLight.eulerAngles = SCNVector3(Float(-0.65), Float(0.45), Float(0))
        scene.rootNode.addChildNode(keyLight)

        let fillLight = SCNNode()
        fillLight.light = SCNLight()
        fillLight.light?.type = .ambient
        fillLight.light?.intensity = 520
        fillLight.light?.color = UIColor(hex: 0xDFE7F5)
        scene.rootNode.addChildNode(fillLight)

        if let camNode = view.pointOfView {
            camNode.addChildNode(context.coordinator.weaponAnchor)
        }

        context.coordinator.arView = view
        controller.coordinator = context.coordinator
        context.coordinator.rebuildWeapon()
        context.coordinator.configureSession(cameraEnabled: cameraEnabled)
        context.coordinator.startMotion(enabled: gyroEnabled)
        return view
    }

    func updateUIView(_ uiView: ARSCNView, context: Context) {
        let coord = context.coordinator
        let oldId = coord.currentBlasterId
        let oldCustom = coord.currentCustomization
        coord.parent = self
        controller.coordinator = coord
        if oldId != blaster.id || oldCustom != customization {
            coord.rebuildWeapon()
        }
        coord.setAds(isAds)
        coord.setInspect(inspectActive)
        coord.setReloading(isReloading)
        coord.configureSession(cameraEnabled: cameraEnabled)
    }

    static func dismantleUIView(_ uiView: ARSCNView, coordinator: Coordinator) {
        coordinator.stopAll()
        uiView.session.delegate = nil
        uiView.session.pause()
    }

    final class Coordinator: NSObject, ARSessionDelegate {
        var parent: ArLanBattleView
        weak var arView: ARSCNView?
        let weaponAnchor = SCNNode()
        var weaponRig: WeaponRig?
        var currentBlasterId: String = ""
        var currentCustomization: BlasterCustomization = BlasterCustomization()

        var currentInterfaceOrientation: UIInterfaceOrientation = .landscapeRight
        private let orientationLock = NSLock()

        private var sessionRunning = false
        private var lastCameraEnabled: Bool?
        private var adsTarget = false
        private var inspectTarget = false
        private var reloadingTarget = false
        private let motion = CMMotionManager()

        private let visionQueue = DispatchQueue(label: "com.laserpulse.arvision", qos: .userInitiated)
        private var isVisionBusy = false
        private var lastVisionMs: TimeInterval = 0

        // Default hip-fire vs ADS center alignment
        private let hipPos = SCNVector3(Float(0.0), Float(-0.19), Float(-0.46))
        private let adsPos = SCNVector3(Float(0.0), Float(-0.105), Float(-0.34))
        private let reloadPos = SCNVector3(Float(0.04), Float(-0.28), Float(-0.44))

        init(parent: ArLanBattleView) {
            self.parent = parent
            super.init()
            weaponAnchor.position = hipPos
            refreshInterfaceOrientation()
        }

        func refreshInterfaceOrientation() {
            let uiOri = UIApplication.shared.connectedScenes
                .compactMap { ($0 as? UIWindowScene)?.interfaceOrientation }
                .first ?? .landscapeRight
            orientationLock.lock()
            currentInterfaceOrientation = uiOri
            orientationLock.unlock()
        }

        // MARK: - Live ARSession Vision Body + Outfit Recognition

        func session(_ session: ARSession, didUpdate frame: ARFrame) {
            guard parent.cameraEnabled else { return }
            let now = CFAbsoluteTimeGetCurrent()
            guard !isVisionBusy, (now - lastVisionMs) >= 0.16 else { return }
            isVisionBusy = true
            lastVisionMs = now

            let pixelBuffer = frame.capturedImage
            orientationLock.lock()
            let uiOri = currentInterfaceOrientation
            orientationLock.unlock()
            let orientation = VisionOutfitTracker.cgOrientation(for: uiOri, isFrontCamera: false)

            visionQueue.async { [weak self] in
                let analyzed = VisionOutfitTracker.analyzeFrame(
                    pixelBuffer: pixelBuffer,
                    orientation: orientation,
                    includeFace: true,
                    isCaptureModal: false
                )
                DispatchQueue.main.async {
                    guard let self = self else { return }
                    self.isVisionBusy = false
                    self.refreshInterfaceOrientation()
                    self.parent.onPersonSightUpdated?(analyzed.sight)
                }
            }
        }

        func configureSession(cameraEnabled: Bool) {
            guard let view = arView else { return }
            if lastCameraEnabled == cameraEnabled { return }
            lastCameraEnabled = cameraEnabled
            if cameraEnabled && ARWorldTrackingConfiguration.isSupported {
                let config = ARWorldTrackingConfiguration()
                config.worldAlignment = .gravity
                view.session.run(config, options: [.resetTracking])
                sessionRunning = true
            } else {
                view.session.pause()
                sessionRunning = false
                view.scene.background.contents = UIColor(hex: 0x0D1117)
                DispatchQueue.main.async { [weak self] in
                    self?.parent.onPersonSightUpdated?(PersonSightResult())
                }
            }
        }

        func startMotion(enabled: Bool) {
            guard enabled, motion.isDeviceMotionAvailable else { return }
            motion.deviceMotionUpdateInterval = 1.0 / 30.0
            motion.startDeviceMotionUpdates(to: .main) { [weak self] data, _ in
                guard let self = self, let d = data, !self.inspectTarget else { return }
                let swayX = Float(max(-0.014, min(0.014, d.rotationRate.y * 0.008)))
                let swayY = Float(max(-0.010, min(0.010, d.rotationRate.x * 0.006)))
                self.weaponRig?.charmNode.eulerAngles.z = Float(max(-0.45, min(0.45, d.gravity.x * 0.4 + d.rotationRate.y * 0.08)))
                if !self.adsTarget && !self.reloadingTarget {
                    self.weaponAnchor.eulerAngles.z = -swayX * 1.4
                    self.weaponAnchor.eulerAngles.x = swayY * 0.9
                }
            }
        }

        func stopAll() {
            motion.stopDeviceMotionUpdates()
        }

        func rebuildWeapon() {
            weaponRig?.root.removeFromParentNode()
            let rig = Scene3DBuilders.buildWeapon(
                blaster: parent.blaster,
                customization: parent.customization,
                forPreview: false,
                showHands: true
            )
            weaponAnchor.addChildNode(rig.root)
            weaponRig = rig
            currentBlasterId = parent.blaster.id
            currentCustomization = parent.customization
            applyPose(animated: false)
        }

        func setAds(_ enabled: Bool) {
            guard adsTarget != enabled else { return }
            adsTarget = enabled
            applyPose(animated: true)
        }

        func setInspect(_ enabled: Bool) {
            guard inspectTarget != enabled else { return }
            inspectTarget = enabled
            guard let rig = weaponRig else { return }
            rig.root.removeAction(forKey: "inspect_spin")
            rig.handsRoot.runAction(SCNAction.fadeOpacity(to: enabled ? 0.0 : 1.0, duration: 0.2))
            if enabled {
                let lift = SCNAction.move(to: SCNVector3(Float(0), Float(-0.04), Float(-0.56)), duration: 0.25)
                let spin = SCNAction.repeatForever(SCNAction.rotateBy(x: 0, y: CGFloat.pi * 2, z: 0, duration: 4.2))
                rig.root.runAction(lift, forKey: "inspect_pos")
                rig.root.runAction(spin, forKey: "inspect_spin")
            } else {
                let back = SCNAction.move(to: SCNVector3(Float(0), Float(0), Float(0)), duration: 0.22)
                let zeroRot = SCNAction.rotateTo(x: 0, y: 0, z: 0, duration: 0.22, usesShortestUnitArc: true)
                rig.root.runAction(SCNAction.group([back, zeroRot]), forKey: "inspect_pos")
            }
        }

        func setReloading(_ reloading: Bool) {
            guard reloadingTarget != reloading else { return }
            reloadingTarget = reloading
            applyPose(animated: true)
        }

        private func applyPose(animated: Bool) {
            let targetPos: SCNVector3
            let targetRot: SCNVector3
            if reloadingTarget {
                targetPos = reloadPos
                targetRot = SCNVector3(Float(-0.42), Float(0.32), Float(-0.28))
            } else if adsTarget {
                targetPos = adsPos
                targetRot = SCNVector3(Float(0), Float(0), Float(0))
            } else {
                targetPos = hipPos
                targetRot = SCNVector3(Float(0.02), Float(0), Float(0))
            }
            if animated {
                let m = SCNAction.move(to: targetPos, duration: 0.16)
                m.timingMode = .easeOut
                let r = SCNAction.rotateTo(x: CGFloat(targetRot.x), y: CGFloat(targetRot.y), z: CGFloat(targetRot.z), duration: 0.16, usesShortestUnitArc: true)
                weaponAnchor.runAction(SCNAction.group([m, r]), forKey: "pose")
            } else {
                weaponAnchor.position = targetPos
                weaponAnchor.eulerAngles = targetRot
            }
        }

        func playShotFX(blaster: BlasterItem) {
            guard let rig = weaponRig else { return }
            let kick = Float(min(0.065, max(0.020, blaster.recoilKick * 0.040)))
            let kickRot = CGFloat(min(0.16, max(0.04, blaster.recoilKick * 0.095)))

            // Recoil kick + return
            let back = SCNAction.move(to: SCNVector3(Float(0), Float(kick * 0.35), kick), duration: 0.045)
            let tiltUp = SCNAction.rotateTo(x: kickRot, y: 0, z: 0, duration: 0.045)
            let fwd = SCNAction.move(to: SCNVector3(Float(0), Float(0), Float(0)), duration: 0.12)
            fwd.timingMode = .easeOut
            let tiltBack = SCNAction.rotateTo(x: 0, y: 0, z: 0, duration: 0.12)
            rig.recoilPivot.removeAction(forKey: "recoil")
            rig.recoilPivot.runAction(SCNAction.sequence([SCNAction.group([back, tiltUp]), SCNAction.group([fwd, tiltBack])]), forKey: "recoil")

            // Axial slide blowback
            let sBack = SCNAction.moveBy(x: 0, y: 0, z: 0.036, duration: 0.03)
            let sFwd = SCNAction.move(to: SCNVector3(Float(0), Float(0), Float(0)), duration: 0.09)
            rig.slideNode.removeAction(forKey: "slide")
            rig.slideNode.runAction(SCNAction.sequence([sBack, sFwd]), forKey: "slide")

            // Multi-ray muzzle flash burst
            rig.muzzleFlashNode.removeAction(forKey: "flash")
            rig.muzzleFlashNode.scale = SCNVector3(Float(0.90), Float(0.90), Float(0.90))
            rig.muzzleFlashNode.eulerAngles.z = Float.random(in: 0...(Float.pi * 2))
            let show = SCNAction.fadeOpacity(to: 1.0, duration: 0.01)
            let grow = SCNAction.scale(to: 1.45, duration: 0.05)
            let hide = SCNAction.fadeOpacity(to: 0.0, duration: 0.075)
            rig.muzzleFlashNode.runAction(SCNAction.sequence([SCNAction.group([show, grow]), hide]), forKey: "flash")

            // Weak-capture the SCNLight class instance
            let light = rig.muzzleLight
            light.intensity = 1200
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.065) { [weak light] in
                light?.intensity = 0
            }

            // Upgraded weapon-specific projectile VFX
            spawnProjectiles(from: rig.muzzleNode, blaster: blaster)
        }

        private func spawnProjectiles(from muzzle: SCNNode, blaster: BlasterItem) {
            guard let scene = arView?.scene else { return }
            let hex = blaster.bulletHex

            if blaster.fireMode == .rocket {
                spawnRocket(from: muzzle, scene: scene, hex: hex)
                return
            }

            let isSniper = blaster.id == "longbow" || blaster.id == "kestrel" || blaster.id == "volt"
            if isSniper {
                spawnSniperRailBeam(from: muzzle, scene: scene, hex: hex)
                return
            }

            let pelletCount = max(1, min(6, blaster.pelletCount))
            for i in 0..<pelletCount {
                let spreadX = pelletCount > 1 ? Float.random(in: -0.65...0.65) : Float(0)
                let spreadY = pelletCount > 1 ? Float.random(in: -0.45...0.45) : Float(0)
                spawnPlasmaBolt(
                    from: muzzle,
                    scene: scene,
                    hex: hex,
                    spreadX: spreadX,
                    spreadY: spreadY,
                    radius: pelletCount > 1 ? 0.0065 : 0.010,
                    length: pelletCount > 1 ? 0.24 : 0.42,
                    delaySec: Double(i) * 0.005
                )
            }
        }

        private func spawnPlasmaBolt(
            from muzzle: SCNNode,
            scene: SCNScene,
            hex: UInt64,
            spreadX: Float,
            spreadY: Float,
            radius: CGFloat,
            length: CGFloat,
            delaySec: Double
        ) {
            let start = muzzle.worldPosition
            let forwardNode = SCNNode()
            forwardNode.position = SCNVector3(spreadX, spreadY, Float(-12))
            muzzle.addChildNode(forwardNode)
            let end = forwardNode.worldPosition
            forwardNode.removeFromParentNode()

            let root = SCNNode()
            root.position = start
            root.look(at: end, up: SCNVector3(Float(0), Float(1), Float(0)), localFront: SCNVector3(Float(0), Float(1), Float(0)))

            let glowMat = SCNMaterial()
            glowMat.lightingModel = .constant
            glowMat.diffuse.contents = UIColor(hex: hex, alpha: 0.55)
            glowMat.emission.contents = UIColor(hex: hex)
            glowMat.blendMode = .add

            let outer = SCNNode(geometry: SCNCapsule(capRadius: radius * 1.9, height: length * 1.08))
            outer.geometry?.materials = [glowMat]
            root.addChildNode(outer)

            let coreMat = SCNMaterial()
            coreMat.lightingModel = .constant
            coreMat.diffuse.contents = UIColor.white
            coreMat.emission.contents = UIColor.white
            coreMat.blendMode = .add

            let core = SCNNode(geometry: SCNCapsule(capRadius: radius * 0.72, height: length))
            core.geometry?.materials = [coreMat]
            root.addChildNode(core)

            scene.rootNode.addChildNode(root)
            let wait = SCNAction.wait(duration: delaySec)
            let move = SCNAction.move(to: end, duration: 0.13)
            let remove = SCNAction.removeFromParentNode()
            root.runAction(SCNAction.sequence([wait, move, remove]))
        }

        private func spawnSniperRailBeam(from muzzle: SCNNode, scene: SCNScene, hex: UInt64) {
            let start = muzzle.worldPosition
            let midNode = SCNNode()
            midNode.position = SCNVector3(Float(0), Float(0), Float(-6.5))
            muzzle.addChildNode(midNode)
            let mid = midNode.worldPosition
            midNode.removeFromParentNode()

            let endNode = SCNNode()
            endNode.position = SCNVector3(Float(0), Float(0), Float(-13.0))
            muzzle.addChildNode(endNode)
            let end = endNode.worldPosition
            endNode.removeFromParentNode()

            let beamRoot = SCNNode()
            beamRoot.position = mid
            beamRoot.look(at: end, up: SCNVector3(Float(0), Float(1), Float(0)), localFront: SCNVector3(Float(0), Float(1), Float(0)))

            let outerMat = SCNMaterial()
            outerMat.lightingModel = .constant
            outerMat.diffuse.contents = UIColor(hex: hex, alpha: 0.45)
            outerMat.emission.contents = UIColor(hex: hex)
            outerMat.blendMode = .add

            let outerCyl = SCNNode(geometry: SCNCylinder(radius: 0.024, height: 13.0))
            outerCyl.geometry?.materials = [outerMat]
            beamRoot.addChildNode(outerCyl)

            let innerMat = SCNMaterial()
            innerMat.lightingModel = .constant
            innerMat.diffuse.contents = UIColor.white
            innerMat.emission.contents = UIColor.white
            innerMat.blendMode = .add

            let innerCyl = SCNNode(geometry: SCNCylinder(radius: 0.007, height: 13.0))
            innerCyl.geometry?.materials = [innerMat]
            beamRoot.addChildNode(innerCyl)

            // Shockwave ring at muzzle
            let ringMat = SCNMaterial()
            ringMat.lightingModel = .constant
            ringMat.diffuse.contents = UIColor(hex: hex, alpha: 0.8)
            ringMat.emission.contents = UIColor.white
            ringMat.blendMode = .add
            let ring = SCNNode(geometry: SCNTorus(ringRadius: 0.04, pipeRadius: 0.005))
            ring.geometry?.materials = [ringMat]
            ring.position = start
            ring.look(at: end, up: SCNVector3(Float(0), Float(1), Float(0)), localFront: SCNVector3(Float(0), Float(1), Float(0)))
            ring.eulerAngles.x += Float.pi / 2

            scene.rootNode.addChildNode(beamRoot)
            scene.rootNode.addChildNode(ring)

            beamRoot.runAction(SCNAction.sequence([
                SCNAction.fadeOut(duration: 0.24),
                SCNAction.removeFromParentNode()
            ]))
            ring.runAction(SCNAction.sequence([
                SCNAction.group([SCNAction.scale(to: 2.8, duration: 0.16), SCNAction.fadeOut(duration: 0.16)]),
                SCNAction.removeFromParentNode()
            ]))
        }

        private func spawnRocket(from muzzle: SCNNode, scene: SCNScene, hex: UInt64) {
            let start = muzzle.worldPosition
            let endNode = SCNNode()
            endNode.position = SCNVector3(Float(0), Float(0), Float(-10))
            muzzle.addChildNode(endNode)
            let end = endNode.worldPosition
            endNode.removeFromParentNode()

            let rocketRoot = SCNNode()
            rocketRoot.position = start
            rocketRoot.look(at: end, up: SCNVector3(Float(0), Float(1), Float(0)), localFront: SCNVector3(Float(0), Float(1), Float(0)))

            let bodyMat = SCNMaterial()
            bodyMat.lightingModel = .physicallyBased
            bodyMat.diffuse.contents = UIColor(hex: 0x2B303A)
            bodyMat.metalness.contents = 0.8
            let body = SCNNode(geometry: SCNCylinder(radius: 0.022, height: 0.18))
            body.geometry?.materials = [bodyMat]
            rocketRoot.addChildNode(body)

            let flameMat = SCNMaterial()
            flameMat.lightingModel = .constant
            flameMat.diffuse.contents = UIColor(hex: 0xFF9F1C)
            flameMat.emission.contents = UIColor(hex: 0xFFD166)
            flameMat.blendMode = .add
            let flame = SCNNode(geometry: SCNCone(topRadius: 0.002, bottomRadius: 0.028, height: 0.14))
            flame.geometry?.materials = [flameMat]
            flame.position = SCNVector3(Float(0), Float(-0.15), Float(0))
            rocketRoot.addChildNode(flame)

            scene.rootNode.addChildNode(rocketRoot)

            // Spawn smoke puffs along flight
            for i in 1...4 {
                let frac = Float(i) / 5.0
                let puffPos = SCNVector3(
                    start.x + (end.x - start.x) * frac,
                    start.y + (end.y - start.y) * frac,
                    start.z + (end.z - start.z) * frac
                )
                let smokeMat = SCNMaterial()
                smokeMat.lightingModel = .constant
                smokeMat.diffuse.contents = UIColor(white: 0.85, alpha: 0.45)
                let puff = SCNNode(geometry: SCNSphere(radius: 0.032))
                puff.geometry?.materials = [smokeMat]
                puff.position = puffPos
                puff.opacity = 0
                scene.rootNode.addChildNode(puff)
                puff.runAction(SCNAction.sequence([
                    SCNAction.wait(duration: Double(frac) * 0.30),
                    SCNAction.fadeOpacity(to: 0.55, duration: 0.04),
                    SCNAction.group([SCNAction.scale(to: 2.2, duration: 0.32), SCNAction.fadeOut(duration: 0.32)]),
                    SCNAction.removeFromParentNode()
                ]))
            }

            let move = SCNAction.move(to: end, duration: 0.32)
            let spawnBlast = SCNAction.run { _ in
                let expMat = SCNMaterial()
                expMat.lightingModel = .constant
                expMat.diffuse.contents = UIColor(hex: hex)
                expMat.emission.contents = UIColor(hex: 0xFF6B00)
                expMat.blendMode = .add
                let blast = SCNNode(geometry: SCNSphere(radius: 0.16))
                blast.geometry?.materials = [expMat]
                blast.position = end
                scene.rootNode.addChildNode(blast)
                blast.runAction(SCNAction.sequence([
                    SCNAction.group([SCNAction.scale(to: 3.4, duration: 0.22), SCNAction.fadeOut(duration: 0.22)]),
                    SCNAction.removeFromParentNode()
                ]))
            }
            rocketRoot.runAction(SCNAction.sequence([move, spawnBlast, SCNAction.removeFromParentNode()]))
        }
    }
}

// MARK: - 3D Gunsmith & Home Studio Turntable Preview

struct GunsmithPreviewView: UIViewRepresentable {
    let blaster: BlasterItem
    let customization: BlasterCustomization
    var autoSpin: Bool = true

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> SCNView {
        let view = SCNView(frame: .zero)
        view.backgroundColor = .clear
        view.allowsCameraControl = true
        view.antialiasingMode = .multisampling2X
        view.autoenablesDefaultLighting = true

        let scene = SCNScene()
        view.scene = scene

        let cam = SCNNode()
        cam.camera = SCNCamera()
        cam.camera?.fieldOfView = 36
        cam.position = SCNVector3(Float(0.28), Float(0.14), Float(0.68))
        cam.look(at: SCNVector3(Float(0), Float(0.02), Float(-0.04)))
        scene.rootNode.addChildNode(cam)

        let key = SCNNode()
        key.light = SCNLight()
        key.light?.type = .directional
        key.light?.intensity = 1400
        key.eulerAngles = SCNVector3(Float(-0.6), Float(0.7), Float(0))
        scene.rootNode.addChildNode(key)

        let rim = SCNNode()
        rim.light = SCNLight()
        rim.light?.type = .omni
        rim.light?.intensity = 450
        rim.light?.color = UIColor(hex: 0x00D4FF)
        rim.position = SCNVector3(Float(-0.4), Float(0.25), Float(-0.5))
        scene.rootNode.addChildNode(rim)

        context.coordinator.rootNode = scene.rootNode
        context.coordinator.reload(blaster: blaster, customization: customization, autoSpin: autoSpin)
        return view
    }

    func updateUIView(_ uiView: SCNView, context: Context) {
        if context.coordinator.lastBlasterId != blaster.id || context.coordinator.lastCustom != customization {
            context.coordinator.reload(blaster: blaster, customization: customization, autoSpin: autoSpin)
        }
    }

    final class Coordinator {
        weak var rootNode: SCNNode?
        var rigNode: SCNNode?
        var lastBlasterId: String = ""
        var lastCustom: BlasterCustomization = BlasterCustomization()

        func reload(blaster: BlasterItem, customization: BlasterCustomization, autoSpin: Bool) {
            rigNode?.removeFromParentNode()
            let rig = Scene3DBuilders.buildWeapon(blaster: blaster, customization: customization, forPreview: true)
            rig.root.eulerAngles = SCNVector3(Float(0.06), Float(-0.65), Float(0))
            if autoSpin {
                let spin = SCNAction.repeatForever(SCNAction.rotateBy(x: 0, y: CGFloat.pi * 2, z: 0, duration: 9.0))
                rig.root.runAction(spin)
            }
            rootNode?.addChildNode(rig.root)
            rigNode = rig.root
            lastBlasterId = blaster.id
            lastCustom = customization
        }
    }
}

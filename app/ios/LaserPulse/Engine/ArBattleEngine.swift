import SwiftUI
import SceneKit
import ARKit
import CoreMotion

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

// MARK: - ARKit 360° Live LAN Battle View (Handless Front-Angled 3D Blaster)

struct ArLanBattleView: UIViewRepresentable {
    let blaster: BlasterItem
    let customization: BlasterCustomization
    let cameraEnabled: Bool
    let gyroEnabled: Bool
    let isAds: Bool
    let inspectActive: Bool
    let isReloading: Bool
    let controller: ArBattleController

    func makeCoordinator() -> Coordinator {
        Coordinator(parent: self)
    }

    func makeUIView(context: Context) -> ARSCNView {
        let view = ARSCNView(frame: .zero)
        view.autoenablesDefaultLighting = true
        view.automaticallyUpdatesLighting = true
        view.antialiasingMode = .multisampling2X
        view.backgroundColor = UIColor(hex: 0x0D1117)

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
        uiView.session.pause()
    }

    final class Coordinator: NSObject {
        var parent: ArLanBattleView
        weak var arView: ARSCNView?
        let weaponAnchor = SCNNode()
        var weaponRig: WeaponRig?
        var currentBlasterId: String = ""
        var currentCustomization: BlasterCustomization = BlasterCustomization()

        private var sessionRunning = false
        private var lastCameraEnabled: Bool?
        private var adsTarget = false
        private var inspectTarget = false
        private var reloadingTarget = false
        private let motion = CMMotionManager()

        // Default hip-fire clean handless position vs ADS center alignment
        private let hipPos = SCNVector3(Float(0.0), Float(-0.19), Float(-0.46))
        private let adsPos = SCNVector3(Float(0.0), Float(-0.105), Float(-0.34))
        private let reloadPos = SCNVector3(Float(0.04), Float(-0.28), Float(-0.44))

        init(parent: ArLanBattleView) {
            self.parent = parent
            super.init()
            weaponAnchor.position = hipPos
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

            // Muzzle flash burst
            rig.muzzleFlashNode.removeAction(forKey: "flash")
            rig.muzzleFlashNode.scale = SCNVector3(Float(0.85), Float(0.85), Float(0.85))
            let show = SCNAction.fadeOpacity(to: 1.0, duration: 0.01)
            let grow = SCNAction.scale(to: 1.25, duration: 0.045)
            let hide = SCNAction.fadeOpacity(to: 0.0, duration: 0.065)
            rig.muzzleFlashNode.runAction(SCNAction.sequence([SCNAction.group([show, grow]), hide]), forKey: "flash")

            // Weak-capture the SCNLight class instance (never a struct!)
            let light = rig.muzzleLight
            light.intensity = 900
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.055) { [weak light] in
                light?.intensity = 0
            }

            // Live laser tracer flying straight toward center
            spawnTracer(from: rig.muzzleNode, hex: blaster.bulletHex)
        }

        private func spawnTracer(from muzzle: SCNNode, hex: UInt64) {
            guard let scene = arView?.scene else { return }
            let start = muzzle.worldPosition
            let forwardNode = SCNNode()
            forwardNode.position = SCNVector3(Float(0), Float(0), Float(-12))
            muzzle.addChildNode(forwardNode)
            let end = forwardNode.worldPosition
            forwardNode.removeFromParentNode()

            let tMat = SCNMaterial()
            tMat.lightingModel = .constant
            tMat.diffuse.contents = UIColor(hex: hex)
            tMat.emission.contents = UIColor.white
            let tracer = SCNNode(geometry: SCNCapsule(capRadius: 0.008, height: 0.34))
            tracer.geometry?.materials = [tMat]
            tracer.position = start
            tracer.look(at: end, up: SCNVector3(Float(0), Float(1), Float(0)), localFront: SCNVector3(Float(0), Float(1), Float(0)))
            scene.rootNode.addChildNode(tracer)

            let move = SCNAction.move(to: end, duration: 0.14)
            let remove = SCNAction.removeFromParentNode()
            tracer.runAction(SCNAction.sequence([move, remove]))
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

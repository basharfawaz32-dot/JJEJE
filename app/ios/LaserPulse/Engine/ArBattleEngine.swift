import Foundation
import SwiftUI
import SceneKit
import ARKit
import UIKit
import Combine

private struct ActiveDrone {
    let id: String
    let droneClass: DroneClass
    let isBoss: Bool
    let bossSpec: BossSpec?
    let rig: DroneRig
    var azimuth: Float
    var radius: Float
    var heightOffset: Float
    var angularSpeed: Float
    var bobPhase: Float
    var hp: Int
    let maxHp: Int
    var shieldHp: Int
    let maxShieldHp: Int
    var fireCooldown: Double
    var stunnedUntil: Double
    var isDead: Bool = false
}

private struct ActiveDrop {
    let id: String
    let type: RoomDropType
    let node: SCNNode
    let azimuth: Float
    var ttl: Double
}

private struct EnemyProjectile {
    let node: SCNNode
    let velocity: SCNVector3
    let damage: Int
    var ttl: Double
}

final class ArBattleEngine: NSObject, ObservableObject, ARSCNViewDelegate, ARSessionDelegate {
    // Published HUD state
    @Published var wave: Int = 1
    @Published var score: Int = 0
    @Published var eliminations: Int = 0
    @Published var sessionLBucks: Int = 0
    @Published var hp: Int = 100
    @Published var maxHp: Int = 100
    @Published var visorShield: Int = 60
    @Published var maxVisorShield: Int = 60
    @Published var ammo: Int = 17
    @Published var maxAmmo: Int = 17
    @Published var heat: Float = 0.0
    @Published var isOverheated: Bool = false
    @Published var isReloading: Bool = false
    @Published var reloadProgress: Float = 0.0
    @Published var isFiring: Bool = false
    @Published var isAimingDownSights: Bool = false
    @Published var isInspecting: Bool = false
    @Published var isAimedAtTarget: Bool = false
    @Published var hitMarkerAlpha: Double = 0.0
    @Published var hitMarkerIsCrit: Bool = false
    @Published var damageFlashAlpha: Double = 0.0
    @Published var bannerText: String? = nil
    @Published var killFeed: [String] = []
    @Published var activeBossName: String? = nil
    @Published var activeBossTitle: String? = nil
    @Published var activeBossHp: Int = 0
    @Published var activeBossMaxHp: Int = 1
    @Published var activeBossShield: Int = 0
    @Published var activeBossMaxShield: Int = 0
    @Published var radarBlips: [RadarBlip] = []
    @Published var pendingBossChoices: [BossCorePerk]? = nil
    @Published var isGameOver: Bool = false
    @Published var isVictory: Bool = false
    @Published var flashBangCharges: Int = 2
    @Published var cooldownCharges: Int = 2
    @Published var hasCompanionDrone: Bool = false
    @Published var arAvailable: Bool = ARWorldTrackingConfiguration.isSupported
    @Published var waveEnemyRemaining: Int = 0
    @Published var waveEnemyTotal: Int = 0

    // Perks & loadout
    private var blaster: BlasterItem = LightWarsCatalog.blasters[0]
    private var custom: BlasterCustomization = BlasterCustomization()
    private var firepowerMult: Float = 1.0
    private var rapidCoolMult: Float = 1.0
    private var onRewardLBucks: ((Int) -> Void)?
    private var onEliminationLogged: (() -> Void)?

    // SceneKit / ARKit references
    weak var sceneView: ARSCNView?
    private let worldRoot = SCNNode()
    private var weaponRig: WeaponRig?
    private var companionNode: SCNNode?
    private var companionAngle: Float = 0.0
    private var companionFireCooldown: Double = 0.9

    // Gameplay containers
    private var drones: [ActiveDrone] = []
    private var drops: [ActiveDrop] = []
    private var projectiles: [EnemyProjectile] = []
    private var centerYawOffset: Float = 0.0
    private var gameLoopTimer: Timer?
    private var lastTick: TimeInterval = CACurrentMediaTime()
    private var lastShotTime: TimeInterval = 0
    private var lastDamageTime: TimeInterval = 0
    private var reloadStartTime: TimeInterval = 0
    private var recoilAmount: Float = 0.0
    private var bobTime: Float = 0.0
    private var inspectPhase: Float = 0.0
    private var shieldRegenAccumulator: Double = 0.0
    private var waveTransitionTimer: Double = 0.0
    private var bannerClearTimer: Double = 0.0
    private var isPausedForPerk: Bool = false
    private var waveSpawnedCount: Int = 0
    private var waveTargetCount: Int = 4
    private var spawnCooldown: Double = 0.4
    private var enemySeq: Int = 0
    private var configured = false

    func configure(
        blaster: BlasterItem,
        custom: BlasterCustomization,
        onRewardLBucks: @escaping (Int) -> Void,
        onEliminationLogged: @escaping () -> Void
    ) {
        self.blaster = blaster
        self.custom = custom
        self.onRewardLBucks = onRewardLBucks
        self.onEliminationLogged = onEliminationLogged
        self.maxAmmo = blaster.magazineSize
        self.ammo = blaster.magazineSize
        self.configured = true
        if let view = sceneView {
            attachWeaponRig(to: view)
        }
    }

    func attachSceneView(_ view: ARSCNView) {
        self.sceneView = view
        view.delegate = self
        view.session.delegate = self
        view.autoenablesDefaultLighting = true
        view.automaticallyUpdatesLighting = true
        view.antialiasingMode = .multisampling2X
        view.scene = SCNScene()
        view.scene.rootNode.addChildNode(worldRoot)

        // Key + rim lights for crisp PBR reflections on weapon and drones
        let keyLight = SCNLight()
        keyLight.type = .directional
        keyLight.intensity = 950
        keyLight.color = UIColor(hex: 0xFFF5E6)
        let keyNode = SCNNode()
        keyNode.light = keyLight
        keyNode.eulerAngles = SCNVector3(-0.7, 0.5, 0)
        view.scene.rootNode.addChildNode(keyNode)

        let rimLight = SCNLight()
        rimLight.type = .ambient
        rimLight.intensity = 380
        rimLight.color = UIColor(hex: 0x99C4FF)
        let rimNode = SCNNode()
        rimNode.light = rimLight
        view.scene.rootNode.addChildNode(rimNode)

        if ARWorldTrackingConfiguration.isSupported {
            let config = ARWorldTrackingConfiguration()
            config.planeDetection = [.horizontal]
            config.environmentTexturing = .automatic
            view.session.run(config, options: [.resetTracking, .removeExistingAnchors])
            arAvailable = true
        } else {
            arAvailable = false
            view.backgroundColor = UIColor(hex: 0x090D16)
            setupFallbackRoomGrid(in: view.scene.rootNode)
        }

        if configured {
            attachWeaponRig(to: view)
        }
        startNewMatch()
    }

    private func setupFallbackRoomGrid(in root: SCNNode) {
        let floor = SCNNode(geometry: SCNFloor())
        let fMat = SCNMaterial()
        fMat.diffuse.contents = UIColor(hex: 0x0E1524)
        fMat.metalness.contents = 0.6
        fMat.roughness.contents = 0.4
        floor.geometry?.materials = [fMat]
        floor.position = SCNVector3(0, -1.35, 0)
        root.addChildNode(floor)

        for i in 0..<8 {
            let ang = Float(i) * (Float.pi / 4.0)
            let pillar = SCNNode(geometry: SCNBox(width: 0.14, height: 3.4, length: 0.14, chamferRadius: 0.02))
            pillar.geometry?.materials = [Scene3DBuilders.emissiveMaterial(color: UIColor(hex: 0x00D4FF), transparency: 0.18)]
            pillar.position = SCNVector3(sin(ang) * 5.2, 0.35, -cos(ang) * 5.2)
            root.addChildNode(pillar)
        }
    }

    private func attachWeaponRig(to view: ARSCNView) {
        weaponRig?.root.removeFromParentNode()
        let rig = Scene3DBuilders.buildWeapon(blaster: blaster, custom: custom)
        rig.root.position = SCNVector3(0.18, -0.17, -0.34)
        if let pov = view.pointOfView {
            pov.addChildNode(rig.root)
        } else {
            view.scene.rootNode.addChildNode(rig.root)
        }
        weaponRig = rig
    }

    func detach() {
        gameLoopTimer?.invalidate()
        gameLoopTimer = nil
        sceneView?.session.pause()
    }

    func startNewMatch() {
        clearAllEntities()
        wave = 1
        score = 0
        eliminations = 0
        sessionLBucks = 0
        hp = 100
        maxHp = 100
        visorShield = 60
        maxVisorShield = 60
        ammo = blaster.magazineSize
        maxAmmo = blaster.magazineSize
        heat = 0
        isOverheated = false
        isReloading = false
        isGameOver = false
        isVictory = false
        isPausedForPerk = false
        pendingBossChoices = nil
        firepowerMult = 1.0
        rapidCoolMult = 1.0
        hasCompanionDrone = false
        companionNode?.removeFromParentNode()
        companionNode = nil
        flashBangCharges = 2
        cooldownCharges = 2
        killFeed = []
        activeBossName = nil
        recenterView()

        beginWave(1)
        lastTick = CACurrentMediaTime()
        gameLoopTimer?.invalidate()
        gameLoopTimer = Timer.scheduledTimer(withTimeInterval: 1.0 / 60.0, repeats: true) { [weak self] _ in
            self?.tick()
        }
    }

    func continueOvercharge() {
        isVictory = false
        isPausedForPerk = false
        showBanner("⚡ الشحن الفائق: الموجة \(wave + 1)")
        beginWave(wave + 1)
    }

    func recenterView() {
        if let pov = sceneView?.pointOfView {
            centerYawOffset = pov.eulerAngles.y
        }
        showBanner("تمت إعادة معايرة الغرفة 360°")
    }

    func triggerInspect() {
        guard !isReloading else { return }
        isInspecting = true
        inspectPhase = 0.0
        isAimingDownSights = false
    }

    func toggleADS() {
        guard !isReloading else { return }
        isAimingDownSights.toggle()
        if isAimingDownSights { isInspecting = false }
    }

    func setFiring(_ firing: Bool) {
        isFiring = firing
        if firing {
            isInspecting = false
            tryFireShot()
        }
    }

    func startReload() {
        guard !isReloading, ammo < maxAmmo, !isGameOver else { return }
        isReloading = true
        isAimingDownSights = false
        isInspecting = false
        reloadStartTime = CACurrentMediaTime()
        reloadProgress = 0
        SoundEngine.shared.playReload()
    }

    func triggerPowerUp(_ type: PowerUpType) {
        guard !isGameOver else { return }
        switch type {
        case .flashBang:
            guard flashBangCharges > 0 else { return }
            flashBangCharges -= 1
            let now = CACurrentMediaTime()
            for i in drones.indices {
                drones[i].stunnedUntil = now + 3.2
            }
            for p in projectiles { p.node.removeFromParentNode() }
            projectiles.removeAll()
            SoundEngine.shared.playPowerUp()
            showBanner("💥 صاعقة! تم شلّ جميع الدرونات")
        case .cooldown:
            guard cooldownCharges > 0 else { return }
            cooldownCharges -= 1
            heat = 0
            isOverheated = false
            ammo = maxAmmo
            isReloading = false
            SoundEngine.shared.playPowerUp()
            showBanner("❄️ تبريد فوري وشحن كامل")
        }
    }

    func selectBossCorePerk(_ perk: BossCorePerk) {
        switch perk {
        case .firepower:
            firepowerMult += 0.20
            showBanner("🔥 قوة النيران ارتفعت +20%")
        case .visorShield:
            maxVisorShield += 40
            visorShield = maxVisorShield
            showBanner("🛡️ درع الواجهة +40 وشحن كامل")
        case .rapidCool:
            rapidCoolMult = max(0.45, rapidCoolMult * 0.75)
            showBanner("❄️ تبريد وتلقيم أسرع 25%")
        case .companionDrone:
            hasCompanionDrone = true
            if companionNode == nil {
                let cNode = Scene3DBuilders.buildCompanionDrone()
                worldRoot.addChildNode(cNode)
                companionNode = cNode
            }
            showBanner("🤖 تم تفعيل الدرون الحليف داخل الغرفة!")
        }
        SoundEngine.shared.playPowerUp()
        pendingBossChoices = nil
        isPausedForPerk = false
        if wave == SoloBossCatalog.standardMaxWave {
            isVictory = true
        } else {
            beginWave(wave + 1)
        }
    }

    func handleScreenTap(at point: CGPoint) {
        guard let view = sceneView, !isGameOver, !isPausedForPerk else { return }
        let hits = view.hitTest(point, options: [.searchMode: SCNHitTestSearchMode.all.rawValue])
        for hit in hits {
            if let dropIndex = drops.firstIndex(where: { isDescendant(hit.node, of: $0.node) }) {
                collectDrop(at: dropIndex)
                return
            }
        }
        tryFireShot()
    }

    // MARK: - Wave Spawning

    private func beginWave(_ number: Int) {
        wave = number
        waveSpawnedCount = 0
        waveTransitionTimer = 0
        if SoloBossCatalog.isBossWave(number) {
            let spec = SoloBossCatalog.boss(forWave: number)
            waveTargetCount = 1 + min(3, number / 10)
            waveEnemyTotal = waveTargetCount
            waveEnemyRemaining = waveTargetCount
            SoundEngine.shared.playBossWarning()
            showBanner("⚠️ زعيم الموجة \(number): \(spec.nameAr)")
            spawnBoss(spec, wave: number)
            waveSpawnedCount += 1
            spawnCooldown = 2.0
        } else {
            waveTargetCount = min(14, 3 + number)
            waveEnemyTotal = waveTargetCount
            waveEnemyRemaining = waveTargetCount
            showBanner("الموجة \(number)")
            spawnCooldown = 0.2
        }
    }

    private func pickDroneClass(for wave: Int) -> DroneClass {
        let roll = Int.random(in: 0..<100)
        if wave <= 2 {
            return roll < 65 ? .scout : .assault
        } else if wave <= 4 {
            if roll < 35 { return .scout }
            if roll < 70 { return .assault }
            return .striker
        } else {
            if roll < 22 { return .scout }
            if roll < 44 { return .assault }
            if roll < 64 { return .striker }
            if roll < 82 { return .bulwark }
            return .hunter
        }
    }

    private func spawnDrone(wave: Int) {
        enemySeq += 1
        let cls = pickDroneClass(for: wave)
        let hpScale = 1.0 + Float(wave - 1) * 0.14
        let hpVal = Int((Float(cls.baseHp) * hpScale).rounded())
        let shieldVal = cls.baseShieldHp > 0 ? Int((Float(cls.baseShieldHp) * hpScale).rounded()) : 0
        let rig = Scene3DBuilders.buildDrone(
            droneClass: cls,
            isBoss: false,
            bossIndex: 0,
            hasShield: shieldVal > 0,
            accentHex: cls.accentHex,
            eyeHex: cls == .striker ? 0xFF2A4F : cls.accentHex
        )
        let azimuth = centerYawOffset + Float.random(in: -Float.pi...Float.pi)
        let radius = Float.random(in: 2.5...4.6)
        let hOff = Float.random(in: -0.25...0.75)
        let angSpd = (Bool.random() ? 1.0 : -1.0) * Float.random(in: 0.18...0.42) * cls.speedFactor
        let drone = ActiveDrone(
            id: "d_\(enemySeq)",
            droneClass: cls,
            isBoss: false,
            bossSpec: nil,
            rig: rig,
            azimuth: azimuth,
            radius: radius,
            heightOffset: hOff,
            angularSpeed: angSpd,
            bobPhase: Float.random(in: 0...Float.pi * 2),
            hp: hpVal,
            maxHp: hpVal,
            shieldHp: shieldVal,
            maxShieldHp: shieldVal,
            fireCooldown: Double.random(in: 1.8...3.4),
            stunnedUntil: 0
        )
        worldRoot.addChildNode(rig.root)
        drones.append(drone)
    }

    private func spawnBoss(_ spec: BossSpec, wave: Int) {
        enemySeq += 1
        let mult = wave > 50 ? 1.0 + Float(wave - 50) * 0.08 : 1.0
        let hpVal = Int((Float(spec.hpBase) * mult).rounded())
        let shieldVal = Int((Float(spec.shieldBase) * mult).rounded())
        let rig = Scene3DBuilders.buildDrone(
            droneClass: .bulwark,
            isBoss: true,
            bossIndex: spec.index,
            hasShield: shieldVal > 0,
            accentHex: spec.accentHex,
            eyeHex: spec.eyeHex
        )
        let boss = ActiveDrone(
            id: "boss_\(enemySeq)",
            droneClass: .bulwark,
            isBoss: true,
            bossSpec: spec,
            rig: rig,
            azimuth: centerYawOffset,
            radius: 3.6,
            heightOffset: 0.45,
            angularSpeed: 0.24,
            bobPhase: 0,
            hp: hpVal,
            maxHp: hpVal,
            shieldHp: shieldVal,
            maxShieldHp: shieldVal,
            fireCooldown: 1.6,
            stunnedUntil: 0
        )
        worldRoot.addChildNode(rig.root)
        drones.append(boss)
        activeBossName = spec.nameAr
        activeBossTitle = spec.titleAr
        activeBossHp = hpVal
        activeBossMaxHp = hpVal
        activeBossShield = shieldVal
        activeBossMaxShield = shieldVal
    }

    private func spawnRoomDrop(type: RoomDropType, azimuth: Float, radius: Float, height: Float) {
        let node = Scene3DBuilders.buildDrop(type: type)
        node.position = roomPosition(azimuth: azimuth, radius: radius, heightOffset: height)
        worldRoot.addChildNode(node)
        drops.append(ActiveDrop(id: UUID().uuidString, type: type, node: node, azimuth: azimuth, ttl: 14.0))
    }

    private func collectDrop(at idx: Int) {
        let drop = drops.remove(at: idx)
        drop.node.removeFromParentNode()
        SoundEngine.shared.playPickup()
        if drop.type == .patch {
            hp = min(maxHp, hp + 32)
            visorShield = min(maxVisorShield, visorShield + 20)
            showBanner("+32 صحة (PATCH)")
        } else {
            let bonus = 25
            sessionLBucks += bonus
            onRewardLBucks?(bonus)
            showBanner("+\(bonus) L-Bucks")
        }
    }

    // MARK: - Firing & Hitscan + Tracer

    private func tryFireShot() {
        guard !isGameOver, !isPausedForPerk, !isReloading, !isOverheated else { return }
        let now = CACurrentMediaTime()
        if now - lastShotTime < blaster.fireInterval { return }
        guard ammo > 0 else {
            startReload()
            return
        }

        lastShotTime = now
        ammo -= 1
        heat = min(1.0, heat + blaster.heatPerShot * rapidCoolMult)
        if heat >= 1.0 {
            isOverheated = true
            showBanner("🔥 حرارة عالية! جاري التبريد...")
        }

        recoilAmount = min(1.0, recoilAmount + blaster.recoilKick * 0.42)
        SoundEngine.shared.playShot(heavy: blaster.category == .heavy || blaster.category == .shotgun)
        triggerMuzzleFlash()

        if let view = sceneView {
            let center = CGPoint(x: view.bounds.midX, y: view.bounds.midY)
            let pellets = max(1, blaster.pelletCount)
            var hitAny = false
            var hitShield = false

            for _ in 0..<pellets {
                let jitterX = blaster.spreadRad > 0.004 ? CGFloat.random(in: -14...14) : 0
                let jitterY = blaster.spreadRad > 0.004 ? CGFloat.random(in: -14...14) : 0
                let samplePt = CGPoint(x: center.x + jitterX, y: center.y + jitterY)
                let results = view.hitTest(samplePt, options: [.searchMode: SCNHitTestSearchMode.all.rawValue])

                // First check drops
                if let dropHit = results.first(where: { r in drops.contains(where: { isDescendant(r.node, of: $0.node) }) }),
                   let dIdx = drops.firstIndex(where: { isDescendant(dropHit.node, of: $0.node) }) {
                    spawnLaserTracer(to: dropHit.worldCoordinates)
                    collectDrop(at: dIdx)
                    hitAny = true
                    continue
                }

                // Then check drones/bosses
                if let enemyHit = results.first(where: { r in drones.contains(where: { !$0.isDead && isDescendant(r.node, of: $0.rig.root) }) }),
                   let eIdx = drones.firstIndex(where: { !$0.isDead && isDescendant(enemyHit.node, of: $0.rig.root) }) {
                    spawnLaserTracer(to: enemyHit.worldCoordinates)
                    let dmg = Int((Float(blaster.damage) * firepowerMult).rounded())
                    let didHitShield = applyDamage(dmg, toDroneAt: eIdx)
                    hitAny = true
                    if didHitShield { hitShield = true }
                } else {
                    // Miss tracer along camera forward vector
                    if let pov = view.pointOfView {
                        let fwd = SCNVector3(-pov.transform.m31, -pov.transform.m32, -pov.transform.m33)
                        let end = SCNVector3(
                            pov.worldPosition.x + fwd.x * 7.5,
                            pov.worldPosition.y + fwd.y * 7.5,
                            pov.worldPosition.z + fwd.z * 7.5
                        )
                        spawnLaserTracer(to: end)
                    }
                }
            }

            if hitAny {
                hitMarkerAlpha = 1.0
                hitMarkerIsCrit = !hitShield
                SoundEngine.shared.playHitConfirm(shield: hitShield)
            }
        }

        if ammo == 0 {
            startReload()
        }
    }

    private func applyDamage(_ dmg: Int, toDroneAt idx: Int) -> Bool {
        guard drones.indices.contains(idx), !drones[idx].isDead else { return false }
        var hitShield = false
        if drones[idx].shieldHp > 0 {
            hitShield = true
            let absorbed = min(drones[idx].shieldHp, dmg)
            drones[idx].shieldHp -= absorbed
            let remain = dmg - absorbed
            if remain > 0 { drones[idx].hp -= remain }
            if drones[idx].shieldHp == 0 {
                drones[idx].rig.shieldNode?.isHidden = true
            }
        } else {
            drones[idx].hp -= dmg
        }

        // Brief impact pulse on enemy hull
        let hitFlash = SCNAction.sequence([
            SCNAction.scale(by: 1.08, duration: 0.04),
            SCNAction.scale(by: 1.0 / 1.08, duration: 0.06)
        ])
        drones[idx].rig.root.runAction(hitFlash)

        if drones[idx].isBoss {
            activeBossHp = max(0, drones[idx].hp)
            activeBossShield = max(0, drones[idx].shieldHp)
        }

        if drones[idx].hp <= 0 {
            eliminateDrone(at: idx)
        }
        return hitShield
    }

    private func eliminateDrone(at idx: Int) {
        var dead = drones[idx]
        dead.isDead = true
        drones[idx] = dead

        eliminations += 1
        onEliminationLogged?()
        let rewardScore = dead.isBoss ? (dead.bossSpec?.lBucksReward ?? 100) * 5 : dead.droneClass.scoreValue
        score += rewardScore
        let rewardLB = dead.isBoss ? (dead.bossSpec?.lBucksReward ?? 60) : dead.droneClass.lBucksDrop
        sessionLBucks += rewardLB
        onRewardLBucks?(rewardLB)

        SoundEngine.shared.playElimination()
        let name = dead.isBoss ? (dead.bossSpec?.nameAr ?? "زعيم") : dead.droneClass.labelAr
        killFeed.insert("💥 إسقاط \(name) (+\(rewardScore))", at: 0)
        if killFeed.count > 4 { killFeed.removeLast() }

        // Spawn 3D Room Drop
        if dead.isBoss || Float.random(in: 0...1) < 0.34 {
            let dType: RoomDropType = (hp < 70 && Bool.random()) ? .patch : .lBucks
            spawnRoomDrop(type: dType, azimuth: dead.azimuth, radius: dead.radius, height: dead.heightOffset)
        }

        // Gravity-tumbling 3D wreck animation
        let wreck = dead.rig.root
        let fall = SCNAction.moveBy(x: CGFloat.random(in: -0.6...0.6), y: -2.2, z: CGFloat.random(in: -0.6...0.6), duration: 0.72)
        fall.timingMode = .easeIn
        let spin = SCNAction.rotateBy(x: CGFloat.pi * 2.5, y: CGFloat.pi * 1.4, z: CGFloat.pi * 3.0, duration: 0.72)
        let shrink = SCNAction.fadeOut(duration: 0.72)
        wreck.runAction(SCNAction.sequence([SCNAction.group([fall, spin, shrink]), SCNAction.removeFromParentNode()]))

        if dead.isBoss {
            activeBossName = nil
            activeBossHp = 0
            activeBossShield = 0
            // Pause briefly and show Boss-Core Perk overlay!
            isPausedForPerk = true
            let all = BossCorePerk.allCases.shuffled()
            pendingBossChoices = Array(all.prefix(3))
        }
    }

    private func triggerMuzzleFlash() {
        guard let rig = weaponRig else { return }
        rig.muzzleFlash.removeAllActions()
        rig.muzzleFlash.opacity = 1.0
        rig.muzzleFlash.eulerAngles.z = Float.random(in: 0...Float.pi)
        rig.muzzleLight.intensity = 900
        let fade = SCNAction.fadeOut(duration: 0.055)
        rig.muzzleFlash.runAction(fade)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.05) { [weak light = rig.muzzleLight] in
            light?.intensity = 0
        }
    }

    private func spawnLaserTracer(to targetWorld: SCNVector3, colorHex: UInt32? = nil, from overrideStart: SCNVector3? = nil) {
        guard let rig = weaponRig else { return }
        let start = overrideStart ?? rig.muzzleTip.worldPosition
        let dx = targetWorld.x - start.x
        let dy = targetWorld.y - start.y
        let dz = targetWorld.z - start.z
        let dist = sqrt(dx * dx + dy * dy + dz * dz)
        guard dist > 0.05 else { return }

        let geo = SCNCylinder(radius: 0.0045, height: CGFloat(dist))
        let col = colorHex != nil ? UIColor(hex: colorHex!) : rig.cellGlowColor
        geo.materials = [Scene3DBuilders.emissiveMaterial(color: col, transparency: 0.90)]
        let beam = SCNNode(geometry: geo)
        beam.position = SCNVector3((start.x + targetWorld.x) * 0.5, (start.y + targetWorld.y) * 0.5, (start.z + targetWorld.z) * 0.5)
        beam.look(at: targetWorld, up: SCNVector3(0, 1, 0), localFront: SCNVector3(0, 1, 0))
        worldRoot.addChildNode(beam)
        beam.runAction(SCNAction.sequence([SCNAction.fadeOut(duration: 0.09), SCNAction.removeFromParentNode()]))
    }

    // MARK: - Main Game Loop

    private func tick() {
        let now = CACurrentMediaTime()
        let dt = min(0.05, max(0.001, now - lastTick))
        lastTick = now

        guard let view = sceneView, !isGameOver else { return }
        let playerPos = view.pointOfView?.worldPosition ?? SCNVector3Zero
        let playerYaw = view.pointOfView?.eulerAngles.y ?? 0

        // Decay screen flashes
        if hitMarkerAlpha > 0 { hitMarkerAlpha = max(0, hitMarkerAlpha - dt * 4.5) }
        if damageFlashAlpha > 0 { damageFlashAlpha = max(0, damageFlashAlpha - dt * 2.4) }
        if bannerClearTimer > 0 {
            bannerClearTimer -= dt
            if bannerClearTimer <= 0 { bannerText = nil }
        }

        // Cooling & Auto-fire & Reload
        if heat > 0 {
            heat = max(0, heat - Float(dt) * blaster.coolRatePerSec / max(0.4, rapidCoolMult))
            if isOverheated && heat <= 0.15 { isOverheated = false }
        }
        if isReloading {
            let dur = blaster.reloadSeconds * Double(rapidCoolMult)
            let progress = min(1.0, (now - reloadStartTime) / dur)
            reloadProgress = Float(progress)
            if progress >= 1.0 {
                isReloading = false
                ammo = maxAmmo
                reloadProgress = 0
            }
        } else if isFiring && (blaster.fireMode == .auto || blaster.fireMode == .burst) {
            tryFireShot()
        }

        // Animate 3D weapon grip (ADS slide, Inspect, Reload tilt, Recoil kick, Breathing sway)
        animateWeaponGrip(dt: Float(dt))

        // Visor Shield auto-recharge (2.6s after last damage)
        if !isPausedForPerk && visorShield < maxVisorShield && now - lastDamageTime >= 2.6 {
            shieldRegenAccumulator += dt * 16.0
            if shieldRegenAccumulator >= 1.0 {
                let add = Int(shieldRegenAccumulator)
                shieldRegenAccumulator -= Double(add)
                visorShield = min(maxVisorShield, visorShield + add)
            }
        }

        if isPausedForPerk { return }

        // Spawn remaining enemies for wave
        if waveSpawnedCount < waveTargetCount {
            spawnCooldown -= dt
            if spawnCooldown <= 0 && drones.filter({ !$0.isDead }).count < 5 {
                spawnDrone(wave: wave)
                waveSpawnedCount += 1
                spawnCooldown = max(0.65, 1.8 - Double(wave) * 0.04)
            }
        }

        // Update 3D drones & enemy shots
        var aliveCount = 0
        var blips: [RadarBlip] = []
        for i in drones.indices {
            if drones[i].isDead { continue }
            aliveCount += 1
            let stunned = now < drones[i].stunnedUntil
            if !stunned {
                drones[i].azimuth += drones[i].angularSpeed * Float(dt)
                drones[i].bobPhase += Float(dt) * (drones[i].isBoss ? 1.5 : 2.3)
            }
            let hBob = sin(drones[i].bobPhase) * 0.16
            let worldPos = roomPosition(azimuth: drones[i].azimuth, radius: drones[i].radius, heightOffset: drones[i].heightOffset + hBob)
            drones[i].rig.root.position = SCNVector3(playerPos.x + worldPos.x, playerPos.y + worldPos.y, playerPos.z + worldPos.z)
            drones[i].rig.root.look(at: playerPos, up: SCNVector3(0, 1, 0), localFront: SCNVector3(0, 0, 1))

            // Enemy firing logic
            if !stunned {
                drones[i].fireCooldown -= dt
                if drones[i].fireCooldown <= 0 {
                    fireEnemyPlasma(from: drones[i].rig.root.worldPosition, toward: playerPos, damage: drones[i].isBoss ? 18 : drones[i].droneClass.fireDamage, colorHex: drones[i].isBoss ? (drones[i].bossSpec?.eyeHex ?? 0xFF2A4F) : drones[i].droneClass.accentHex)
                    drones[i].fireCooldown = drones[i].isBoss ? Double.random(in: 1.5...2.4) : Double.random(in: 2.6...4.4)
                }
            }

            let relYaw = wrapAngleRad(drones[i].azimuth - playerYaw)
            blips.append(RadarBlip(
                id: drones[i].id,
                relativeYaw: relYaw,
                colorHex: drones[i].isBoss ? (drones[i].bossSpec?.accentHex ?? 0xFF2A4F) : drones[i].droneClass.accentHex,
                isBoss: drones[i].isBoss,
                isDrop: false
            ))
        }

        // Clean dead drones
        drones.removeAll { $0.isDead }

        // Update 3D Drops
        var expiredDrops: [Int] = []
        for i in drops.indices {
            drops[i].ttl -= dt
            if drops[i].ttl <= 0 {
                drops[i].node.removeFromParentNode()
                expiredDrops.append(i)
                continue
            }
            let relYaw = wrapAngleRad(drops[i].azimuth - playerYaw)
            blips.append(RadarBlip(id: drops[i].id, relativeYaw: relYaw, colorHex: drops[i].type.colorHex, isBoss: false, isDrop: true))
        }
        for idx in expiredDrops.reversed() { drops.remove(at: idx) }
        radarBlips = blips

        // Update enemy plasma projectiles
        var removeProj: [Int] = []
        for i in projectiles.indices {
            projectiles[i].ttl -= dt
            let p = projectiles[i]
            let pos = p.node.position
            p.node.position = SCNVector3(
                pos.x + p.velocity.x * Float(dt),
                pos.y + p.velocity.y * Float(dt),
                pos.z + p.velocity.z * Float(dt)
            )
            let dx = p.node.position.x - playerPos.x
            let dy = p.node.position.y - playerPos.y
            let dz = p.node.position.z - playerPos.z
            let distSq = dx * dx + dy * dy + dz * dz
            if distSq < 0.28 {
                applyDamageToPlayer(p.damage)
                p.node.removeFromParentNode()
                removeProj.append(i)
            } else if p.ttl <= 0 {
                p.node.removeFromParentNode()
                removeProj.append(i)
            }
        }
        for idx in removeProj.reversed() { projectiles.remove(at: idx) }

        // Orbiting Companion Drone AI
        if hasCompanionDrone, let cNode = companionNode {
            companionAngle += Float(dt) * 1.15
            cNode.position = SCNVector3(
                playerPos.x + sin(companionAngle) * 1.35,
                playerPos.y + 0.55 + sin(companionAngle * 2.0) * 0.12,
                playerPos.z - cos(companionAngle) * 1.35
            )
            companionFireCooldown -= dt
            if companionFireCooldown <= 0, !drones.isEmpty {
                companionFireCooldown = 1.1
                let tIdx = 0
                let targetWorld = drones[tIdx].rig.root.worldPosition
                spawnLaserTracer(to: targetWorld, colorHex: 0xFFC83D, from: cNode.worldPosition)
                _ = applyDamage(26, toDroneAt: tIdx)
            }
        }

        // Check center crosshair target lock
        let centerPt = CGPoint(x: view.bounds.midX, y: view.bounds.midY)
        let centerHits = view.hitTest(centerPt, options: [.searchMode: SCNHitTestSearchMode.closest.rawValue])
        isAimedAtTarget = centerHits.contains { r in drones.contains(where: { isDescendant(r.node, of: $0.rig.root) }) }

        // Remaining count & Wave completion
        let remaining = (waveTargetCount - waveSpawnedCount) + aliveCount
        waveEnemyRemaining = max(0, remaining)
        if remaining == 0 && !isPausedForPerk {
            waveTransitionTimer += dt
            if waveTransitionTimer >= 1.25 {
                if wave >= SoloBossCatalog.overchargeMaxWave {
                    isVictory = true
                } else {
                    beginWave(wave + 1)
                }
            }
        }
    }

    private func animateWeaponGrip(dt: Float) {
        guard let rig = weaponRig else { return }
        bobTime += dt
        recoilAmount = max(0, recoilAmount - dt * 4.8)

        let basePos: SCNVector3
        let baseEuler: SCNVector3
        if isAimingDownSights {
            basePos = SCNVector3(0.0, -0.106, -0.255)
            baseEuler = SCNVector3(0.0, 0.0, 0.0)
        } else if isReloading {
            basePos = SCNVector3(0.16, -0.24, -0.32)
            baseEuler = SCNVector3(-0.38, 0.25, 0.42)
        } else if isInspecting {
            inspectPhase += dt
            if inspectPhase >= 2.2 {
                isInspecting = false
                basePos = SCNVector3(0.18, -0.17, -0.34)
                baseEuler = SCNVector3(0.0, 0.0, 0.0)
            } else {
                let s = sin(inspectPhase * 2.8)
                basePos = SCNVector3(0.04, -0.09, -0.31)
                baseEuler = SCNVector3(0.12 * s, 0.65 * s, -0.35 * s)
            }
        } else {
            let swayX = sin(bobTime * 1.6) * 0.004
            let swayY = cos(bobTime * 3.2) * 0.0035
            basePos = SCNVector3(0.18 + swayX, -0.17 + swayY, -0.34)
            baseEuler = SCNVector3(0.015 * sin(bobTime * 1.6), 0.02, -0.01)
        }

        let targetPos = SCNVector3(basePos.x, basePos.y + recoilAmount * 0.012, basePos.z + recoilAmount * 0.045)
        let targetEuler = SCNVector3(baseEuler.x + recoilAmount * 0.11, baseEuler.y, baseEuler.z)

        let lerpRate = min(1.0, dt * 14.0)
        let cur = rig.root.position
        rig.root.position = SCNVector3(
            cur.x + (targetPos.x - cur.x) * lerpRate,
            cur.y + (targetPos.y - cur.y) * lerpRate,
            cur.z + (targetPos.z - cur.z) * lerpRate
        )
        let ce = rig.root.eulerAngles
        rig.root.eulerAngles = SCNVector3(
            ce.x + (targetEuler.x - ce.x) * lerpRate,
            ce.y + (targetEuler.y - ce.y) * lerpRate,
            ce.z + (targetEuler.z - ce.z) * lerpRate
        )
    }

    private func fireEnemyPlasma(from start: SCNVector3, toward target: SCNVector3, damage: Int, colorHex: UInt32) {
        let sphere = SCNNode(geometry: SCNSphere(radius: 0.085))
        sphere.geometry?.materials = [Scene3DBuilders.emissiveMaterial(color: UIColor(hex: colorHex))]
        sphere.position = start
        worldRoot.addChildNode(sphere)

        let dx = target.x - start.x
        let dy = target.y - start.y
        let dz = target.z - start.z
        let len = max(0.01, sqrt(dx * dx + dy * dy + dz * dz))
        let speed: Float = 2.65
        let vel = SCNVector3((dx / len) * speed, (dy / len) * speed, (dz / len) * speed)
        projectiles.append(EnemyProjectile(node: sphere, velocity: vel, damage: damage, ttl: 2.6))
    }

    private func applyDamageToPlayer(_ dmg: Int) {
        lastDamageTime = CACurrentMediaTime()
        damageFlashAlpha = 0.85
        SoundEngine.shared.playDamage()
        if visorShield > 0 {
            let absorbed = min(visorShield, dmg)
            visorShield -= absorbed
            let rem = dmg - absorbed
            if rem > 0 { hp = max(0, hp - rem) }
        } else {
            hp = max(0, hp - dmg)
        }
        if hp <= 0 {
            isGameOver = true
            isFiring = false
        }
    }

    private func roomPosition(azimuth: Float, radius: Float, heightOffset: Float) -> SCNVector3 {
        SCNVector3(sin(azimuth) * radius, heightOffset, -cos(azimuth) * radius)
    }

    private func wrapAngleRad(_ angle: Float) -> Float {
        var a = angle
        while a > Float.pi { a -= Float.pi * 2 }
        while a < -Float.pi { a += Float.pi * 2 }
        return a
    }

    private func showBanner(_ text: String) {
        bannerText = text
        bannerClearTimer = 2.4
    }

    private func isDescendant(_ node: SCNNode, of ancestor: SCNNode) -> Bool {
        var current: SCNNode? = node
        while let c = current {
            if c === ancestor { return true }
            current = c.parent
        }
        return false
    }

    private func clearAllEntities() {
        for d in drones { d.rig.root.removeFromParentNode() }
        drones.removeAll()
        for dr in drops { dr.node.removeFromParentNode() }
        drops.removeAll()
        for p in projectiles { p.node.removeFromParentNode() }
        projectiles.removeAll()
    }
}

// MARK: - SwiftUI ARSCNView Wrapper

struct ArBattleView: UIViewRepresentable {
    @ObservedObject var engine: ArBattleEngine

    func makeCoordinator() -> Coordinator {
        Coordinator(engine: engine)
    }

    func makeUIView(context: Context) -> ARSCNView {
        let view = ARSCNView(frame: .zero)
        let tap = UITapGestureRecognizer(target: context.coordinator, action: #selector(Coordinator.handleTap(_:)))
        view.addGestureRecognizer(tap)
        engine.attachSceneView(view)
        return view
    }

    func updateUIView(_ uiView: ARSCNView, context: Context) {}

    static func dismantleUIView(_ uiView: ARSCNView, coordinator: Coordinator) {
        coordinator.engine.detach()
    }

    final class Coordinator: NSObject {
        let engine: ArBattleEngine
        init(engine: ArBattleEngine) { self.engine = engine }
        @objc func handleTap(_ gesture: UITapGestureRecognizer) {
            guard let view = gesture.view else { return }
            let pt = gesture.location(in: view)
            engine.handleScreenTap(at: pt)
        }
    }
}

// MARK: - Interactive 3D Gunsmith Weapon Preview

struct GunsmithPreviewView: UIViewRepresentable {
    let blaster: BlasterItem
    let custom: BlasterCustomization

    func makeUIView(context: Context) -> SCNView {
        let view = SCNView(frame: .zero)
        view.backgroundColor = UIColor(hex: 0x0C1220)
        view.allowsCameraControl = true
        view.autoenablesDefaultLighting = true
        view.antialiasingMode = .multisampling2X

        let scene = SCNScene()
        let camNode = SCNNode()
        camNode.camera = SCNCamera()
        camNode.camera?.fieldOfView = 42
        camNode.position = SCNVector3(0.45, 0.14, 0.62)
        camNode.look(at: SCNVector3(0, 0, -0.22))
        scene.rootNode.addChildNode(camNode)

        let key = SCNLight()
        key.type = .directional
        key.intensity = 1100
        let keyNode = SCNNode()
        keyNode.light = key
        keyNode.eulerAngles = SCNVector3(-0.6, 0.6, 0)
        scene.rootNode.addChildNode(keyNode)

        let rigHolder = SCNNode()
        rigHolder.name = "rig_holder"
        rigHolder.runAction(SCNAction.repeatForever(SCNAction.rotateBy(x: 0, y: CGFloat.pi * 2, z: 0, duration: 14.0)))
        scene.rootNode.addChildNode(rigHolder)

        let disc = SCNNode(geometry: SCNTorus(ringRadius: 0.34, pipeRadius: 0.005))
        disc.geometry?.materials = [Scene3DBuilders.emissiveMaterial(color: UIColor(hex: 0x00D4FF), transparency: 0.45)]
        disc.position = SCNVector3(0, -0.18, -0.18)
        scene.rootNode.addChildNode(disc)

        view.scene = scene
        updateWeapon(in: view)
        return view
    }

    func updateUIView(_ uiView: SCNView, context: Context) {
        updateWeapon(in: uiView)
    }

    private func updateWeapon(in view: SCNView) {
        guard let holder = view.scene?.rootNode.childNode(withName: "rig_holder", recursively: false) else { return }
        holder.childNodes.forEach { $0.removeFromParentNode() }
        let rig = Scene3DBuilders.buildWeapon(blaster: blaster, custom: custom)
        rig.root.position = SCNVector3(0, 0.02, 0.20)
        holder.addChildNode(rig.root)
    }
}

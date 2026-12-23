import SwiftUI

// MARK: - Home Screen

struct HomeView: View {
    @ObservedObject var store: GameStore

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [Color(hex: 0x070B14), Color(hex: 0x10192D), Color(hex: 0x070B14)],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            HStack(spacing: 22) {
                // Right/Primary Side: Brand + Launch Controls (RTL order)
                VStack(alignment: .leading, spacing: 14) {
                    HStack(spacing: 12) {
                        ZStack {
                            ChamferedShape(cut: 10)
                                .fill(LinearGradient(colors: [Theme.gold, Color(hex: 0xFF7A00)], startPoint: .top, endPoint: .bottom))
                                .frame(width: 54, height: 54)
                            Image(systemName: "scope")
                                .font(.system(size: 26, weight: .black))
                                .foregroundColor(.black)
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            Text(GameStore.brandNameAr)
                                .font(.system(size: 30, weight: .black))
                                .foregroundColor(.white)
                            Text("إصدار الآيفون المستقل • v3.1.0 • ARKit 360°")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundColor(Theme.gold)
                        }
                    }

                    HStack(spacing: 10) {
                        HudStatPill(icon: "bitcoinsign.circle.fill", value: "\(store.lBucks) L-Bucks", color: Theme.gold)
                        HudStatPill(icon: "target", value: "\(store.totalEliminations) إقصاء", color: Theme.cyan)
                    }

                    Button(action: { store.screen = .soloBattle }) {
                        HStack {
                            Image(systemName: "arkit")
                                .font(.title2.bold())
                            VStack(alignment: .leading, spacing: 2) {
                                Text("ابدأ القتال داخل الغرفة (ARKit 360°)")
                                    .font(.system(size: 17, weight: .black))
                                Text("5 فئات درونات • 11 زعيماً • حتى الموجة 100")
                                    .font(.system(size: 11, weight: .medium))
                                    .opacity(0.85)
                            }
                            Spacer()
                            Image(systemName: "chevron.left")
                        }
                        .foregroundColor(.black)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 14)
                        .background(ChamferedShape(cut: 12).fill(LinearGradient(colors: [Theme.gold, Color(hex: 0xFF9F1C)], startPoint: .leading, endPoint: .trailing)))
                    }

                    HStack(spacing: 12) {
                        MenuTileButton(title: "الأسلحة (23)", icon: "flame.fill", color: Theme.crimson) {
                            store.screen = .loadout
                        }
                        MenuTileButton(title: "ورشة التعديل", icon: "wrench.and.screwdriver.fill", color: Theme.cyan) {
                            store.screen = .gunsmith
                        }
                    }

                    HStack(spacing: 12) {
                        MenuTileButton(title: "اللعب المحلي LAN", icon: "wifi", color: Theme.emerald) {
                            store.screen = .lanLobby
                        }
                        MenuTileButton(title: "الإعدادات والمطور", icon: "gearshape.fill", color: Theme.violet) {
                            store.screen = .settings
                        }
                    }

                    Spacer()
                    Text("المطور: \(GameStore.developerCreditAr)")
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(Theme.textMuted)
                }
                .frame(maxWidth: 420)

                // Left/Visual Side: Live 3D Equipped Weapon Showcase
                VStack(spacing: 8) {
                    ZStack(alignment: .topLeading) {
                        GunsmithPreviewView(blaster: store.equippedBlaster, custom: store.customization)
                            .clipShape(ChamferedShape(cut: 14))
                            .overlay(ChamferedShape(cut: 14).stroke(Theme.cyan.opacity(0.55), lineWidth: 1.5))

                        VStack(alignment: .leading, spacing: 2) {
                            Text(store.equippedBlaster.nameAr)
                                .font(.system(size: 18, weight: .black))
                                .foregroundColor(.white)
                            Text("ضرر \(store.equippedBlaster.damage) • \(store.equippedBlaster.rpm) RPM • مخزن \(store.equippedBlaster.magazineSize)")
                                .font(.system(size: 11, weight: .bold))
                                .foregroundColor(Theme.gold)
                        }
                        .padding(12)
                    }
                    Text("اسحب لتدوير السلاح ثلاثي الأبعاد • يظهر بكل ملحقات الورشة")
                        .font(.system(size: 10))
                        .foregroundColor(Theme.textMuted)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .padding(20)
        }
    }
}

private struct MenuTileButton: View {
    let title: String
    let icon: String
    let color: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: icon)
                    .foregroundColor(color)
                    .font(.system(size: 16, weight: .bold))
                Text(title)
                    .font(.system(size: 14, weight: .black))
                    .foregroundColor(.white)
                Spacer()
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(ChamferedShape(cut: 10).fill(Theme.panelDark))
            .overlay(ChamferedShape(cut: 10).stroke(color.opacity(0.6), lineWidth: 1.2))
        }
    }
}

// MARK: - Solo Battle Screen (ARKit 360° + 3D Weapon Grip)

struct SoloBattleView: View {
    @ObservedObject var store: GameStore
    @StateObject private var engine = ArBattleEngine()

    var body: some View {
        ZStack {
            ArBattleView(engine: engine)
                .ignoresSafeArea()

            // Damage red vignette
            if engine.damageFlashAlpha > 0.02 {
                Color.red.opacity(engine.damageFlashAlpha * 0.38)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }

            // Center Crosshair & Hit Marker
            CrosshairOverlay(
                isLocked: engine.isAimedAtTarget,
                isADS: engine.isAimingDownSights,
                hitMarkerAlpha: engine.hitMarkerAlpha,
                hitMarkerIsCrit: engine.hitMarkerIsCrit,
                accentColor: Color(hex: store.equippedBlaster.beamColorHex)
            )

            // Main HUD Overlay
            VStack {
                // Top Bar
                HStack(alignment: .top) {
                    // Back + Wave + Score
                    HStack(spacing: 8) {
                        Button(action: { store.screen = .home }) {
                            Image(systemName: "arrow.right")
                                .font(.headline.bold())
                                .foregroundColor(.white)
                                .frame(width: 48, height: 48)
                                .background(ChamferedShape(cut: 8).fill(Color.black.opacity(0.68)))
                                .overlay(ChamferedShape(cut: 8).stroke(Theme.panelBorder, lineWidth: 1))
                        }
                        HudStatPill(icon: "waveform.path.ecg", value: "موجة \(engine.wave) (\(engine.waveEnemyRemaining))", color: Theme.gold)
                        HudStatPill(icon: "star.fill", value: "\(engine.score)", color: Theme.cyan)
                        HudStatPill(icon: "bitcoinsign.circle.fill", value: "+\(engine.sessionLBucks)", color: Theme.emerald)
                    }

                    Spacer()

                    VStack(spacing: 6) {
                        Radar360StripView(blips: engine.radarBlips)
                        if let bName = engine.activeBossName {
                            BossBarView(
                                name: bName,
                                title: engine.activeBossTitle ?? "",
                                hp: engine.activeBossHp,
                                maxHp: engine.activeBossMaxHp,
                                shield: engine.activeBossShield,
                                maxShield: engine.activeBossMaxShield
                            )
                        }
                        if let banner = engine.bannerText {
                            Text(banner)
                                .font(.system(size: 13, weight: .black))
                                .foregroundColor(Theme.gold)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 4)
                                .background(Capsule().fill(Color.black.opacity(0.75)))
                        }
                    }

                    Spacer()

                    // Recenter + Inspect + Power-Ups
                    HStack(spacing: 6) {
                        Button(action: { engine.recenterView() }) {
                            Image(systemName: "gyroscope")
                                .foregroundColor(Theme.cyan)
                                .frame(width: 48, height: 48)
                                .background(ChamferedShape(cut: 8).fill(Color.black.opacity(0.65)))
                        }
                        Button(action: { engine.triggerInspect() }) {
                            Image(systemName: "eye.fill")
                                .foregroundColor(Theme.gold)
                                .frame(width: 48, height: 48)
                                .background(ChamferedShape(cut: 8).fill(Color.black.opacity(0.65)))
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 10)

                Spacer()

                // Kill Feed (small top-ish left/bottom)
                HStack(alignment: .bottom) {
                    // HP + Visor Shield + Power-Ups
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            PowerUpButton(icon: "bolt.fill", count: engine.flashBangCharges, color: .white) {
                                engine.triggerPowerUp(.flashBang)
                            }
                            PowerUpButton(icon: "snowflake", count: engine.cooldownCharges, color: Theme.cyan) {
                                engine.triggerPowerUp(.cooldown)
                            }
                            if engine.hasCompanionDrone {
                                HudStatPill(icon: "cpu.fill", value: "حليف نشط", color: Theme.gold)
                            }
                        }

                        // Visor Shield Bar
                        HStack(spacing: 6) {
                            Image(systemName: "shield.fill").foregroundColor(Theme.cyan).font(.caption)
                            ProgressView(value: Double(engine.visorShield), total: Double(max(1, engine.maxVisorShield)))
                                .tint(Theme.cyan)
                                .frame(width: 140)
                            Text("\(engine.visorShield)").font(.system(size: 11, weight: .black)).foregroundColor(Theme.cyan)
                        }
                        // HP Bar
                        HStack(spacing: 6) {
                            Image(systemName: "heart.fill").foregroundColor(Theme.emerald).font(.caption)
                            ProgressView(value: Double(engine.hp), total: Double(max(1, engine.maxHp)))
                                .tint(engine.hp < 35 ? Theme.crimson : Theme.emerald)
                                .frame(width: 140)
                            Text("\(engine.hp)").font(.system(size: 11, weight: .black)).foregroundColor(.white)
                        }
                    }
                    .padding(10)
                    .background(ChamferedShape(cut: 10).fill(Color.black.opacity(0.58)))

                    Spacer()

                    // Right Controls: Ammo + Heat + ADS + Reload + Fire Trigger
                    VStack(alignment: .trailing, spacing: 8) {
                        HStack(spacing: 10) {
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(engine.isReloading ? "جاري التلقيم..." : "\(engine.ammo) / \(engine.maxAmmo)")
                                    .font(.system(size: 16, weight: .black))
                                    .foregroundColor(engine.isOverheated ? Theme.crimson : .white)
                                ProgressView(value: Double(engine.heat), total: 1.0)
                                    .tint(engine.isOverheated ? Theme.crimson : (engine.heat > 0.7 ? Theme.gold : Theme.cyan))
                                    .frame(width: 110)
                            }
                        }

                        HStack(spacing: 10) {
                            Button(action: { engine.toggleADS() }) {
                                Text(engine.isAimingDownSights ? "إلغاء المنظار" : "منظار ADS")
                                    .font(.system(size: 13, weight: .black))
                                    .foregroundColor(engine.isAimingDownSights ? .black : Theme.cyan)
                                    .frame(width: 96, height: 50)
                                    .background(ChamferedShape(cut: 10).fill(engine.isAimingDownSights ? Theme.cyan : Color.black.opacity(0.70)))
                                    .overlay(ChamferedShape(cut: 10).stroke(Theme.cyan, lineWidth: 1.4))
                            }

                            Button(action: { engine.startReload() }) {
                                Image(systemName: "arrow.triangle.2.circlepath")
                                    .font(.title3.bold())
                                    .foregroundColor(.white)
                                    .frame(width: 56, height: 56)
                                    .background(Circle().fill(Color.black.opacity(0.70)))
                                    .overlay(Circle().stroke(Theme.gold, lineWidth: 1.5))
                            }

                            // Hold-to-fire trigger
                            Circle()
                                .fill(engine.isFiring ? Theme.crimson : Theme.gold)
                                .frame(width: 82, height: 82)
                                .overlay(
                                    VStack(spacing: 2) {
                                        Image(systemName: "scope")
                                            .font(.title2.bold())
                                        Text("إطلاق")
                                            .font(.system(size: 11, weight: .black))
                                    }
                                    .foregroundColor(.black)
                                )
                                .gesture(
                                    DragGesture(minimumDistance: 0)
                                        .onChanged { _ in
                                            if !engine.isFiring { engine.setFiring(true) }
                                        }
                                        .onEnded { _ in
                                            engine.setFiring(false)
                                        }
                                )
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 12)
            }

            // Boss-Core Perk Selection Overlay
            if let choices = engine.pendingBossChoices {
                BossCorePerkOverlayView(choices: choices) { perk in
                    engine.selectBossCorePerk(perk)
                }
            }

            // Game Over / Victory Overlay
            if engine.isGameOver || engine.isVictory {
                ZStack {
                    Color.black.opacity(0.80).ignoresSafeArea()
                    VStack(spacing: 14) {
                        Text(engine.isVictory ? "🏆 انتصار الموجة \(engine.wave)!" : "انتهت الجولة")
                            .font(.system(size: 26, weight: .black))
                            .foregroundColor(engine.isVictory ? Theme.gold : Theme.crimson)
                        Text("النقاط: \(engine.score) • الإقصاءات: \(engine.eliminations) • +L-Bucks: \(engine.sessionLBucks)")
                            .font(.subheadline.bold())
                            .foregroundColor(.white)
                        HStack(spacing: 14) {
                            if engine.isVictory && engine.wave < SoloBossCatalog.overchargeMaxWave {
                                Button("⚡ الشحن الفائق حتى 100") {
                                    engine.continueOvercharge()
                                }
                                .padding(.horizontal, 18)
                                .padding(.vertical, 12)
                                .background(ChamferedShape(cut: 10).fill(Theme.gold))
                                .foregroundColor(.black)
                                .font(.system(size: 14, weight: .black))
                            }
                            Button("إعادة اللعب") {
                                engine.startNewMatch()
                            }
                            .padding(.horizontal, 18)
                            .padding(.vertical, 12)
                            .background(ChamferedShape(cut: 10).fill(Theme.cyan))
                            .foregroundColor(.black)
                            .font(.system(size: 14, weight: .black))

                            Button("الرئيسية") {
                                store.screen = .home
                            }
                            .padding(.horizontal, 18)
                            .padding(.vertical, 12)
                            .background(ChamferedShape(cut: 10).fill(Theme.panelDark))
                            .foregroundColor(.white)
                            .font(.system(size: 14, weight: .black))
                        }
                    }
                    .padding(24)
                    .background(ChamferedShape(cut: 14).fill(Theme.panelDark))
                    .overlay(ChamferedShape(cut: 14).stroke(Theme.gold, lineWidth: 1.5))
                }
            }
        }
        .onAppear {
            SoundEngine.shared.soundEnabled = store.soundEnabled
            SoundEngine.shared.hapticsEnabled = store.hapticsEnabled
            engine.configure(
                blaster: store.equippedBlaster,
                custom: store.customization,
                onRewardLBucks: { amt in store.lBucks += amt },
                onEliminationLogged: { store.totalEliminations += 1 }
            )
        }
    }
}

private struct PowerUpButton: View {
    let icon: String
    let count: Int
    let color: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                Image(systemName: icon).foregroundColor(count > 0 ? color : .gray)
                Text("\(count)").font(.system(size: 12, weight: .black)).foregroundColor(.white)
            }
            .frame(width: 52, height: 48)
            .background(ChamferedShape(cut: 8).fill(Color.black.opacity(0.68)))
            .overlay(ChamferedShape(cut: 8).stroke(count > 0 ? color.opacity(0.7) : .gray.opacity(0.3), lineWidth: 1))
        }
        .disabled(count <= 0)
    }
}

// MARK: - Loadout Screen (23 Blasters + "أسلحتي")

struct LoadoutView: View {
    @ObservedObject var store: GameStore
    @State private var showOwnedOnly = false
    @State private var selectedCategory: WeaponCategory? = nil

    private var filteredBlasters: [BlasterItem] {
        LightWarsCatalog.blasters.filter { b in
            (!showOwnedOnly || store.unlockedBlasterIds.contains(b.id)) &&
            (selectedCategory == nil || b.category == selectedCategory)
        }
    }

    var body: some View {
        ZStack {
            Theme.bgDark.ignoresSafeArea()
            VStack(spacing: 12) {
                HStack {
                    Button(action: { store.screen = .home }) {
                        Label("عودة", systemImage: "arrow.right")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .frame(minHeight: 48)
                            .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                    }
                    Text("قائمة الأسلحة (\(filteredBlasters.count))")
                        .font(.system(size: 20, weight: .black))
                        .foregroundColor(.white)
                    Spacer()
                    Toggle("أسلحتي", isOn: $showOwnedOnly)
                        .toggleStyle(SwitchToggleStyle(tint: Theme.gold))
                        .foregroundColor(Theme.gold)
                        .fixedSize()
                }

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        FilterChip(title: "الكل", isActive: selectedCategory == nil) { selectedCategory = nil }
                        ForEach(WeaponCategory.allCases) { cat in
                            FilterChip(title: cat.labelAr, isActive: selectedCategory == cat) { selectedCategory = cat }
                        }
                    }
                }

                ScrollView {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 200), spacing: 12)], spacing: 12) {
                        ForEach(filteredBlasters) { blaster in
                            let isEquipped = store.selectedBlasterId == blaster.id
                            Button(action: { store.selectedBlasterId = blaster.id }) {
                                VStack(alignment: .leading, spacing: 6) {
                                    HStack {
                                        Text(blaster.nameAr)
                                            .font(.system(size: 16, weight: .black))
                                            .foregroundColor(.white)
                                        Spacer()
                                        Text(blaster.rarity.labelAr)
                                            .font(.system(size: 10, weight: .black))
                                            .foregroundColor(blaster.rarity.color)
                                    }
                                    Text(blaster.featureAr)
                                        .font(.system(size: 11))
                                        .foregroundColor(Theme.textMuted)
                                        .lineLimit(2)
                                    HStack {
                                        Text("ضرر \(blaster.damage)")
                                        Text("• \(blaster.rpm) RPM")
                                        Text("• مخزن \(blaster.magazineSize)")
                                    }
                                    .font(.system(size: 11, weight: .bold))
                                    .foregroundColor(Theme.gold)
                                    Text(isEquipped ? "مجهّز الآن ✓" : "اضغط للتجهيز")
                                        .font(.system(size: 11, weight: .black))
                                        .foregroundColor(isEquipped ? Theme.emerald : Theme.cyan)
                                }
                                .padding(12)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(ChamferedShape(cut: 10).fill(Theme.panelDark))
                                .overlay(ChamferedShape(cut: 10).stroke(isEquipped ? Theme.emerald : blaster.rarity.color.opacity(0.65), lineWidth: isEquipped ? 2 : 1))
                            }
                        }
                    }
                }
            }
            .padding(16)
        }
    }
}

private struct FilterChip: View {
    let title: String
    let isActive: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 12, weight: .black))
                .foregroundColor(isActive ? .black : .white)
                .padding(.horizontal, 14)
                .frame(minHeight: 40)
                .background(Capsule().fill(isActive ? Theme.gold : Theme.panelDark))
        }
    }
}

// MARK: - Gunsmith 3D Screen (All 9 Slots + Live 3D Viewer)

struct GunsmithView: View {
    @ObservedObject var store: GameStore
    @State private var activeSlot: AttachmentSlot = .optic

    var body: some View {
        ZStack {
            Theme.bgDark.ignoresSafeArea()
            VStack(spacing: 10) {
                HStack {
                    Button(action: { store.screen = .home }) {
                        Label("عودة", systemImage: "arrow.right")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .frame(minHeight: 48)
                            .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                    }
                    Text("ورشة تعديل السلاح 3D — \(store.equippedBlaster.nameAr)")
                        .font(.system(size: 18, weight: .black))
                        .foregroundColor(.white)
                    Spacer()
                    HudStatPill(icon: "flame.fill", value: "ضرر \(store.equippedBlaster.damage)", color: Theme.crimson)
                    HudStatPill(icon: "speedometer", value: "\(store.equippedBlaster.rpm) RPM", color: Theme.cyan)
                    HudStatPill(icon: "rectangle.stack.fill", value: "\(store.equippedBlaster.magazineSize)", color: Theme.gold)
                }

                HStack(spacing: 14) {
                    // Live 3D Rotating Weapon Model
                    GunsmithPreviewView(blaster: store.equippedBlaster, custom: store.customization)
                        .clipShape(ChamferedShape(cut: 14))
                        .overlay(ChamferedShape(cut: 14).stroke(Theme.cyan.opacity(0.6), lineWidth: 1.5))
                        .frame(maxWidth: .infinity, maxHeight: .infinity)

                    // Right Attachment Selector Panel
                    VStack(spacing: 8) {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(AttachmentSlot.allCases) { slot in
                                    FilterChip(title: slot.labelAr, isActive: activeSlot == slot) {
                                        activeSlot = slot
                                    }
                                }
                            }
                        }

                        ScrollView {
                            VStack(spacing: 8) {
                                ForEach(GunsmithCatalog.items(for: activeSlot)) { item in
                                    let selected = store.customization.id(for: activeSlot) == item.id
                                    Button(action: {
                                        store.customization.set(item.id, for: activeSlot)
                                    }) {
                                        HStack {
                                            Circle()
                                                .fill(Color(hex: item.colorHex))
                                                .frame(width: 20, height: 20)
                                                .overlay(Circle().stroke(Color.white.opacity(0.6), lineWidth: 1))
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(item.nameAr)
                                                    .font(.system(size: 13, weight: .black))
                                                    .foregroundColor(.white)
                                                Text(item.descAr)
                                                    .font(.system(size: 10))
                                                    .foregroundColor(Theme.textMuted)
                                            }
                                            Spacer()
                                            if selected {
                                                Image(systemName: "checkmark.circle.fill")
                                                    .foregroundColor(Theme.emerald)
                                            }
                                        }
                                        .padding(10)
                                        .frame(minHeight: 48)
                                        .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                                        .overlay(ChamferedShape(cut: 8).stroke(selected ? Theme.emerald : Theme.panelBorder, lineWidth: selected ? 1.8 : 1))
                                    }
                                }
                            }
                        }
                    }
                    .frame(width: 320)
                }
            }
            .padding(14)
        }
    }
}

// MARK: - MultipeerConnectivity LAN Lobby (Offline Wi-Fi / Bluetooth)

struct LanLobbyView: View {
    @ObservedObject var store: GameStore
    @StateObject private var lan = LanManager(playerName: "iPhone-Player")

    var body: some View {
        ZStack {
            Theme.bgDark.ignoresSafeArea()
            VStack(spacing: 14) {
                HStack {
                    Button(action: {
                        lan.stopAll()
                        store.screen = .home
                    }) {
                        Label("عودة", systemImage: "arrow.right")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .frame(minHeight: 48)
                            .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                    }
                    Text("اللعب المحلي LAN (بدون إنترنت)")
                        .font(.system(size: 20, weight: .black))
                        .foregroundColor(.white)
                    Spacer()
                }

                Text(lan.statusMessage)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(Theme.cyan)

                Picker("الطور", selection: $lan.selectedMode) {
                    ForEach(GameMode.allCases) { mode in
                        Text(mode.labelAr).tag(mode)
                    }
                }
                .pickerStyle(.segmented)

                HStack(spacing: 12) {
                    Button(action: { lan.startHosting() }) {
                        Label("استضافة غرفة", systemImage: "antenna.radiowaves.left.and.right")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.black)
                            .frame(maxWidth: .infinity, minHeight: 50)
                            .background(ChamferedShape(cut: 10).fill(Theme.gold))
                    }
                    Button(action: { lan.startJoining() }) {
                        Label("بحث عن غرف قريبة", systemImage: "magnifyingglass")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.black)
                            .frame(maxWidth: .infinity, minHeight: 50)
                            .background(ChamferedShape(cut: 10).fill(Theme.cyan))
                    }
                    Button(action: { lan.stopAll() }) {
                        Text("إيقاف")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.white)
                            .frame(width: 90, minHeight: 50)
                            .background(ChamferedShape(cut: 10).fill(Theme.crimson))
                    }
                }

                HStack(spacing: 16) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("الغرف القريبة (\(lan.discoveredPeers.count))")
                            .font(.headline.bold()).foregroundColor(Theme.gold)
                        ScrollView {
                            ForEach(lan.discoveredPeers) { peer in
                                Button(action: { lan.invitePeer(peer) }) {
                                    HStack {
                                        Text(peer.displayName).foregroundColor(.white).font(.body.bold())
                                        Spacer()
                                        Text("انضمام").foregroundColor(Theme.emerald).font(.caption.bold())
                                    }
                                    .padding(10)
                                    .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                                }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("الأجهزة المتصلة (\(lan.connectedPeers.count))")
                            .font(.headline.bold()).foregroundColor(Theme.emerald)
                        ScrollView {
                            ForEach(lan.connectedPeers) { peer in
                                HStack {
                                    Image(systemName: "checkmark.seal.fill").foregroundColor(Theme.emerald)
                                    Text(peer.displayName).foregroundColor(.white)
                                    Spacer()
                                }
                                .padding(10)
                                .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .padding(18)
        }
    }
}

// MARK: - Settings & Developer Credit Screen

struct SettingsView: View {
    @ObservedObject var store: GameStore

    var body: some View {
        ZStack {
            Theme.bgDark.ignoresSafeArea()
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    Button(action: { store.screen = .home }) {
                        Label("عودة", systemImage: "arrow.right")
                            .font(.system(size: 14, weight: .black))
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .frame(minHeight: 48)
                            .background(ChamferedShape(cut: 8).fill(Theme.panelDark))
                    }
                    Text("الإعدادات ومعلومات اللعبة")
                        .font(.system(size: 20, weight: .black))
                        .foregroundColor(.white)
                    Spacer()
                }

                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Text("اسم اللاعب:")
                            .foregroundColor(Theme.textMuted)
                        TextField("مقاتل-iOS", text: $store.playerName)
                            .textFieldStyle(.roundedBorder)
                            .frame(maxWidth: 260)
                    }
                    Toggle("المؤثرات الصوتية", isOn: $store.soundEnabled)
                        .foregroundColor(.white)
                        .tint(Theme.gold)
                    Toggle("الاهتزاز التفاعلي (Haptics)", isOn: $store.hapticsEnabled)
                        .foregroundColor(.white)
                        .tint(Theme.cyan)
                }
                .padding(16)
                .background(ChamferedShape(cut: 12).fill(Theme.panelDark))

                VStack(alignment: .leading, spacing: 6) {
                    Text(GameStore.brandNameAr)
                        .font(.system(size: 20, weight: .black))
                        .foregroundColor(Theme.gold)
                    Text("تطوير وتصميم: \(GameStore.developerCreditAr)")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                    Text("الإصدار: v3.1.0 (Build 7) • iOS 16+ • Swift 5.9 + ARKit + SceneKit + MultipeerConnectivity")
                        .font(.caption)
                        .foregroundColor(Theme.textMuted)
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(ChamferedShape(cut: 12).fill(Theme.panelDark))
                .overlay(ChamferedShape(cut: 12).stroke(Theme.gold.opacity(0.6), lineWidth: 1))

                Spacer()
            }
            .padding(18)
        }
    }
}

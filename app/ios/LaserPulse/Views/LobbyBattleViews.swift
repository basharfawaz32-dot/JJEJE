import SwiftUI

// MARK: - 3) HostLobbyView (Cross-Play Wi-Fi Room Setup)

struct HostLobbyView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_arena_bg", opacity: 0.30)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: "إعداد الغرفة المحلية",
                    subtitle: "تقبل لاعبي آيفون وأندرويد على نفس شبكة Wi-Fi",
                    onBack: {
                        lan.stopHost()
                        store.screen = .home
                    },
                    trailingText: "IP: \(lan.localIp)"
                )

                HStack(spacing: 12) {
                    // Left: Settings & Start
                    VStack(spacing: 10) {
                        LWCard(accent: pal.broadcastRed) {
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    Text("رمز الغرفة")
                                        .font(LWFont.cairo(11, weight: .bold))
                                        .foregroundColor(pal.studioMuted)
                                    Spacer()
                                    Text(lan.roomCode)
                                        .font(LWFont.mono(22, weight: .bold))
                                        .foregroundColor(pal.broadcastRed)
                                }

                                Text("اختر نمط اللعب")
                                    .font(LWFont.cairo(11, weight: .bold))
                                    .foregroundColor(pal.studioMuted)

                                HStack(spacing: 6) {
                                    ForEach(GameMode.allCases) { mode in
                                        let active = lan.config.mode == mode
                                        Button {
                                            var cfg = lan.config
                                            cfg.mode = mode
                                            lan.updateConfig(cfg)
                                        } label: {
                                            Text(mode.shortAr)
                                                .font(LWFont.alexandria(11, weight: .bold))
                                                .foregroundColor(active ? .white : pal.studioInk)
                                                .frame(maxWidth: .infinity, minHeight: 48)
                                                .background(ChamferedRectShape(cut: 7).fill(active ? pal.broadcastRed : pal.studioPanel))
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }

                                HStack(spacing: 8) {
                                    chipGroup(title: "المدة", options: [120, 180, 300], selected: lan.config.durationSec, label: { "\($0 / 60)د" }) { v in
                                        var cfg = lan.config; cfg.durationSec = v; lan.updateConfig(cfg)
                                    }
                                    chipGroup(title: "الصحة", options: [250, 500, 1000], selected: lan.config.maxHp, label: { "\($0)" }) { v in
                                        var cfg = lan.config; cfg.maxHp = v; lan.updateConfig(cfg)
                                    }
                                }
                            }
                        }

                        if lan.config.mode.isTeamMode {
                            LWSecondaryButton(title: "تبديل فريقي (ألفا / برافو)", icon: "arrow.left.arrow.right", accent: pal.alphaBlue) {
                                lan.toggleLocalTeam()
                            }
                            .frame(maxWidth: .infinity)
                        }

                        LWPrimaryButton(
                            title: "ابدأ المعركة الآن",
                            subtitle: "\(lan.players.count) / \(lan.config.maxPlayers) لاعب جاهز",
                            icon: "play.fill",
                            color: pal.tacticalGreen
                        ) {
                            lan.hostStartMatch()
                        }
                        Spacer(minLength: 0)
                    }
                    .frame(maxWidth: 340)

                    // Right: Connected Players List
                    LWCard(padding: 12) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("اللاعبون المتصلون (\(lan.players.count)/\(lan.config.maxPlayers))")
                                .font(LWFont.alexandria(14, weight: .heavy))
                                .foregroundColor(pal.studioInk)

                            ScrollView {
                                VStack(spacing: 6) {
                                    ForEach(lan.players) { p in
                                        HStack(spacing: 8) {
                                            Circle()
                                                .fill(p.team.color)
                                                .frame(width: 12, height: 12)
                                            Text(p.name)
                                                .font(LWFont.alexandria(12, weight: .bold))
                                                .foregroundColor(pal.studioInk)
                                            if p.isHost {
                                                Text("مضيف")
                                                    .font(LWFont.cairo(9, weight: .bold))
                                                    .foregroundColor(pal.tungstenGold)
                                            }
                                            Spacer()
                                            Text(p.team.labelAr)
                                                .font(LWFont.cairo(11, weight: .bold))
                                                .foregroundColor(p.team.color)
                                        }
                                        .padding(10)
                                        .background(pal.studioPanel)
                                        .clipShape(ChamferedRectShape(cut: 7))
                                    }
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }

    private func chipGroup(title: String, options: [Int], selected: Int, label: @escaping (Int) -> String, onPick: @escaping (Int) -> Void) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(LWFont.cairo(10, weight: .bold))
                .foregroundColor(pal.studioMuted)
            HStack(spacing: 4) {
                ForEach(options, id: \.self) { opt in
                    let active = opt == selected
                    Button { onPick(opt) } label: {
                        Text(label(opt))
                            .font(LWFont.chakra(11, weight: .bold))
                            .foregroundColor(active ? .white : pal.studioInk)
                            .frame(maxWidth: .infinity, minHeight: 40)
                            .background(ChamferedRectShape(cut: 6).fill(active ? pal.alphaBlue : pal.studioPanel))
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}

// MARK: - 4) JoinLobbyView (UDP Auto-Discovery + Manual IP)

struct JoinLobbyView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @State private var manualIp: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_arena_bg", opacity: 0.30)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: "الانضمام لغرفة Wi-Fi",
                    subtitle: "يبحث تلقائياً عن غرف أندرويد وآيفون القريبة",
                    onBack: {
                        lan.stopDiscovery()
                        store.screen = .home
                    }
                )

                HStack(spacing: 12) {
                    // Discovered Rooms
                    LWCard(accent: pal.alphaBlue) {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text("الغرف المكتشفة")
                                    .font(LWFont.alexandria(14, weight: .heavy))
                                    .foregroundColor(pal.studioInk)
                                Spacer()
                                ProgressView()
                            }

                            if lan.discoveredRooms.isEmpty {
                                Spacer()
                                VStack(spacing: 8) {
                                    Image(systemName: "wifi.exclamationmark")
                                        .font(.system(size: 32))
                                        .foregroundColor(pal.studioMuted)
                                    Text("جاري البحث عبر UDP 45456...\nتأكد من اتصال الجهازين بنفس الشبكة.")
                                        .font(LWFont.cairo(12))
                                        .foregroundColor(pal.studioMuted)
                                        .multilineTextAlignment(.center)
                                }
                                .frame(maxWidth: .infinity)
                                Spacer()
                            } else {
                                ScrollView {
                                    VStack(spacing: 8) {
                                        ForEach(lan.discoveredRooms) { room in
                                            Button {
                                                lan.joinRoom(ip: room.hostIp, port: UInt16(room.port), store: store)
                                            } label: {
                                                HStack {
                                                    VStack(alignment: .leading, spacing: 2) {
                                                        Text("\(room.hostName) • \(room.roomCode)")
                                                            .font(LWFont.alexandria(13, weight: .bold))
                                                            .foregroundColor(pal.studioInk)
                                                        Text("\(room.mode.shortAr) • \(room.hostIp)")
                                                            .font(LWFont.mono(10))
                                                            .foregroundColor(pal.studioMuted)
                                                    }
                                                    Spacer()
                                                    Text("\(room.playerCount)/\(room.maxPlayers)")
                                                        .font(LWFont.chakra(12, weight: .bold))
                                                        .foregroundColor(pal.tacticalGreen)
                                                }
                                                .padding(10)
                                                .frame(minHeight: 54)
                                                .background(pal.studioPanel)
                                                .clipShape(ChamferedRectShape(cut: 8))
                                            }
                                            .buttonStyle(.plain)
                                        }
                                    }
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }

                    // Manual IP Join
                    LWCard(padding: 14) {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("انضمام يدوي عبر IP")
                                .font(LWFont.alexandria(14, weight: .heavy))
                                .foregroundColor(pal.studioInk)

                            TextField("مثال: 192.168.1.24", text: $manualIp)
                                .font(LWFont.mono(14))
                                .keyboardType(.numbersAndPunctuation)
                                .padding(.horizontal, 12)
                                .frame(minHeight: 48)
                                .background(pal.studioPanel)
                                .clipShape(ChamferedRectShape(cut: 8))
                                .foregroundColor(pal.studioInk)

                            LWPrimaryButton(
                                title: "اتصال بالغرفة",
                                icon: "bolt.horizontal.fill",
                                color: pal.alphaBlue,
                                compact: true
                            ) {
                                lan.joinRoom(ip: manualIp, store: store)
                            }

                            if let status = lan.statusMessage {
                                Text(status)
                                    .font(LWFont.cairo(11, weight: .semibold))
                                    .foregroundColor(pal.tungstenGold)
                            }

                            if lan.isConnectedToHost {
                                LWCard(accent: pal.tacticalGreen, padding: 8) {
                                    HStack {
                                        Text("متصل بالغرفة: \(lan.roomCode)")
                                            .font(LWFont.alexandria(12, weight: .bold))
                                            .foregroundColor(pal.tacticalGreen)
                                        Spacer()
                                        if lan.config.mode.isTeamMode {
                                            Button("تبديل الفريق") { lan.toggleLocalTeam() }
                                                .font(LWFont.cairo(11, weight: .bold))
                                        }
                                    }
                                }
                            }
                            Spacer(minLength: 0)
                        }
                    }
                    .frame(width: 270)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }
}

// MARK: - 5) LanBattleView (Live ARKit 360° + Handless 3D Blaster + ADS + Inspect)

struct LanBattleView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @StateObject private var battleCtrl = ArBattleController()
    @State private var selectedTargetId: String? = nil

    private var localPlayer: PlayerState? {
        lan.players.first { $0.id == store.playerId }
    }

    private var enemyPlayers: [PlayerState] {
        lan.players.filter { p in
            p.id != store.playerId && (!lan.config.mode.isTeamMode || p.team != localPlayer?.team)
        }
    }

    var body: some View {
        ZStack {
            // Live ARKit Camera + Clean Handless 3D Blaster
            ArLanBattleView(
                blaster: store.selectedBlaster,
                customization: store.customization,
                cameraEnabled: store.cameraEnabled,
                gyroEnabled: store.gyroAimEnabled,
                isAds: store.isAds,
                inspectActive: store.inspectActive,
                isReloading: store.isReloading,
                controller: battleCtrl
            )
            .ignoresSafeArea()

            // Reticle (Center-Eye Aligned)
            Circle()
                .stroke(store.isAds ? Color(hex: 0xF5B700) : Color.white.opacity(0.85), lineWidth: store.isAds ? 2 : 1.4)
                .frame(width: store.isAds ? 22 : 30, height: store.isAds ? 22 : 30)
                .overlay(Circle().fill(store.selectedBlaster.bulletColor).frame(width: 5, height: 5))
                .allowsHitTesting(false)

            // Damage / Flash Overlays
            if store.damageFlashAlpha > 0.01 {
                Color.red.opacity(store.damageFlashAlpha * 0.42).ignoresSafeArea().allowsHitTesting(false)
            }
            if store.flashedByEnemyAlpha > 0.01 {
                Color.white.opacity(store.flashedByEnemyAlpha).ignoresSafeArea().allowsHitTesting(false)
            }

            // Battle HUD
            VStack {
                // Top Bar: Score, Timer, Leave
                HStack(spacing: 10) {
                    Button {
                        lan.stopAll()
                        store.screen = .home
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(.white)
                            .frame(width: 48, height: 48)
                            .background(Color.black.opacity(0.55))
                            .clipShape(ChamferedRectShape(cut: 8))
                    }
                    .accessibilityLabel("خروج من المعركة")

                    HStack(spacing: 12) {
                        if lan.config.mode.isTeamMode {
                            let alpha = lan.players.filter { $0.team == .alpha }.reduce(0) { $0 + $1.eliminations }
                            let bravo = lan.players.filter { $0.team == .bravo }.reduce(0) { $0 + $1.eliminations }
                            Text("ألفا \(alpha)")
                                .font(LWFont.chakra(15, weight: .bold))
                                .foregroundColor(Color(hex: 0x29A0FF))
                            Text(formatTime(lan.timeRemainingSec))
                                .font(LWFont.mono(16, weight: .bold))
                                .foregroundColor(.white)
                            Text("\(bravo) برافو")
                                .font(LWFont.chakra(15, weight: .bold))
                                .foregroundColor(Color(hex: 0xFF3B52))
                        } else {
                            Text(formatTime(lan.timeRemainingSec))
                                .font(LWFont.mono(16, weight: .bold))
                                .foregroundColor(Color(hex: 0xF5B700))
                        }
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Color.black.opacity(0.62))
                    .clipShape(ChamferedRectShape(cut: 9))

                    Spacer()

                    // Killfeed
                    VStack(alignment: .trailing, spacing: 3) {
                        ForEach(store.killFeed.prefix(2)) { item in
                            Text(item.text)
                                .font(LWFont.cairo(10, weight: .bold))
                                .foregroundColor(item.color)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(Color.black.opacity(0.6))
                                .clipShape(Capsule())
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.top, 8)

                // Enemy Quick Target Chips (Wi-Fi LAN Lock)
                if !enemyPlayers.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(enemyPlayers) { enemy in
                                let picked = selectedTargetId == enemy.id
                                Button {
                                    selectedTargetId = enemy.id
                                } label: {
                                    HStack(spacing: 5) {
                                        Circle().fill(enemy.team.color).frame(width: 8, height: 8)
                                        Text("\(enemy.name) (\(enemy.hp))")
                                            .font(LWFont.cairo(10, weight: .bold))
                                            .foregroundColor(.white)
                                    }
                                    .padding(.horizontal, 10)
                                    .frame(minHeight: 36)
                                    .background(picked ? Color(hex: 0xD31F3C).opacity(0.85) : Color.black.opacity(0.5))
                                    .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(.horizontal, 14)
                    }
                }

                Spacer()

                // Bottom HUD: HP + PowerUps | ADS/Inspect/Reload/Fire
                HStack(alignment: .bottom) {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 6) {
                            powerUpButton(type: .flashBang, charges: store.flashCharges, icon: "sun.max.fill")
                            powerUpButton(type: .cooldown, charges: store.cooldownCharges, icon: "snowflake")
                        }
                        HStack(spacing: 10) {
                            let hp = localPlayer?.hp ?? lan.config.maxHp
                            Text("HP \(hp)")
                                .font(LWFont.chakra(18, weight: .heavy))
                                .foregroundColor(hp > lan.config.maxHp / 3 ? Color(hex: 0x22C574) : Color(hex: 0xFF3B52))
                            Text("\(store.ammoInMag) / \(store.selectedBlaster.magazineSize)")
                                .font(LWFont.mono(15, weight: .bold))
                                .foregroundColor(.white)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Color.black.opacity(0.65))
                        .clipShape(ChamferedRectShape(cut: 8))
                    }

                    Spacer()

                    HStack(spacing: 10) {
                        battleIconButton(icon: "scope", label: "تصويب", active: store.isAds) {
                            store.isAds.toggle()
                        }
                        battleIconButton(icon: "eye.fill", label: "فحص", active: store.inspectActive) {
                            store.inspectActive.toggle()
                        }
                        battleIconButton(icon: "arrow.clockwise", label: "تلقيم", active: store.isReloading) {
                            triggerReload()
                        }

                        // Primary Fire Button
                        Button {
                            fireWeapon()
                        } label: {
                            ZStack {
                                Circle()
                                    .fill(Color(hex: 0xD31F3C).opacity(0.92))
                                    .frame(width: 74, height: 74)
                                    .overlay(Circle().stroke(Color.white.opacity(0.7), lineWidth: 2))
                                Image(systemName: "flame.fill")
                                    .font(.system(size: 28, weight: .bold))
                                    .foregroundColor(.white)
                            }
                        }
                        .accessibilityLabel("إطلاق النار")
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 12)
            }

            if store.countdownValue > 0 {
                ZStack {
                    Color.black.opacity(0.45).ignoresSafeArea()
                    Text("\(store.countdownValue)")
                        .font(LWFont.chakra(84, weight: .black))
                        .foregroundColor(Color(hex: 0xF5B700))
                }
            }
        }
        .onAppear {
            store.isAds = false
            store.inspectActive = false
            store.ammoInMag = store.selectedBlaster.magazineSize
            if selectedTargetId == nil { selectedTargetId = enemyPlayers.first?.id }
        }
    }

    private func fireWeapon() {
        guard store.countdownValue == 0, !store.isReloading else { return }
        if store.ammoInMag <= 0 {
            triggerReload()
            return
        }
        store.ammoInMag -= 1
        let w = store.selectedBlaster
        battleCtrl.triggerShot(blaster: w)
        SoundEngine.shared.playShot(heavy: w.category == .heavy || w.category == .shotgun)
        let target = selectedTargetId ?? enemyPlayers.first?.id
        lan.sendShot(damage: w.damage, targetId: target, colorHex: w.bulletArgB)
        if store.ammoInMag == 0 { triggerReload() }
    }

    private func triggerReload() {
        guard !store.isReloading else { return }
        store.isReloading = true
        SoundEngine.shared.playReload()
        let sec = Double(store.selectedBlaster.reloadMs) / 1000.0
        DispatchQueue.main.asyncAfter(deadline: .now() + sec) {
            store.ammoInMag = store.selectedBlaster.magazineSize
            store.isReloading = false
        }
    }

    private func powerUpButton(type: PowerUpType, charges: Int, icon: String) -> some View {
        Button {
            guard charges > 0 else { return }
            SoundEngine.shared.playPowerUp()
            if type == .flashBang {
                store.flashCharges -= 1
                lan.sendPowerUp(.flashBang)
                store.pushKillFeed("أطلقت قنبلة صاعقة!", color: .white)
            } else {
                store.cooldownCharges -= 1
                store.ammoInMag = store.selectedBlaster.magazineSize
                store.isReloading = false
                store.heat = 0
                store.isOverheated = false
                store.pushKillFeed("تم تبريد وإعادة تعبئة السلاح", color: Color(hex: 0x00D4FF))
            }
        } label: {
            HStack(spacing: 4) {
                Image(systemName: icon).font(.system(size: 13, weight: .bold))
                Text("\(charges)").font(LWFont.chakra(12, weight: .bold))
            }
            .foregroundColor(.white)
            .padding(.horizontal, 10)
            .frame(minHeight: 48)
            .background(Color.black.opacity(charges > 0 ? 0.65 : 0.30))
            .clipShape(ChamferedRectShape(cut: 7))
            .overlay(ChamferedRectShape(cut: 7).stroke(type.color.opacity(charges > 0 ? 0.8 : 0.25), lineWidth: 1))
        }
        .accessibilityLabel(type.labelAr)
    }

    private func battleIconButton(icon: String, label: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 2) {
                Image(systemName: icon).font(.system(size: 16, weight: .bold))
                Text(label).font(LWFont.cairo(9, weight: .bold))
            }
            .foregroundColor(active ? .black : .white)
            .frame(width: 54, height: 54)
            .background(active ? Color(hex: 0xF5B700) : Color.black.opacity(0.60))
            .clipShape(ChamferedRectShape(cut: 9))
            .overlay(ChamferedRectShape(cut: 9).stroke(Color.white.opacity(0.35), lineWidth: 1))
        }
        .accessibilityLabel(label)
    }

    private func formatTime(_ sec: Int) -> String {
        String(format: "%02d:%02d", max(0, sec) / 60, max(0, sec) % 60)
    }
}

// MARK: - 6) MatchResultView

struct MatchResultView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let res = store.lastMatchResult
        ZStack {
            LWStudioBackdrop(imageName: "img_arena_bg", opacity: 0.35)

            HStack(spacing: 16) {
                VStack(spacing: 12) {
                    Image(systemName: "trophy.fill")
                        .font(.system(size: 56))
                        .foregroundColor((res?.victory ?? false) ? pal.tungstenGold : pal.broadcastRed)
                    Text(res?.winningLabelAr ?? "انتهت الجولة")
                        .font(LWFont.alexandria(24, weight: .black))
                        .foregroundColor(pal.studioInk)
                        .multilineTextAlignment(.center)
                    if let r = res {
                        Text("+\(r.xpEarned) XP \(r.leveledUp ? "• ارتقاء بالمستوى!" : "")")
                            .font(LWFont.chakra(14, weight: .bold))
                            .foregroundColor(pal.tacticalGreen)
                        if let box = r.lootBoxRarity {
                            Text("حصلت على صندوق \(box.labelAr)!")
                                .font(LWFont.cairo(12, weight: .bold))
                                .foregroundColor(box.color)
                        }
                    }
                    HStack(spacing: 8) {
                        LWPrimaryButton(title: "الغرفة", icon: "arrow.counterclockwise", color: pal.tacticalGreen, compact: true) {
                            store.screen = lan.isHosting ? .hostLobby : .joinLobby
                        }
                        LWSecondaryButton(title: "الرئيسية", icon: "house.fill", accent: pal.alphaBlue) {
                            lan.stopAll()
                            store.screen = .home
                        }
                    }
                }
                .frame(maxWidth: 300)

                LWCard(padding: 12) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("جدول النتائج")
                            .font(LWFont.alexandria(16, weight: .heavy))
                            .foregroundColor(pal.studioInk)
                        ScrollView {
                            VStack(spacing: 6) {
                                ForEach(Array((res?.players ?? lan.players).enumerated()), id: \.element.id) { idx, p in
                                    HStack {
                                        Text("#\(idx + 1)")
                                            .font(LWFont.chakra(13, weight: .bold))
                                            .foregroundColor(idx == 0 ? pal.tungstenGold : pal.studioMuted)
                                            .frame(width: 28)
                                        Text(p.name)
                                            .font(LWFont.alexandria(12, weight: .bold))
                                            .foregroundColor(pal.studioInk)
                                        Spacer()
                                        Text("\(p.eliminations) إقصاء")
                                            .font(LWFont.cairo(11, weight: .bold))
                                            .foregroundColor(pal.tacticalGreen)
                                        Text("\(p.deaths) خسارة")
                                            .font(LWFont.cairo(11))
                                            .foregroundColor(pal.broadcastRed)
                                    }
                                    .padding(10)
                                    .background(p.id == store.playerId ? pal.alphaBlue.opacity(0.18) : pal.studioPanel)
                                    .clipShape(ChamferedRectShape(cut: 7))
                                }
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity)
            }
            .padding(20)
        }
    }
}

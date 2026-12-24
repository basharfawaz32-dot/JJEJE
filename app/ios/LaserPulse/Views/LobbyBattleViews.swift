import SwiftUI
import UIKit

// MARK: - 3) HostLobbyView (Cross-Play Wi-Fi Room Setup — Matches Android HostLobbyScreen.kt)

struct HostLobbyView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @Environment(\.lwPalette) private var pal

    var body: some View {
        GeometryReader { geo in
            let isTablet = geo.size.width >= 900 && geo.size.height >= 560
            ZStack {
                LWStudioBackdrop(imageName: "img_arena_bg", opacity: 0.34)

                VStack(spacing: 0) {
                    LWTopHeader(
                        title: "غرفة المضيف المحلية",
                        subtitle: "تقبل لاعبي آيفون وأندرويد على نفس شبكة Wi-Fi",
                        onBack: {
                            lan.stopHost()
                            store.screen = .home
                        },
                        trailingText: "IP: \(lan.localIp)"
                    )

                    HStack(spacing: isTablet ? 20 : 12) {
                        // Left: Server Chips & Match Config
                        ScrollView(showsIndicators: false) {
                            VStack(spacing: 10) {
                                LWCard(accent: pal.tacticalGreen, padding: 13) {
                                    VStack(alignment: .leading, spacing: 10) {
                                        HStack(spacing: 10) {
                                            Image(systemName: "wifi.router.fill")
                                                .font(.system(size: 20, weight: .bold))
                                                .foregroundColor(pal.tacticalGreen)
                                                .frame(width: 40, height: 40)
                                                .background(RoundedRectangle(cornerRadius: 10).fill(pal.tacticalGreen.opacity(0.18)))
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text("السيرفر المحلي جاهز على جهازك")
                                                    .font(LWFont.alexandria(13, weight: .black))
                                                    .foregroundColor(pal.tacticalGreen)
                                                Text("شارك الكود أو عنوان الشبكة مع أصدقائك على نفس الواي فاي")
                                                    .font(LWFont.cairo(10))
                                                    .foregroundColor(pal.studioMuted)
                                            }
                                        }

                                        HStack(spacing: 8) {
                                            copyChip(title: "كود الغرفة", value: lan.roomCode, accent: pal.tungstenGold)
                                            copyChip(title: "عنوان الشبكة", value: lan.localIp, accent: pal.alphaBlue)
                                        }
                                    }
                                }

                                LWCard(accent: pal.alphaBlue, padding: 13) {
                                    VStack(alignment: .leading, spacing: 9) {
                                        TacticalSectionHeader(title: "إعدادات الجولة", accent: pal.alphaBlue)

                                        HStack(spacing: 6) {
                                            ForEach(GameMode.allCases) { mode in
                                                let active = lan.config.mode == mode
                                                Button {
                                                    SoundEngine.shared.playUiClick()
                                                    var cfg = lan.config
                                                    cfg.mode = mode
                                                    cfg.friendlyFire = false
                                                    lan.updateConfig(cfg)
                                                } label: {
                                                    Text(mode.shortAr)
                                                        .font(LWFont.alexandria(11, weight: .black))
                                                        .foregroundColor(active ? LWPalette.broadcastWhite : pal.studioInk)
                                                        .frame(maxWidth: .infinity, minHeight: 48)
                                                        .background(ChamferedRectShape(cut: 7).fill(active ? pal.broadcastRed : pal.studioPanel))
                                                        .overlay(ChamferedRectShape(cut: 7).stroke(pal.studioInk, lineWidth: 1.4))
                                                }
                                                .buttonStyle(.plain)
                                            }
                                        }

                                        chipRow(title: "المدة:", options: [(60, "دقيقة"), (120, "دقيقتان"), (180, "3 دقائق"), (300, "5 دقائق")], selected: lan.config.durationSec, accent: pal.broadcastRed) { v in
                                            var cfg = lan.config; cfg.durationSec = v; lan.updateConfig(cfg)
                                        }

                                        chipRow(title: "الصحة:", options: [(250, "250"), (500, "500 قياسي"), (750, "750")], selected: lan.config.maxHp, accent: pal.tacticalGreen) { v in
                                            var cfg = lan.config; cfg.maxHp = v; lan.updateConfig(cfg)
                                        }
                                    }
                                }
                            }
                        }
                        .frame(maxWidth: .infinity)

                        // Right: Connected Players + Team Swap + Start Button
                        VStack(spacing: 10) {
                            LWCard(padding: 13) {
                                VStack(alignment: .leading, spacing: 8) {
                                    HStack {
                                        TacticalSectionHeader(
                                            title: "اللاعبون المتصلون (\(lan.players.count)/\(lan.config.maxPlayers))",
                                            accent: pal.broadcastRed
                                        )
                                        Spacer()
                                        BroadcastTagPill(text: "ARKit 360°", backgroundColor: LWPalette.hudInk, contentColor: LWPalette.tungstenGoldBright)
                                    }

                                    let hasCaptured = !(lan.players.first(where: { $0.id == store.playerId })?.outfitSigCompact.isEmpty ?? true) || store.outfitCaptured
                                    Button {
                                        SoundEngine.shared.playUiClick()
                                        store.showIdentityScanner = true
                                    } label: {
                                        HStack(spacing: 8) {
                                            Image(systemName: hasCaptured ? "checkmark.circle.fill" : "camera.fill")
                                                .font(.system(size: 16, weight: .bold))
                                            Text(hasCaptured ? "تم حفظ بصمة التعرّف ✓ (تحديث)" : "تصوير الهوية أو الملابس للتعرّف")
                                                .font(LWFont.alexandria(12, weight: .black))
                                        }
                                        .foregroundColor(hasCaptured ? pal.tacticalGreen : pal.tungstenGold)
                                        .frame(maxWidth: .infinity, minHeight: 48)
                                        .background(RoundedRectangle(cornerRadius: 12).fill(hasCaptured ? pal.tacticalGreen.opacity(0.20) : pal.studioPanel))
                                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(hasCaptured ? pal.tacticalGreen : pal.tungstenGold.opacity(0.75), lineWidth: 1.2))
                                    }
                                    .buttonStyle(.plain)

                                    ScrollView {
                                        VStack(spacing: 6) {
                                            ForEach(lan.players) { p in
                                                HStack(spacing: 8) {
                                                    Text("#\(p.slotNumber)")
                                                        .font(LWFont.chakra(11, weight: .bold))
                                                        .foregroundColor(p.team.color)
                                                        .frame(width: 32, height: 32)
                                                        .background(Circle().fill(p.team.color.opacity(0.20)))
                                                        .overlay(Circle().stroke(p.team.color, lineWidth: 1.2))
                                                    VStack(alignment: .leading, spacing: 1) {
                                                        Text(p.isHost ? "\(p.name) (المضيف)" : p.name)
                                                            .font(LWFont.alexandria(12, weight: .bold))
                                                            .foregroundColor(pal.studioInk)
                                                        if lan.config.mode.isTeamMode {
                                                            Text("فريق \(p.team.labelAr)")
                                                                .font(LWFont.cairo(10, weight: .bold))
                                                                .foregroundColor(p.team.color)
                                                        }
                                                    }
                                                    Spacer()
                                                    PlayerIdentityBadgeView(outfitSigCompact: p.outfitSigCompact)
                                                    if p.id == store.playerId && lan.config.mode.isTeamMode {
                                                        Button {
                                                            SoundEngine.shared.playUiClick()
                                                            lan.toggleLocalTeam()
                                                        } label: {
                                                            Image(systemName: "arrow.left.arrow.right")
                                                                .foregroundColor(p.team.color)
                                                                .frame(width: 48, height: 48)
                                                        }
                                                        .accessibilityLabel("تبديل الفريق")
                                                    }
                                                }
                                                .padding(.horizontal, 10)
                                                .padding(.vertical, 4)
                                                .background(pal.studioPanel)
                                                .clipShape(ChamferedRectShape(cut: 7))
                                            }
                                        }
                                    }

                                    if lan.players.count < 2 {
                                        Text("بانتظار انضمام لاعب واحد على الأقل من جهاز آخر (يمكنك أيضاً بدء التدريب المباشر).")
                                            .font(LWFont.cairo(10))
                                            .foregroundColor(pal.tungstenGold)
                                    }
                                }
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                            }

                            LWPrimaryButton(
                                title: "ابدأ المعركة",
                                subtitle: "\(lan.players.count) / \(lan.config.maxPlayers) لاعب",
                                icon: "play.fill",
                                color: pal.broadcastRed
                            ) {
                                lan.hostStartMatch()
                            }
                        }
                        .frame(maxWidth: .infinity)
                    }
                    .padding(.horizontal, isTablet ? 24 : 14)
                    .padding(.vertical, 10)
                }
            }
        }
    }

    private func copyChip(title: String, value: String, accent: Color) -> some View {
        Button {
            SoundEngine.shared.playUiConfirm()
            UIPasteboard.general.string = value
            store.showToast("تم نسخ \(title)")
        } label: {
            HStack {
                VStack(alignment: .leading, spacing: 1) {
                    Text(title).font(LWFont.cairo(10)).foregroundColor(pal.studioMuted)
                    Text(value).font(LWFont.chakra(15, weight: .bold)).foregroundColor(accent).lineLimit(1)
                }
                Spacer()
                Image(systemName: "doc.on.doc").font(.system(size: 14)).foregroundColor(accent)
            }
            .padding(.horizontal, 10)
            .frame(minHeight: 48)
            .frame(maxWidth: .infinity)
            .background(RoundedRectangle(cornerRadius: 10).fill(pal.studioPanel))
            .overlay(RoundedRectangle(cornerRadius: 10).stroke(accent.opacity(0.68), lineWidth: 1.2))
        }
        .buttonStyle(.plain)
    }

    private func chipRow(title: String, options: [(Int, String)], selected: Int, accent: Color, onPick: @escaping (Int) -> Void) -> some View {
        HStack(spacing: 5) {
            Text(title)
                .font(LWFont.cairo(11, weight: .bold))
                .foregroundColor(pal.studioMuted)
                .frame(width: 44, alignment: .leading)
            ForEach(options, id: \.0) { val, lbl in
                let active = val == selected
                Button {
                    SoundEngine.shared.playUiClick()
                    onPick(val)
                } label: {
                    Text(lbl)
                        .font(LWFont.cairo(10, weight: .black))
                        .foregroundColor(active ? LWPalette.broadcastWhite : pal.studioInk)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(ChamferedRectShape(cut: 6).fill(active ? accent : pal.studioPanel))
                        .overlay(ChamferedRectShape(cut: 6).stroke(pal.studioInk, lineWidth: 1.2))
                }
                .buttonStyle(.plain)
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
        GeometryReader { geo in
            let isTablet = geo.size.width >= 900 && geo.size.height >= 560
            ZStack {
                LWStudioBackdrop(imageName: "img_arena_bg", opacity: 0.34)

                VStack(spacing: 0) {
                    LWTopHeader(
                        title: lan.isConnectedToHost ? "صالة الانتظار" : "الانضمام لغرفة محلية",
                        subtitle: "يبحث تلقائياً عن غرف أندرويد وآيفون القريبة",
                        onBack: {
                            lan.stopDiscovery()
                            lan.stopClient()
                            store.screen = .home
                        }
                    )

                    HStack(spacing: isTablet ? 20 : 12) {
                        LWCard(accent: pal.tacticalGreen, padding: 14) {
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    TacticalSectionHeader(title: "البحث التلقائي عن الغرف المحلية", accent: pal.tacticalGreen)
                                    Spacer()
                                    ProgressView().tint(pal.tacticalGreen)
                                }

                                if lan.discoveredRooms.isEmpty {
                                    Spacer()
                                    VStack(spacing: 8) {
                                        Image(systemName: "dot.radiowaves.left.and.right")
                                            .font(.system(size: 32))
                                            .foregroundColor(pal.tacticalGreen.opacity(0.75))
                                        Text("جاري البحث عبر UDP 45456...\nتأكد من اتصال الجهازين بنفس شبكة الواي فاي أو نقطة الاتصال.")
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
                                                    SoundEngine.shared.playUiConfirm()
                                                    lan.joinRoom(ip: room.hostIp, port: UInt16(room.port), store: store)
                                                } label: {
                                                    HStack {
                                                        VStack(alignment: .leading, spacing: 2) {
                                                            Text("\(room.hostName) • \(room.roomCode)")
                                                                .font(LWFont.alexandria(13, weight: .black))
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

                        LWCard(accent: pal.tungstenGold, padding: 14) {
                            ScrollView(showsIndicators: false) {
                                VStack(alignment: .leading, spacing: 10) {
                                    TacticalSectionHeader(title: "الاتصال المباشر بعنوان الشبكة", accent: pal.tungstenGold)

                                    TextField("مثال: 192.168.1.24", text: $manualIp)
                                        .font(LWFont.mono(14))
                                        .keyboardType(.numbersAndPunctuation)
                                        .padding(.horizontal, 12)
                                        .frame(minHeight: 48)
                                        .background(pal.studioPanel)
                                        .clipShape(ChamferedRectShape(cut: 8))
                                        .foregroundColor(pal.studioInk)

                                    LWPrimaryButton(title: "اتصال الآن", icon: "bolt.horizontal.fill", color: pal.alphaBlue, compact: true) {
                                        lan.joinRoom(ip: manualIp, store: store)
                                    }

                                    let hasCaptured = !(lan.players.first(where: { $0.id == store.playerId })?.outfitSigCompact.isEmpty ?? true) || store.outfitCaptured
                                    Button {
                                        SoundEngine.shared.playUiClick()
                                        store.showIdentityScanner = true
                                    } label: {
                                        HStack(spacing: 6) {
                                            Image(systemName: hasCaptured ? "checkmark.circle.fill" : "camera.fill")
                                                .font(.system(size: 14, weight: .bold))
                                            Text(hasCaptured ? "تم حفظ بصمة التعرّف ✓ (تحديث)" : "تصوير الهوية أو الملابس للتعرّف")
                                                .font(LWFont.alexandria(11, weight: .black))
                                                .lineLimit(1)
                                        }
                                        .foregroundColor(hasCaptured ? pal.tacticalGreen : pal.tungstenGold)
                                        .frame(maxWidth: .infinity, minHeight: 48)
                                        .background(RoundedRectangle(cornerRadius: 10).fill(hasCaptured ? pal.tacticalGreen.opacity(0.20) : pal.studioPanel))
                                        .overlay(RoundedRectangle(cornerRadius: 10).stroke(hasCaptured ? pal.tacticalGreen : pal.tungstenGold.opacity(0.75), lineWidth: 1.2))
                                    }
                                    .buttonStyle(.plain)

                                    if lan.isConnecting {
                                        HStack(spacing: 8) {
                                            ProgressView()
                                                .tint(pal.alphaBlue)
                                            Text(lan.statusMessage ?? "جاري الاتصال...")
                                                .font(LWFont.cairo(11, weight: .bold))
                                                .foregroundColor(pal.alphaBlue)
                                        }
                                    } else if let status = lan.statusMessage {
                                        let isError = status.contains("تعذر") || status.contains("انتهت") || status.contains("أدخل")
                                        Text(status)
                                            .font(LWFont.cairo(11, weight: .semibold))
                                            .foregroundColor(isError ? pal.broadcastRed : pal.tungstenGold)
                                    }

                                    if lan.isConnectedToHost {
                                        LWCard(accent: pal.tacticalGreen, padding: 8) {
                                            VStack(alignment: .leading, spacing: 6) {
                                                HStack {
                                                    Text("متصل: \(lan.roomCode) (\(lan.players.count)/\(lan.config.maxPlayers))")
                                                        .font(LWFont.alexandria(11, weight: .bold))
                                                        .foregroundColor(pal.tacticalGreen)
                                                    Spacer()
                                                    if lan.config.mode.isTeamMode {
                                                        Button("تبديل الفريق") {
                                                            SoundEngine.shared.playUiClick()
                                                            lan.toggleLocalTeam()
                                                        }
                                                        .font(LWFont.cairo(10, weight: .bold))
                                                    }
                                                }
                                                VStack(spacing: 4) {
                                                    ForEach(lan.players) { p in
                                                        HStack(spacing: 6) {
                                                            Text("#\(p.slotNumber)")
                                                                .font(LWFont.chakra(10, weight: .bold))
                                                                .foregroundColor(p.team.color)
                                                            Text(p.isHost ? "\(p.name) (المضيف)" : p.name)
                                                                .font(LWFont.cairo(10, weight: .bold))
                                                                .foregroundColor(pal.studioInk)
                                                                .lineLimit(1)
                                                            Spacer()
                                                            PlayerIdentityBadgeView(outfitSigCompact: p.outfitSigCompact)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .frame(width: isTablet ? 320 : 285)
                    }
                    .padding(.horizontal, isTablet ? 24 : 14)
                    .padding(.vertical, 10)
                }
            }
        }
    }
}

// MARK: - 5) LanBattleView (Live ARKit 360° + Tactical Armored Hands + 3D Blaster + ADS + Inspect)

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

    private var isHeadshotLock: Bool {
        store.personSight.status == .headLocked
    }

    private var isBodyLock: Bool {
        store.personSight.status == .bodyLocked
    }

    private var isBlockedByCover: Bool {
        store.personSight.status == .blockedCover
    }

    private var isAnyPersonLock: Bool {
        isHeadshotLock || isBodyLock
    }

    private var isTargetLocked: Bool {
        isAnyPersonLock && store.aimedLanSlotNumber > 0
    }

    private var isUnregisteredPerson: Bool {
        isAnyPersonLock && store.aimedLanSlotNumber == 0
    }

    var body: some View {
        ZStack {
            // Live ARKit Camera + Vision Real-Person Pose/Outfit Tracking + 3D Blaster
            ArLanBattleView(
                blaster: store.selectedBlaster,
                customization: store.customization,
                cameraEnabled: store.cameraEnabled,
                gyroEnabled: store.gyroAimEnabled,
                isAds: store.isAds,
                inspectActive: store.inspectActive,
                isReloading: store.isReloading,
                controller: battleCtrl,
                onPersonSightUpdated: { sight in
                    handlePersonSightUpdate(sight)
                }
            )
            .ignoresSafeArea()

            // Real-Person Corner Tracking Brackets + Slot Number Badge (No Fake Player Names)
            if store.cameraEnabled && store.personSight.hasBox {
                GeometryReader { geo in
                    let sight = store.personSight
                    let left = CGFloat(sight.boxLeftNorm) * geo.size.width
                    let top = CGFloat(sight.boxTopNorm) * geo.size.height
                    let right = CGFloat(sight.boxRightNorm) * geo.size.width
                    let bottom = CGFloat(sight.boxBottomNorm) * geo.size.height
                    let boxColor: Color = {
                        if isBlockedByCover { return Color(hex: 0xF5B700) }
                        if isUnregisteredPerson { return Color(hex: 0x9AA3B2).opacity(0.85) }
                        if isHeadshotLock && store.aimedLanSlotNumber > 0 { return Color(hex: 0xFFD166) }
                        if isBodyLock && store.aimedLanSlotNumber > 0 { return Color(hex: 0xFF3B30) }
                        return Color(hex: 0x00E5FF).opacity(0.55)
                    }()
                    let corner = min(34, max(14, (right - left) * 0.22))

                    Path { path in
                        path.move(to: CGPoint(x: left, y: top + corner))
                        path.addLine(to: CGPoint(x: left, y: top))
                        path.addLine(to: CGPoint(x: left + corner, y: top))

                        path.move(to: CGPoint(x: right - corner, y: top))
                        path.addLine(to: CGPoint(x: right, y: top))
                        path.addLine(to: CGPoint(x: right, y: top + corner))

                        path.move(to: CGPoint(x: left, y: bottom - corner))
                        path.addLine(to: CGPoint(x: left, y: bottom))
                        path.addLine(to: CGPoint(x: left + corner, y: bottom))

                        path.move(to: CGPoint(x: right - corner, y: bottom))
                        path.addLine(to: CGPoint(x: right, y: bottom))
                        path.addLine(to: CGPoint(x: right, y: bottom - corner))
                    }
                    .stroke(boxColor, style: StrokeStyle(lineWidth: isTargetLocked ? 3.2 : 2.0, lineCap: .round))

                    if store.aimedLanSlotNumber > 0 {
                        let slotCol = SlotBadgeColors.color(for: store.aimedLanSlotNumber)
                        Text("#\(store.aimedLanSlotNumber)")
                            .font(LWFont.chakra(14, weight: .black))
                            .foregroundColor(slotCol)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 2)
                            .background(Color.black.opacity(0.88))
                            .clipShape(ChamferedRectShape(cut: 4))
                            .overlay(ChamferedRectShape(cut: 4).stroke(slotCol, lineWidth: 1.5))
                            .position(
                                x: min(geo.size.width - 36, max(28, left + 22)),
                                y: min(geo.size.height - 24, max(24, top - 12))
                            )
                    }
                }
                .allowsHitTesting(false)
            }

            // Center Tactical Reticle + Hit Marker X
            ZStack {
                Circle()
                    .stroke(
                        isTargetLocked ? Color(hex: 0xFF3B30) : (isBlockedByCover ? Color(hex: 0xF5B700) : (store.isAds ? Color(hex: 0xF5B700) : Color.white.opacity(0.88))),
                        lineWidth: (store.isAds || isTargetLocked) ? 2.2 : 1.4
                    )
                    .frame(width: store.isAds ? 22 : 30, height: store.isAds ? 22 : 30)
                    .overlay(Circle().fill(isTargetLocked ? Color(hex: 0xFF3B30) : store.selectedBlaster.bulletColor).frame(width: 5, height: 5))

                if store.hitMarkerAlpha > 0.01 {
                    Path { p in
                        let gap: CGFloat = 6
                        let len: CGFloat = 15
                        p.move(to: CGPoint(x: -len, y: -len)); p.addLine(to: CGPoint(x: -gap, y: -gap))
                        p.move(to: CGPoint(x: len, y: -len));  p.addLine(to: CGPoint(x: gap, y: -gap))
                        p.move(to: CGPoint(x: -len, y: len));  p.addLine(to: CGPoint(x: -gap, y: gap))
                        p.move(to: CGPoint(x: len, y: len));   p.addLine(to: CGPoint(x: gap, y: gap))
                    }
                    .stroke(isHeadshotLock ? Color(hex: 0xFFD166) : Color(hex: 0xFF3B30), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                    .frame(width: 34, height: 34)
                    .opacity(store.hitMarkerAlpha)
                }
            }
            .allowsHitTesting(false)

            if store.damageFlashAlpha > 0.01 {
                Color.red.opacity(store.damageFlashAlpha * 0.42).ignoresSafeArea().allowsHitTesting(false)
            }
            if store.flashedByEnemyAlpha > 0.01 {
                Color.white.opacity(store.flashedByEnemyAlpha).ignoresSafeArea().allowsHitTesting(false)
            }

            VStack {
                HStack(spacing: 10) {
                    Button {
                        SoundEngine.shared.playUiClick()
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
                                .font(LWFont.alexandria(14, weight: .black))
                                .foregroundColor(Color(hex: 0x29A0FF))
                            Text(formatTime(lan.timeRemainingSec))
                                .font(LWFont.mono(16, weight: .bold))
                                .foregroundColor(.white)
                            Text("\(bravo) برافو")
                                .font(LWFont.alexandria(14, weight: .black))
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

                // Live Sight / Cover Status Banner
                Group {
                    if !store.cameraEnabled {
                        Text("فعّل الكاميرا للتصويب على الخصوم الحقيقيين في الغرفة")
                            .font(LWFont.cairo(11, weight: .bold))
                            .foregroundColor(Color(hex: 0xF5B700))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 5)
                            .background(Color.black.opacity(0.84))
                            .clipShape(ChamferedRectShape(cut: 5))
                    } else if isBlockedByCover {
                        Text("محجوب بحاجز — الطلقات تُصدّ!")
                            .font(LWFont.cairo(11, weight: .black))
                            .foregroundColor(Color(hex: 0xF5B700))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 5)
                            .background(Color.black.opacity(0.88))
                            .clipShape(ChamferedRectShape(cut: 5))
                            .overlay(ChamferedRectShape(cut: 5).stroke(Color(hex: 0xF5B700), lineWidth: 1.2))
                    } else if isUnregisteredPerson {
                        Text("شخص غير مسجّل — لن تُحسب إصابة")
                            .font(LWFont.cairo(11, weight: .black))
                            .foregroundColor(Color(hex: 0xD5DCE6))
                            .padding(.horizontal, 14)
                            .padding(.vertical, 5)
                            .background(Color.black.opacity(0.88))
                            .clipShape(ChamferedRectShape(cut: 5))
                            .overlay(ChamferedRectShape(cut: 5).stroke(Color(hex: 0x9AA3B2), lineWidth: 1.2))
                    } else if isHeadshotLock && isTargetLocked {
                        Text("تصويب رأس #\(store.aimedLanSlotNumber) — ضرر مضاعف!")
                            .font(LWFont.cairo(11, weight: .black))
                            .foregroundColor(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 4)
                            .background(Color(hex: 0xFF3B30))
                            .clipShape(Capsule())
                    } else if isBodyLock && isTargetLocked {
                        Text("خصم مسجّل #\(store.aimedLanSlotNumber) — أطلق!")
                            .font(LWFont.cairo(11, weight: .black))
                            .foregroundColor(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 4)
                            .background(Color(hex: 0xFF3B30))
                            .clipShape(Capsule())
                    }
                }

                // Manual fallback selector ONLY when camera is disabled
                if !store.cameraEnabled && !enemyPlayers.isEmpty {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(enemyPlayers) { enemy in
                                let picked = selectedTargetId == enemy.id
                                Button {
                                    SoundEngine.shared.playUiClick()
                                    selectedTargetId = enemy.id
                                } label: {
                                    HStack(spacing: 5) {
                                        Circle().fill(enemy.team.color).frame(width: 8, height: 8)
                                        Text("\(enemy.name) (\(enemy.hp))")
                                            .font(LWFont.cairo(10, weight: .bold))
                                            .foregroundColor(.white)
                                    }
                                    .padding(.horizontal, 10)
                                    .frame(minHeight: 48)
                                    .background(picked ? Color(hex: 0xD31F3C).opacity(0.85) : Color.black.opacity(0.5))
                                    .clipShape(Capsule())
                                }
                            }
                        }
                        .padding(.horizontal, 14)
                    }
                }

                Spacer()

                HStack(alignment: .bottom) {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 6) {
                            if store.equipFlashBang {
                                powerUpButton(type: .flashBang, charges: store.flashCharges, icon: "sun.max.fill")
                            }
                            if store.equipCooldownDevice {
                                powerUpButton(type: .cooldown, charges: store.cooldownCharges, icon: "snowflake")
                            }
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
                            SoundEngine.shared.playUiClick()
                            store.isAds.toggle()
                        }
                        battleIconButton(icon: "eye.fill", label: "فحص", active: store.inspectActive) {
                            SoundEngine.shared.playUiClick()
                            store.inspectActive.toggle()
                        }
                        battleIconButton(icon: "arrow.clockwise", label: "تلقيم", active: store.isReloading) {
                            triggerReload()
                        }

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
            SoundEngine.shared.warmUp()
            if selectedTargetId == nil { selectedTargetId = enemyPlayers.first?.id }
        }
    }

    private func handlePersonSightUpdate(_ sight: PersonSightResult) {
        let activeEnemies = enemyPlayers.filter { !$0.isEliminated }
        guard !activeEnemies.isEmpty,
              sight.status == .bodyLocked || sight.status == .headLocked,
              sight.visibilityScore >= 0.40 else {
            store.personSight = sight
            store.aimedLanEnemyId = nil
            store.aimedLanSlotNumber = 0
            return
        }

        let liveSig = OutfitSignature.fromCompactString(sight.liveOutfitSigCompact)
        guard let matched = OutfitSignature.matchSpectrumAndBearing(
            liveSignature: liveSig,
            myHeadingDeg: 0,
            candidates: activeEnemies
        ) else {
            store.personSight = sight
            store.aimedLanEnemyId = nil
            store.aimedLanSlotNumber = 0
            return
        }

        // تثبيت ناعم لمنع تذبذب رقم اللاعب بشرط بقاء اللاعب السابق فوق عتبة المطابقة الصارمة
        var finalTarget = matched.targetId
        var finalSlot = matched.slotNumber
        if let prevId = store.aimedLanEnemyId, prevId != matched.targetId,
           let prevEnemy = activeEnemies.first(where: { $0.id == prevId }),
           let live = liveSig,
           let prevStored = OutfitSignature.fromCompactString(prevEnemy.outfitSigCompact) {
            let prevBase = OutfitSignature.computeOutfitSimilarity(live, prevStored, includeFace: false)
            let prevFull = OutfitSignature.computeOutfitSimilarity(live, prevStored, includeFace: true)
            if prevBase >= OutfitSignature.minOutfitMatchThreshold &&
               prevFull >= OutfitSignature.minFullMatchThreshold &&
               (matched.confidence - prevFull) < OutfitSignature.minDisambiguationMargin {
                finalTarget = prevEnemy.id
                finalSlot = prevEnemy.slotNumber
            }
        }

        var updated = sight
        updated.matchedSlotNumber = finalSlot
        store.personSight = updated
        store.aimedLanEnemyId = finalTarget
        store.aimedLanSlotNumber = finalSlot
    }

    private func fireWeapon() {
        guard store.countdownValue == 0, !store.isReloading else { return }
        if store.ammoInMag <= 0 {
            SoundEngine.shared.playEmptyClick()
            triggerReload()
            return
        }
        store.ammoInMag -= 1
        let w = store.selectedBlaster
        battleCtrl.triggerShot(blaster: w)
        SoundEngine.shared.playShot(type: w.soundType)
        if w.fireMode == .rocket {
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.34) {
                SoundEngine.shared.playExplosion()
            }
        }

        let target: String?
        let shotDmg: Int
        if store.cameraEnabled {
            if isTargetLocked, let lockedId = store.aimedLanEnemyId {
                target = lockedId
                shotDmg = isHeadshotLock ? Int((Double(w.damage) * 1.35).rounded()) : w.damage
                store.hitMarkerAlpha = 1.0
                withAnimation(.easeOut(duration: 0.18)) {
                    store.hitMarkerAlpha = 0
                }
            } else {
                target = nil
                shotDmg = w.damage
            }
        } else {
            target = selectedTargetId ?? enemyPlayers.first?.id
            shotDmg = w.damage
        }
        lan.sendShot(damage: shotDmg, targetId: target, colorHex: w.bulletArgB)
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
            guard charges > 0 else {
                SoundEngine.shared.playUiDenied()
                return
            }
            if type == .flashBang {
                SoundEngine.shared.playFlashBang()
                store.flashCharges -= 1
                lan.sendPowerUp(.flashBang)
                store.pushKillFeed("أطلقت قنبلة صاعقة!", color: .white)
            } else {
                SoundEngine.shared.playCooldown()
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

// MARK: - 6) MatchResultView (Matches Android MatchResultScreen.kt)

struct MatchResultView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let res = store.lastMatchResult
        let heroAccent = (res?.victory ?? false) ? pal.tungstenGold : pal.broadcastRed

        ZStack {
            LWStudioBackdrop(imageName: "img_arena_bg", opacity: 0.36)

            HStack(spacing: 18) {
                VStack(spacing: 12) {
                    Spacer()
                    Image(systemName: "trophy.fill")
                        .font(.system(size: 56))
                        .foregroundColor(heroAccent)
                    Text(res?.winningLabelAr ?? "انتهت الجولة")
                        .font(LWFont.alexandria(24, weight: .black))
                        .foregroundColor(heroAccent)
                        .multilineTextAlignment(.center)
                    if let r = res {
                        Text("+\(r.xpEarned) نقطة خبرة\(r.leveledUp ? " • ارتقاء بالمستوى!" : "")")
                            .font(LWFont.cairo(13, weight: .bold))
                            .foregroundColor(pal.studioInk)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .background(Capsule().fill(pal.alphaBlue.opacity(0.18)))
                            .overlay(Capsule().stroke(pal.alphaBlue, lineWidth: 1))
                        if let box = r.lootBoxRarity {
                            BroadcastTagPill(text: "حصلت على صندوق \(box.labelAr)!", backgroundColor: box.color, contentColor: LWPalette.broadcastWhite)
                        }
                    }
                    Spacer()
                    HStack(spacing: 8) {
                        LWPrimaryButton(title: "الغرفة", icon: "arrow.counterclockwise", color: pal.tacticalGreen, compact: true) {
                            store.screen = lan.isHosting ? .hostLobby : .joinLobby
                        }
                        LWPrimaryButton(title: "الرئيسية", icon: "house.fill", color: pal.alphaBlue, compact: true) {
                            lan.stopAll()
                            store.screen = .home
                        }
                    }
                }
                .frame(maxWidth: 310)

                LWCard(padding: 14) {
                    VStack(alignment: .leading, spacing: 8) {
                        TacticalSectionHeader(title: "جدول النتائج", accent: heroAccent)
                        ScrollView {
                            VStack(spacing: 7) {
                                ForEach(Array((res?.players ?? lan.players).enumerated()), id: \.element.id) { idx, p in
                                    let isMe = p.id == store.playerId
                                    HStack {
                                        Text("#\(idx + 1)")
                                            .font(LWFont.chakra(13, weight: .bold))
                                            .foregroundColor(idx == 0 ? pal.tungstenGold : pal.studioMuted)
                                            .frame(width: 28)
                                        Text(isMe ? "\(p.name) (أنت)" : p.name)
                                            .font(LWFont.alexandria(13, weight: .bold))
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
                                    .background(isMe ? pal.alphaBlue.opacity(0.18) : pal.studioPanel)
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

// MARK: - Player Identity Readiness & Swatch Badge

struct PlayerIdentityBadgeView: View {
    let outfitSigCompact: String
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let parsed = OutfitSignature.fromCompactString(outfitSigCompact)
        if let sig = parsed {
            HStack(spacing: 5) {
                Circle()
                    .fill(sig.dominantPreviewColor)
                    .frame(width: 11, height: 11)
                    .overlay(Circle().stroke(Color.white, lineWidth: 1))
                Text("بصمة ✓")
                    .font(LWFont.cairo(10, weight: .black))
                    .foregroundColor(pal.tacticalGreen)
            }
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(RoundedRectangle(cornerRadius: 8).fill(pal.tacticalGreen.opacity(0.18)))
            .overlay(RoundedRectangle(cornerRadius: 8).stroke(pal.tacticalGreen.opacity(0.75), lineWidth: 1))
        } else {
            Text("بانتظار التصوير")
                .font(LWFont.cairo(9, weight: .bold))
                .foregroundColor(pal.tungstenGold)
                .padding(.horizontal, 7)
                .padding(.vertical, 3)
                .background(RoundedRectangle(cornerRadius: 8).fill(pal.tungstenGold.opacity(0.14)))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(pal.tungstenGold.opacity(0.55), lineWidth: 1))
        }
    }
}


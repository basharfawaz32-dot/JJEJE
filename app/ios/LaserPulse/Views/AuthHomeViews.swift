import SwiftUI
import UIKit

// MARK: - 1) HomeView (Direct Launch — No Login Required, Exact RTL Valorant Sidebar + Floating Weapon Stage)

struct HomeView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @State private var weaponFloatY: CGFloat = -3
    @Environment(\.lwPalette) private var pal

    var body: some View {
        GeometryReader { geo in
            let isTablet = geo.size.width >= 900 && geo.size.height >= 560
            let equipped = store.selectedBlaster
            let totalBoxes = store.pendingLootBoxes.count + (store.dailyLoginAvailable ? 1 : 0)

            ZStack(alignment: .topLeading) {
                LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.50)

                // Top-start 4pt broadcast red accent matching Android
                Rectangle()
                    .fill(pal.broadcastRed)
                    .frame(width: geo.size.width * 0.36, height: 4)
                    .ignoresSafeArea()

                HStack(spacing: 0) {
                    // === العمود الأيمن في RTL: قائمة الأوامر العمودية ===
                    VStack(spacing: 0) {
                        ScrollView(showsIndicators: false) {
                            VStack(alignment: .leading, spacing: 0) {
                                // Brand Logo + Season 1 + v4.0.1
                                HStack(spacing: 10) {
                                    let logoShape = ChamferedRectShape(cut: 9)
                                    Image("ic_pulse_logo")
                                        .resizable()
                                        .scaledToFill()
                                        .frame(width: isTablet ? 46 : 36, height: isTablet ? 46 : 36)
                                        .background(Color(hex: 0x101318))
                                        .clipShape(logoShape)
                                        .overlay(logoShape.stroke(pal.broadcastRed, lineWidth: 1.6))

                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(LWBrand.appNameAr)
                                            .font(LWFont.alexandria(isTablet ? 26 : 20, weight: .black))
                                            .foregroundColor(pal.studioInk)
                                        HStack(spacing: 6) {
                                            BroadcastTagPill(
                                                text: "الموسم 1",
                                                backgroundColor: pal.broadcastRed,
                                                contentColor: LWPalette.broadcastWhite
                                            )
                                            Text("v\(LWBrand.versionName)")
                                                .font(LWFont.barlow(12, weight: .black))
                                                .foregroundColor(pal.studioMuted)
                                        }
                                    }
                                }

                                Spacer().frame(height: isTablet ? 16 : 9)

                                // Red Host Plate
                                Button {
                                    SoundEngine.shared.playUiConfirm()
                                    lan.startHosting(store: store)
                                    store.screen = .hostLobby
                                } label: {
                                    let playShape = ChamferedRectShape(cut: 13)
                                    HStack {
                                        VStack(alignment: .leading, spacing: 1) {
                                            Text("إنشاء غرفة")
                                                .font(LWFont.alexandria(isTablet ? 20 : 16, weight: .black))
                                                .foregroundColor(LWPalette.broadcastWhite)
                                            Text("2 ضد 2 • 3 ضد 3 • حر حتى 8 لاعبين")
                                                .font(LWFont.cairo(isTablet ? 10 : 9, weight: .semibold))
                                                .foregroundColor(LWPalette.broadcastWhite.opacity(0.86))
                                                .lineLimit(1)
                                        }
                                        Spacer()
                                        Image(systemName: "wifi.router.fill")
                                            .font(.system(size: isTablet ? 20 : 16, weight: .bold))
                                            .foregroundColor(LWPalette.broadcastWhite)
                                            .frame(width: isTablet ? 40 : 32, height: isTablet ? 40 : 32)
                                            .background(ChamferedRectShape(cut: 7).fill(LWPalette.hudInk))
                                    }
                                    .padding(.horizontal, isTablet ? 16 : 12)
                                    .frame(minHeight: isTablet ? 64 : 52)
                                    .background(
                                        ZStack {
                                            playShape.fill(pal.studioInk.opacity(0.28)).offset(x: 4, y: 4)
                                            playShape.fill(pal.broadcastRed)
                                            TacticalDiagonalHatchOverlay(color: .white, alpha: 0.08, step: 14).clipShape(playShape)
                                        }
                                    )
                                    .overlay(playShape.stroke(pal.studioInk, lineWidth: 1.8))
                                }
                                .buttonStyle(.plain)

                                Spacer().frame(height: 7)

                                // Blue Join Plate
                                Button {
                                    SoundEngine.shared.playUiClick()
                                    lan.startDiscovery()
                                    store.screen = .joinLobby
                                } label: {
                                    let joinShape = ChamferedRectShape(cut: 9)
                                    HStack(spacing: 6) {
                                        Image(systemName: "person.badge.plus")
                                            .font(.system(size: 15, weight: .bold))
                                            .foregroundColor(LWPalette.broadcastWhite)
                                        Text("انضمام لغرفة")
                                            .font(LWFont.alexandria(isTablet ? 13 : 11, weight: .black))
                                            .foregroundColor(LWPalette.broadcastWhite)
                                    }
                                    .frame(maxWidth: .infinity, minHeight: isTablet ? 48 : 44)
                                    .background(
                                        ZStack {
                                            joinShape.fill(pal.studioInk.opacity(0.18)).offset(x: 3, y: 3)
                                            joinShape.fill(pal.alphaBlue)
                                        }
                                    )
                                    .overlay(joinShape.stroke(pal.studioInk, lineWidth: 1.5))
                                }
                                .buttonStyle(.plain)

                                Spacer().frame(height: isTablet ? 14 : 7)
                                Rectangle().fill(pal.studioBorder).frame(height: 1)
                                Spacer().frame(height: 4)

                                // 7 Valorant Menu Rows (Exact Match to Android HomeScreen.kt)
                                valorantMenuRow("الترسانة", meta: "\(store.unlockedBlasterIds.count)/23", icon: "archivebox.fill", accent: pal.alphaBlue, isTablet: isTablet) {
                                    store.screen = .loadout
                                }
                                valorantMenuRow("ورشة التعديل", meta: store.activeBeam?.nameAr ?? "قطع", icon: "wrench.and.screwdriver.fill", accent: pal.tungstenGold, isTablet: isTablet) {
                                    store.screen = .gunsmith
                                }
                                valorantMenuRow("تذكرة الموسم 1", meta: store.claimableSeasonCount > 0 ? "\(store.claimableSeasonCount) جاهز" : "\(store.claimedSeasonTiers.count)/12", icon: "star.circle.fill", accent: pal.broadcastRed, highlightMeta: store.claimableSeasonCount > 0, isTablet: isTablet) {
                                    store.screen = .seasonPass
                                }
                                valorantMenuRow("صناديق الغنائم", meta: totalBoxes > 0 ? "\(totalBoxes) متاح" : "فتح", icon: "gift.fill", accent: pal.tungstenGold, highlightMeta: totalBoxes > 0, isTablet: isTablet) {
                                    store.screen = .lootBoxes
                                }
                                valorantMenuRow("الأصدقاء", meta: "\(store.friends.count)", icon: "person.2.fill", accent: pal.alphaBlue, isTablet: isTablet) {
                                    store.screen = .friends
                                }
                                valorantMenuRow("المتصدرون", meta: "#\(store.localRank)", icon: "chart.bar.fill", accent: pal.broadcastRed, isTablet: isTablet) {
                                    store.syncLocalLeaderboard()
                                    store.fetchGlobalLeaderboard()
                                    store.screen = .leaderboard
                                }
                                valorantMenuRow("الإعدادات", meta: "v\(LWBrand.versionName)", icon: "gearshape.fill", accent: pal.studioInk, isTablet: isTablet) {
                                    store.screen = .settings
                                }
                            }
                        }

                        Spacer().frame(height: 6)

                        // Bottom Compact Player Card
                        let profileShape = ChamferedRectShape(cut: 9)
                        let activeCard = store.activeTagCard
                        Button {
                            SoundEngine.shared.playUiClick()
                            store.screen = .settings
                        } label: {
                            HStack(spacing: 10) {
                                Text("\(store.level)")
                                    .font(LWFont.barlow(isTablet ? 20 : 16, weight: .black))
                                    .foregroundColor(LWPalette.tungstenGoldBright)
                                    .frame(width: isTablet ? 40 : 34, height: isTablet ? 40 : 34)
                                    .background(ChamferedRectShape(cut: 7).fill(LWPalette.hudInk))

                                VStack(alignment: .leading, spacing: 3) {
                                    HStack {
                                        Text(store.playerName)
                                            .font(LWFont.cairo(isTablet ? 13 : 11, weight: .black))
                                            .foregroundColor(activeCard != nil ? LWPalette.broadcastWhite : pal.studioInk)
                                            .lineLimit(1)
                                        Spacer()
                                        Text("\(store.totalWins) فوز")
                                            .font(LWFont.badgeValue("\(store.totalWins) فوز", size: 11, weight: .bold))
                                            .foregroundColor(activeCard?.accent ?? pal.broadcastRed)
                                    }
                                    GeometryReader { pg in
                                        ZStack(alignment: .leading) {
                                            RoundedRectangle(cornerRadius: 2).fill(pal.studioSurface)
                                            RoundedRectangle(cornerRadius: 2).fill(pal.broadcastRed)
                                                .frame(width: max(2, pg.size.width * store.xpProgress))
                                        }
                                    }
                                    .frame(height: 5)
                                }
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(profileShape.fill(activeCard?.color ?? pal.studioPanel))
                            .overlay(profileShape.stroke(activeCard?.accent ?? pal.studioInk, lineWidth: 1.5))
                        }
                        .buttonStyle(.plain)

                        Spacer().frame(height: 6)

                        HStack {
                            DeveloperCreditBadge(compact: true)
                            Spacer()
                        }
                    }
                    .padding(.horizontal, isTablet ? 22 : 14)
                    .padding(.vertical, isTablet ? 18 : 10)
                    .frame(width: isTablet ? 350 : 258)
                    .frame(maxHeight: .infinity)
                    .background(
                        ZStack {
                            pal.studioSurface.opacity(0.95)
                            TacticalDiagonalHatchOverlay(color: pal.studioInk, alpha: 0.022, step: 18)
                        }
                    )

                    // 2pt Sharp Ink Vertical Divider (Matching Android HomeScreen.kt)
                    Rectangle()
                        .fill(pal.studioInk)
                        .frame(width: 2)
                        .frame(maxHeight: .infinity)

                    // === المسرح الأيسر الكامل: عرض السلاح ثلاثي الأبعاد بدون أي تداخل رأسي ===
                    ZStack {
                        // Giant Watermark Weapon Name Behind Stage
                        Text(equipped.nameAr)
                            .font(LWFont.alexandria(isTablet ? 124 : 74, weight: .black))
                            .foregroundColor(pal.studioInk.opacity(0.06))
                            .allowsHitTesting(false)

                        VStack(spacing: isTablet ? 14 : 8) {
                            // 1) Top Telemetry Tags + Dark/Light Mode Toggle
                            HStack(spacing: 8) {
                                HStack(spacing: 6) {
                                    BroadcastTagPill(
                                        text: isTablet ? "تتبع ARKit 360°" : "ARKit 360°",
                                        backgroundColor: LWPalette.hudInk,
                                        contentColor: LWPalette.tungstenGoldBright
                                    )
                                    BroadcastTagPill(
                                        text: isTablet ? "وميض بصري + صوت" : "وميض + صوت",
                                        backgroundColor: pal.studioSurface,
                                        contentColor: pal.studioInk
                                    )
                                    .overlay(SlantedPlateShape(skew: 6).stroke(pal.isDark ? pal.studioBorder : pal.studioInk, lineWidth: 1))
                                }

                                Spacer(minLength: 4)

                                Button {
                                    SoundEngine.shared.playUiClick()
                                    store.showIdentityScanner = true
                                } label: {
                                    let cShape = ChamferedRectShape(cut: 7)
                                    let hasCap = store.outfitCaptured || !store.myOutfitSigCompact.isEmpty
                                    HStack(spacing: 5) {
                                        Image(systemName: hasCap ? "checkmark.circle.fill" : "camera.fill")
                                            .font(.system(size: 13, weight: .bold))
                                            .foregroundColor(hasCap ? pal.tacticalGreen : LWPalette.tungstenGoldBright)
                                        Text(hasCap ? "بصمة ✓" : "تصوير الهوية")
                                            .font(LWFont.cairo(11, weight: .black))
                                            .foregroundColor(LWPalette.broadcastWhite)
                                            .lineLimit(1)
                                    }
                                    .padding(.horizontal, 10)
                                    .frame(minHeight: 48)
                                    .background(cShape.fill(hasCap ? pal.tacticalGreen.opacity(0.28) : LWPalette.hudInk))
                                    .overlay(cShape.stroke(hasCap ? pal.tacticalGreen : LWPalette.tungstenGoldBright, lineWidth: 1.2))
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(store.outfitCaptured ? "تحديث بصمة الهوية أو الملابس" : "تصوير الهوية أو الملابس")

                                Button {
                                    SoundEngine.shared.playUiClick()
                                    store.isDarkMode.toggle()
                                    store.save()
                                } label: {
                                    let tShape = ChamferedRectShape(cut: 7)
                                    HStack(spacing: 5) {
                                        Image(systemName: store.isDarkMode ? "sun.max.fill" : "moon.fill")
                                            .font(.system(size: 14, weight: .bold))
                                            .foregroundColor(LWPalette.tungstenGoldBright)
                                        Text(store.isDarkMode ? "مشرق" : "داكن")
                                            .font(LWFont.cairo(11, weight: .black))
                                            .foregroundColor(LWPalette.broadcastWhite)
                                    }
                                    .padding(.horizontal, 10)
                                    .frame(minHeight: 48)
                                    .background(tShape.fill(pal.isDark ? pal.studioPanel : LWPalette.hudInk))
                                    .overlay(tShape.stroke(pal.isDark ? LWPalette.tungstenGoldBright : LWPalette.broadcastWhite.opacity(0.2), lineWidth: 1.2))
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel(store.isDarkMode ? "تفعيل الوضع المشرق" : "تفعيل الوضع الداكن")
                            }

                            // 2) Flexible Floating Chamfered Weapon Stage Pad
                            let stageShape = ChamferedRectShape(cut: 22)
                            Button {
                                SoundEngine.shared.playUiClick()
                                store.screen = .loadout
                            } label: {
                                ZStack {
                                    stageShape.fill(pal.studioInk.opacity(0.20)).offset(x: 6, y: 6)
                                    stageShape.fill(pal.studioWeaponPad)
                                    Image(equipped.imageName)
                                        .resizable()
                                        .scaledToFit()
                                        .padding(isTablet ? 22 : 12)
                                    stageShape.stroke(pal.studioInk, lineWidth: 2)
                                    TacticalCornerTicksOverlay(color: equipped.rarity.color, tickLength: 16, strokeWidth: 3)

                                    VStack {
                                        HStack(spacing: 8) {
                                            BroadcastTagPill(text: equipped.rarity.labelAr, backgroundColor: equipped.rarity.color, contentColor: LWPalette.broadcastWhite)
                                            Text(equipped.category.labelAr)
                                                .font(LWFont.cairo(isTablet ? 13 : 11, weight: .black))
                                                .foregroundColor(LWPalette.hudInk)
                                            Spacer()
                                        }
                                        .padding(isTablet ? 16 : 10)
                                        Spacer()
                                    }

                                    VStack {
                                        Spacer()
                                        HStack {
                                            Spacer()
                                            BroadcastTagPill(
                                                text: "اضغط لتغيير السلاح • \(store.unlockedBlasterIds.count)/23",
                                                backgroundColor: LWPalette.hudInk,
                                                contentColor: LWPalette.broadcastWhite
                                            )
                                            .padding(isTablet ? 14 : 9)
                                        }
                                    }
                                }
                                .frame(maxWidth: .infinity)
                                .frame(minHeight: 130, maxHeight: isTablet ? 340 : 210)
                                .offset(y: weaponFloatY)
                            }
                            .buttonStyle(.plain)
                            .padding(.horizontal, isTablet ? 22 : 4)

                            // 3) Bottom Broadcast Telemetry Bar
                            let barShape = ChamferedRectShape(cut: 10)
                            HStack {
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(equipped.nameAr)
                                        .font(LWFont.alexandria(isTablet ? 22 : 16, weight: .black))
                                        .foregroundColor(LWPalette.broadcastWhite)
                                    Text("\(equipped.fireMode.labelAr) • \(equipped.featureAr)")
                                        .font(LWFont.cairo(isTablet ? 11 : 10))
                                        .foregroundColor(LWPalette.broadcastWhite.opacity(0.72))
                                        .lineLimit(1)
                                }
                                Spacer()
                                HStack(spacing: isTablet ? 20 : 12) {
                                    heroTelemetry("الضرر", "\(equipped.damage)", pal.broadcastRed, isTablet: isTablet)
                                    heroTelemetry("المعدل", "\(equipped.rpm)", pal.alphaBlue, isTablet: isTablet)
                                    heroTelemetry("المخزن", "\(equipped.magazineSize)", LWPalette.tungstenGoldBright, isTablet: isTablet)
                                }
                            }
                            .padding(.horizontal, isTablet ? 20 : 14)
                            .padding(.vertical, isTablet ? 12 : 8)
                            .background(barShape.fill(LWPalette.hudInk))
                            .overlay(barShape.stroke(pal.isDark ? pal.studioBorder : .clear, lineWidth: 1))
                            .padding(.horizontal, isTablet ? 22 : 4)
                        }
                    }
                    .padding(.horizontal, isTablet ? 28 : 16)
                    .padding(.vertical, isTablet ? 20 : 10)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .onAppear {
                withAnimation(.easeInOut(duration: 2.8).repeatForever(autoreverses: true)) {
                    weaponFloatY = 3
                }
            }
        }
    }

    private func valorantMenuRow(
        _ title: String,
        meta: String,
        icon: String,
        accent: Color,
        highlightMeta: Bool = false,
        isTablet: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button {
            SoundEngine.shared.playUiClick()
            action()
        } label: {
            VStack(spacing: 0) {
                HStack {
                    HStack(spacing: 9) {
                        Rectangle().fill(accent).frame(width: 4, height: 18)
                        Image(systemName: icon)
                            .font(.system(size: isTablet ? 17 : 14, weight: .bold))
                            .foregroundColor(pal.studioInk)
                        Text(title)
                            .font(LWFont.alexandria(isTablet ? 15 : 12, weight: .black))
                            .foregroundColor(pal.studioInk)
                            .lineLimit(1)
                    }
                    Spacer()
                    Text(meta)
                        .font(LWFont.badgeValue(meta, size: 12, weight: .black))
                        .foregroundColor(pal.studioInk)
                        .lineLimit(1)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(SlantedPlateShape(skew: 4).fill(highlightMeta ? pal.tungstenGold : pal.studioPanel))
                }
                .frame(minHeight: isTablet ? 46 : 38)
                .padding(.horizontal, 2)

                Rectangle().fill(pal.studioBorder.opacity(0.72)).frame(height: 1)
            }
        }
        .buttonStyle(.plain)
    }

    private func heroTelemetry(_ label: String, _ value: String, _ accent: Color, isTablet: Bool) -> some View {
        VStack(spacing: 0) {
            Text(label)
                .font(LWFont.cairo(9, weight: .bold))
                .foregroundColor(LWPalette.broadcastWhite.opacity(0.65))
            Text(value)
                .font(LWFont.barlow(isTablet ? 24 : 17, weight: .black))
                .foregroundColor(accent)
        }
    }
}

import SwiftUI

// MARK: - 1) AuthView (Matching Android Google 4-Color Logo + Guest Flow)

struct AuthView: View {
    @ObservedObject var store: GameStore
    @State private var guestName: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.42)

            HStack(spacing: 24) {
                // Brand Showcase Column
                VStack(alignment: .leading, spacing: 14) {
                    HStack(spacing: 12) {
                        Image("ic_pulse_logo")
                            .resizable()
                            .scaledToFill()
                            .frame(width: 64, height: 64)
                            .clipShape(ChamferedRectShape(cut: 12))
                            .overlay(ChamferedRectShape(cut: 12).stroke(pal.broadcastRed, lineWidth: 2))

                        VStack(alignment: .leading, spacing: 2) {
                            Text("نبض الليزر")
                                .font(LWFont.alexandria(26, weight: .black))
                                .foregroundColor(pal.studioInk)
                            Text("LIGHT WARS • v4.0.0")
                                .font(LWFont.chakra(12, weight: .bold))
                                .foregroundColor(pal.broadcastRed)
                        }
                    }

                    Text("قتال AR جماعي مباشر عبر شبكة Wi-Fi المحلية بين آيفون وأندرويد بدون إنترنت — مع سلاح ثلاثي الأبعاد نظيف ومواصفات البث الاحترافي.")
                        .font(LWFont.cairo(13, weight: .semibold))
                        .foregroundColor(pal.studioMuted)
                        .lineSpacing(4)

                    HStack(spacing: 8) {
                        featureChip(icon: "wifi", text: "لعب مشترك أندرويد وآيفون")
                        featureChip(icon: "cube.transparent", text: "سلاح 3D بدون يد")
                    }

                    Text("تطوير: بشار فواز الهذلي")
                        .font(LWFont.cairo(11, weight: .bold))
                        .foregroundColor(pal.tungstenGold)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                // Sign-In / Guest Card
                LWCard(accent: pal.broadcastRed, padding: 18) {
                    VStack(spacing: 12) {
                        Text("ابدأ المعركة")
                            .font(LWFont.alexandria(19, weight: .heavy))
                            .foregroundColor(pal.studioInk)

                        TextField("اكتب اسم المقاتل", text: $guestName)
                            .font(LWFont.cairo(14, weight: .semibold))
                            .padding(.horizontal, 12)
                            .frame(minHeight: 48)
                            .background(pal.studioPanel)
                            .clipShape(ChamferedRectShape(cut: 8))
                            .overlay(ChamferedRectShape(cut: 8).stroke(pal.studioBorder, lineWidth: 1))
                            .foregroundColor(pal.studioInk)

                        Button {
                            let chosen = guestName.trimmingCharacters(in: .whitespacesAndNewlines)
                            store.playerName = chosen.isEmpty ? store.playerName : String(chosen.prefix(18))
                            store.isGuest = false
                            store.authEmail = "حساب محلي جاهز للمزامنة لاحقاً"
                            store.hasCompletedAuthChoice = true
                            store.save()
                            store.showToast("تم حفظ ملف اللاعب — يمكنك ربط Google لاحقاً")
                        } label: {
                            HStack(spacing: 10) {
                                GoogleLogoView(size: 20)
                                Text("متابعة بحساب Google")
                                    .font(LWFont.alexandria(13, weight: .bold))
                                    .foregroundColor(Color(hex: 0x14171D))
                                Spacer()
                            }
                            .padding(.horizontal, 14)
                            .frame(minHeight: 48)
                            .background(Color.white)
                            .clipShape(ChamferedRectShape(cut: 8))
                            .overlay(ChamferedRectShape(cut: 8).stroke(Color(hex: 0xD0D5DD), lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        LWPrimaryButton(
                            title: "دخول مباشر كضيف",
                            subtitle: "حفظ التقدم والأسلحة محلياً على جهازك",
                            icon: "person.fill.checkmark",
                            color: pal.broadcastRed,
                            compact: true
                        ) {
                            store.completeAuthAsGuest(name: guestName)
                        }

                        Text("اللعب الجماعي عبر Wi-Fi يعمل فوراً بدون تسجيل دخول أو إنترنت.")
                            .font(LWFont.cairo(10))
                            .foregroundColor(pal.studioMuted)
                            .multilineTextAlignment(.center)
                    }
                }
                .frame(maxWidth: 330)
            }
            .padding(.horizontal, 28)
            .padding(.vertical, 16)
        }
        .onAppear {
            guestName = store.playerName
        }
    }

    private func featureChip(icon: String, text: String) -> some View {
        HStack(spacing: 5) {
            Image(systemName: icon)
                .font(.system(size: 11, weight: .bold))
                .foregroundColor(pal.alphaBlue)
            Text(text)
                .font(LWFont.cairo(10, weight: .bold))
                .foregroundColor(pal.studioInk)
        }
        .padding(.horizontal, 9)
        .padding(.vertical, 6)
        .background(pal.studioSurface.opacity(0.9))
        .clipShape(ChamferedRectShape(cut: 6))
        .overlay(ChamferedRectShape(cut: 6).stroke(pal.studioBorder, lineWidth: 1))
    }
}

// MARK: - 2) HomeView (Broadcast Studio Hub — Matching Android HomeScreen.kt)

struct HomeView: View {
    @ObservedObject var store: GameStore
    @ObservedObject var lan: LanManager
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.34)

            VStack(spacing: 10) {
                // Top Broadcast Bar
                HStack(spacing: 10) {
                    Image("ic_pulse_logo")
                        .resizable()
                        .scaledToFill()
                        .frame(width: 42, height: 42)
                        .clipShape(ChamferedRectShape(cut: 8))

                    VStack(alignment: .leading, spacing: 1) {
                        Text(store.playerName)
                            .font(LWFont.alexandria(15, weight: .heavy))
                            .foregroundColor(pal.studioInk)
                            .lineLimit(1)
                        HStack(spacing: 6) {
                            Text("المستوى \(store.level)")
                                .font(LWFont.chakra(11, weight: .bold))
                                .foregroundColor(pal.broadcastRed)
                            Text("•")
                                .foregroundColor(pal.studioMuted)
                            Text("بشار فواز الهذلي")
                                .font(LWFont.cairo(10, weight: .semibold))
                                .foregroundColor(pal.studioMuted)
                        }
                    }

                    Spacer()

                    // L-Bucks pill
                    HStack(spacing: 5) {
                        Image(systemName: "bolt.circle.fill")
                            .foregroundColor(pal.tungstenGold)
                            .font(.system(size: 14))
                        Text("\(store.lBucks)")
                            .font(LWFont.chakra(13, weight: .bold))
                            .foregroundColor(pal.studioInk)
                    }
                    .padding(.horizontal, 10)
                    .frame(minHeight: 40)
                    .background(pal.studioSurface.opacity(0.95))
                    .clipShape(ChamferedRectShape(cut: 7))
                    .overlay(ChamferedRectShape(cut: 7).stroke(pal.tungstenGold.opacity(0.6), lineWidth: 1))

                    // Dark / Light Toggle
                    Button {
                        store.isDarkMode.toggle()
                        store.save()
                    } label: {
                        Image(systemName: store.isDarkMode ? "sun.max.fill" : "moon.fill")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(pal.tungstenGold)
                            .frame(width: 48, height: 48)
                            .background(pal.studioSurface.opacity(0.95))
                            .clipShape(ChamferedRectShape(cut: 8))
                            .overlay(ChamferedRectShape(cut: 8).stroke(pal.studioBorder, lineWidth: 1))
                    }
                    .accessibilityLabel("تبديل الوضع الليلي والنهاري")

                    // Settings Button
                    Button {
                        store.screen = .settings
                    } label: {
                        Image(systemName: "gearshape.fill")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(pal.studioInk)
                            .frame(width: 48, height: 48)
                            .background(pal.studioSurface.opacity(0.95))
                            .clipShape(ChamferedRectShape(cut: 8))
                            .overlay(ChamferedRectShape(cut: 8).stroke(pal.studioBorder, lineWidth: 1))
                    }
                    .accessibilityLabel("الإعدادات")
                }

                // Main Split Body: Left Actions / Right Live 3D Blaster Stage
                HStack(spacing: 14) {
                    // Play & Navigation Column
                    VStack(spacing: 10) {
                        LWPrimaryButton(
                            title: "إنشاء غرفة",
                            subtitle: "2 ضد 2 • 3 ضد 3 • حر حتى 8 لاعبين (أندرويد وآيفون)",
                            icon: "wifi.router.fill",
                            color: pal.broadcastRed
                        ) {
                            lan.startHosting(store: store)
                            store.screen = .hostLobby
                        }

                        LWSecondaryButton(
                            title: "انضمام لغرفة عبر Wi-Fi",
                            icon: "antenna.radiowaves.left.and.right",
                            accent: pal.alphaBlue
                        ) {
                            lan.startDiscovery()
                            store.screen = .joinLobby
                        }
                        .frame(maxWidth: .infinity)

                        // Quick Studio Grid (6 Matching Modules)
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                            hubTile(title: "الترسانة", badge: "\(store.unlockedBlasterIds.count)/23", icon: "shield.lefthalf.filled", accent: pal.studioInk) {
                                store.screen = .loadout
                            }
                            hubTile(title: "ورشة السلاح", badge: "9 خانات", icon: "wrench.and.screwdriver.fill", accent: pal.alphaBlue) {
                                store.screen = .gunsmith
                            }
                            hubTile(title: "تذكرة الموسم", badge: store.claimableSeasonCount > 0 ? "+\(store.claimableSeasonCount)" : "12", icon: "star.circle.fill", accent: pal.tungstenGold) {
                                store.screen = .seasonPass
                            }
                            hubTile(title: "الصناديق", badge: "\(store.pendingLootBoxes.count)", icon: "shippingbox.fill", accent: pal.epicViolet) {
                                store.screen = .lootBoxes
                            }
                            hubTile(title: "المتصدرون", badge: "ترتيب", icon: "trophy.fill", accent: pal.tacticalGreen) {
                                store.syncLocalLeaderboard()
                                store.screen = .leaderboard
                            }
                            hubTile(title: "الأصدقاء", badge: "\(store.friends.count)", icon: "person.2.fill", accent: pal.tacticalTeal) {
                                store.screen = .friends
                            }
                        }

                        Spacer(minLength: 0)
                    }
                    .frame(maxWidth: .infinity)

                    // 3D Live Weapon Card (Clean Handless Turntable)
                    LWCard(accent: store.selectedBlaster.rarity.color, padding: 10) {
                        VStack(spacing: 6) {
                            HStack {
                                VStack(alignment: .leading, spacing: 1) {
                                    Text(store.selectedBlaster.nameAr)
                                        .font(LWFont.alexandria(16, weight: .heavy))
                                        .foregroundColor(pal.studioInk)
                                    Text("\(store.selectedBlaster.category.labelAr) • \(store.selectedBlaster.fireMode.labelAr)")
                                        .font(LWFont.cairo(10, weight: .semibold))
                                        .foregroundColor(pal.studioMuted)
                                }
                                Spacer()
                                Text(store.selectedBlaster.rarity.labelAr)
                                    .font(LWFont.cairo(10, weight: .bold))
                                    .foregroundColor(.white)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(store.selectedBlaster.rarity.color)
                                    .clipShape(ChamferedRectShape(cut: 5))
                            }

                            ZStack {
                                RoundedRectangle(cornerRadius: 10)
                                    .fill(pal.studioWeaponPad.opacity(pal.isDark ? 0.16 : 0.72))
                                Image(store.selectedBlaster.imageName)
                                    .resizable()
                                    .scaledToFit()
                                    .opacity(0.14)
                                GunsmithPreviewView(blaster: store.selectedBlaster, customization: store.customization, autoSpin: true)
                            }
                            .frame(maxHeight: .infinity)
                            .clipShape(RoundedRectangle(cornerRadius: 10))

                            HStack(spacing: 12) {
                                statMini(label: "ضرر", value: "\(store.selectedBlaster.damage)", color: pal.broadcastRed)
                                statMini(label: "RPM", value: "\(store.selectedBlaster.rpm)", color: pal.alphaBlue)
                                statMini(label: "مخزن", value: "\(store.selectedBlaster.magazineSize)", color: pal.tungstenGold)
                            }

                            LWStatBar(
                                label: "التقدم للمستوى \(store.level + 1)",
                                valueText: "\(store.xp) / \(store.xpForNextLevel) XP",
                                progress: store.xpProgress,
                                color: pal.tacticalGreen
                            )
                        }
                    }
                    .frame(width: 280)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }

    private func hubTile(title: String, badge: String, icon: String, accent: Color, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Image(systemName: icon)
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(accent)
                    Spacer()
                    Text(badge)
                        .font(LWFont.chakra(10, weight: .bold))
                        .foregroundColor(accent)
                }
                Text(title)
                    .font(LWFont.alexandria(11, weight: .bold))
                    .foregroundColor(pal.studioInk)
                    .lineLimit(1)
            }
            .padding(10)
            .frame(maxWidth: .infinity, minHeight: 62, alignment: .leading)
            .background(ChamferedRectShape(cut: 8).fill(pal.studioSurface.opacity(0.95)))
            .overlay(ChamferedRectShape(cut: 8).stroke(pal.studioBorder, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func statMini(label: String, value: String, color: Color) -> some View {
        VStack(spacing: 1) {
            Text(value)
                .font(LWFont.chakra(13, weight: .heavy))
                .foregroundColor(color)
            Text(label)
                .font(LWFont.cairo(9, weight: .bold))
                .foregroundColor(pal.studioMuted)
        }
        .frame(maxWidth: .infinity)
    }
}

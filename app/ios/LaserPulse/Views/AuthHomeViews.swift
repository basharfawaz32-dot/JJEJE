import SwiftUI
import UIKit

// MARK: - Google iOS OAuth Client Setup Sheet (100% Free Google Cloud Setup)

struct GoogleIosClientSetupSheet: View {
    @ObservedObject var store: GameStore
    @State private var clientIdInput: String = ""
    @State private var localError: String? = nil
    @Environment(\.dismiss) private var dismiss
    @Environment(\.lwPalette) private var pal

    private let bundleId = "com.aistudio.lightwarslan.xktpqr"

    var body: some View {
        ZStack {
            pal.studioBg.ignoresSafeArea()
            ScrollView(showsIndicators: false) {
                VStack(alignment: .leading, spacing: 14) {
                    HStack {
                        GoogleLogoView(size: 24)
                        Text("تفعيل تسجيل الدخول عبر قوقل على iOS")
                            .font(LWFont.alexandria(17, weight: .black))
                            .foregroundColor(pal.studioInk)
                        Spacer()
                        Button {
                            dismiss()
                        } label: {
                            Image(systemName: "xmark")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundColor(pal.studioInk)
                                .frame(width: 48, height: 48)
                        }
                        .accessibilityLabel("إغلاق")
                    }

                    Text("أنشئ معرّف iOS OAuth مجاني من Google Cloud أو Firebase لنفس المشروع بدون أي اشتراك مدفوع والصقه هنا مرة واحدة:")
                        .font(LWFont.cairo(12, weight: .semibold))
                        .foregroundColor(pal.studioMuted)

                    VStack(alignment: .leading, spacing: 6) {
                        Text("1. في Google Cloud Console ← APIs & Services ← Credentials ← Create OAuth client ID ← اختر iOS")
                            .font(LWFont.cairo(11, weight: .bold))
                            .foregroundColor(pal.studioInk)
                        Text("2. أدخل Bundle ID التالي بالضبط:")
                            .font(LWFont.cairo(11, weight: .bold))
                            .foregroundColor(pal.studioInk)
                        HStack {
                            Text(bundleId)
                                .font(LWFont.mono(12, weight: .bold))
                                .foregroundColor(LWPalette.tungstenGoldBright)
                                .lineLimit(1)
                            Spacer()
                            Button {
                                UIPasteboard.general.string = bundleId
                                store.showToast("تم نسخ Bundle ID!")
                            } label: {
                                Label("نسخ", systemImage: "doc.on.doc.fill")
                                    .font(LWFont.cairo(11, weight: .black))
                                    .foregroundColor(LWPalette.broadcastWhite)
                                    .padding(.horizontal, 10)
                                    .frame(minHeight: 40)
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(ChamferedRectShape(cut: 8).fill(LWPalette.hudInk))

                        Text("3. انسخ Client ID الناتج (ينتهي بـ .apps.googleusercontent.com) والصقه هنا:")
                            .font(LWFont.cairo(11, weight: .bold))
                            .foregroundColor(pal.studioInk)
                    }
                    .padding(12)
                    .background(ChamferedRectShape(cut: 10).fill(pal.studioSurface))
                    .overlay(ChamferedRectShape(cut: 10).stroke(pal.studioBorder, lineWidth: 1))

                    TextField("550427041031-xxxxxxxx.apps.googleusercontent.com", text: $clientIdInput)
                        .font(LWFont.mono(12))
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                        .padding(.horizontal, 12)
                        .frame(minHeight: 48)
                        .background(pal.studioPanel)
                        .clipShape(ChamferedRectShape(cut: 8))
                        .overlay(ChamferedRectShape(cut: 8).stroke(pal.alphaBlue, lineWidth: 1.4))
                        .foregroundColor(pal.studioInk)

                    if let err = localError {
                        Text(err)
                            .font(LWFont.cairo(11, weight: .bold))
                            .foregroundColor(pal.broadcastRed)
                    }

                    LWPrimaryButton(
                        title: "حفظ وتسجيل الدخول عبر قوقل الآن",
                        icon: "checkmark.shield.fill",
                        color: pal.alphaBlue,
                        compact: true
                    ) {
                        let cleaned = clientIdInput.trimmingCharacters(in: .whitespacesAndNewlines)
                        guard FirebaseRestService.isValidGoogleClientId(cleaned) else {
                            localError = "تأكد أن المعرّف صحيح وينتهي بـ .apps.googleusercontent.com"
                            return
                        }
                        localError = nil
                        store.signInWithGoogle(iosClientIdOverride: cleaned)
                    }
                }
                .padding(20)
            }
        }
        .onAppear {
            clientIdInput = store.configuredIosClientId
        }
    }
}

// MARK: - 1) AuthView (Exact 2-Column Match to Android AuthScreen.kt — Google Sign-In Only + Guest Mode)

struct AuthView: View {
    @ObservedObject var store: GameStore
    @State private var guestName: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        GeometryReader { geo in
            let isTablet = geo.size.width >= 900 && geo.size.height >= 560
            ZStack {
                LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.72)

                HStack(spacing: isTablet ? 32 : 16) {
                    // Right Side (RTL): Brand Identity & Feature List
                    ScrollView(showsIndicators: false) {
                        VStack(alignment: .leading, spacing: isTablet ? 16 : 10) {
                            HStack(spacing: 14) {
                                let logoShape = ChamferedRectShape(cut: 13)
                                Image("ic_pulse_logo")
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: isTablet ? 76 : 56, height: isTablet ? 76 : 56)
                                    .background(Color(hex: 0x101318))
                                    .clipShape(logoShape)
                                    .overlay(logoShape.stroke(pal.broadcastRed, lineWidth: 1.8))

                                VStack(alignment: .leading, spacing: 3) {
                                    Text(LWBrand.appNameAr)
                                        .font(LWFont.alexandria(isTablet ? 34 : 25, weight: .black))
                                        .foregroundColor(pal.studioInk)
                                    HStack(spacing: 8) {
                                        BroadcastTagPill(text: "الإصدار الرسمي", backgroundColor: pal.broadcastRed, contentColor: LWPalette.broadcastWhite)
                                        Text("v\(LWBrand.versionName)")
                                            .font(LWFont.barlow(14, weight: .black))
                                            .foregroundColor(pal.studioMuted)
                                    }
                                }
                            }

                            Text("احفظ تقدمك وأضف أصدقاءك أو ابدأ كضيف فوراً")
                                .font(LWFont.alexandria(isTablet ? 18 : 14, weight: .black))
                                .foregroundColor(pal.studioInk)

                            Text("اللعب داخل الغرفة يبقى 100% محلياً عبر الواي فاي ونقطة الاتصال بدون إنترنت — السحابة مخصصة فقط لحفظ الحساب وقائمة المتصدرين والأصدقاء.")
                                .font(LWFont.cairo(isTablet ? 13 : 11))
                                .foregroundColor(pal.studioMuted)
                                .lineSpacing(3)

                            VStack(alignment: .leading, spacing: 6) {
                                featureLine(icon: "wifi.router.fill", text: "مباريات محلية حتى 8 لاعبين + طور 2 ضد 2 و3 ضد 3 (أندرويد وآيفون)", tint: pal.tacticalGreen)
                                featureLine(icon: "chart.bar.fill", text: "قائمة متصدرين حقيقية متاحة للضيوف أيضاً", tint: pal.tungstenGold)
                                featureLine(icon: "person.2.fill", text: "إضافة الأصدقاء بكود خاص ومزامنة التقدم (عبر حساب قوقل)", tint: pal.alphaBlue)
                                featureLine(icon: "hand.raised.fill", text: "سلاح 3D بتفاصيل اليد القتالية مثل اللعبة الأصلية", tint: pal.broadcastRed)
                            }

                            DeveloperCreditBadge(compact: false)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .frame(maxWidth: .infinity)

                    // Left Side (RTL): Sign-In with Google / Guest Card
                    let cardShape = ChamferedRectShape(cut: 18)
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: isTablet ? 13 : 10) {
                            Text("اختر طريقة الدخول")
                                .font(LWFont.alexandria(isTablet ? 19 : 16, weight: .black))
                                .foregroundColor(pal.studioInk)

                            Button {
                                store.signInWithGoogle()
                            } label: {
                                HStack(spacing: 10) {
                                    if store.authLoading {
                                        ProgressView()
                                            .tint(Color(hex: 0x4285F4))
                                    } else {
                                        GoogleLogoView(size: 20)
                                    }
                                    Text(store.authLoading ? "جاري تسجيل الدخول عبر قوقل..." : "تسجيل الدخول عبر قوقل")
                                        .font(LWFont.alexandria(13, weight: .bold))
                                        .foregroundColor(Color(hex: 0x1F1F1F))
                                    Spacer()
                                    if !store.hasResolvedGoogleIosClientId {
                                        Text("إعداد")
                                            .font(LWFont.cairo(10, weight: .black))
                                            .foregroundColor(Color(hex: 0x1A73E8))
                                    }
                                }
                                .padding(.horizontal, 14)
                                .frame(minHeight: 48)
                                .background(Color.white)
                                .clipShape(RoundedRectangle(cornerRadius: 10))
                                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color(hex: 0xDADCE0), lineWidth: 1.4))
                            }
                            .buttonStyle(.plain)
                            .disabled(store.authLoading)

                            Text("موصى به: يحفظ مستواك وإنجازاتك ويفعّل إضافة الأصدقاء والمنافسة في المتصدرين عبر حساب قوقل.")
                                .font(LWFont.cairo(10))
                                .foregroundColor(pal.studioMuted)
                                .multilineTextAlignment(.center)

                            if let errMsg = store.authErrorMessage, !errMsg.isEmpty {
                                Text(errMsg)
                                    .font(LWFont.cairo(11, weight: .bold))
                                    .foregroundColor(pal.broadcastRed)
                                    .multilineTextAlignment(.center)
                                    .padding(9)
                                    .frame(maxWidth: .infinity)
                                    .background(ChamferedRectShape(cut: 8).fill(pal.broadcastRed.opacity(0.14)))
                                    .overlay(ChamferedRectShape(cut: 8).stroke(pal.broadcastRed, lineWidth: 1))
                            }

                            HStack(spacing: 10) {
                                Rectangle().fill(pal.studioBorder).frame(height: 1)
                                Text("أو")
                                    .font(LWFont.cairo(12, weight: .black))
                                    .foregroundColor(pal.studioMuted)
                                Rectangle().fill(pal.studioBorder).frame(height: 1)
                            }

                            VStack(alignment: .leading, spacing: 7) {
                                Text("الدخول كضيف (تختار اسمك الآن وتقدر تربط قوقل لاحقاً)")
                                    .font(LWFont.cairo(11, weight: .bold))
                                    .foregroundColor(pal.studioInk)

                                TextField("اسم الحساب كضيف", text: $guestName)
                                    .font(LWFont.cairo(14, weight: .semibold))
                                    .padding(.horizontal, 12)
                                    .frame(minHeight: 48)
                                    .background(pal.studioPanel)
                                    .clipShape(ChamferedRectShape(cut: 8))
                                    .overlay(ChamferedRectShape(cut: 8).stroke(pal.alphaBlue.opacity(0.65), lineWidth: 1.2))
                                    .foregroundColor(pal.studioInk)

                                LWPrimaryButton(
                                    title: "المتابعة كضيف",
                                    icon: "play.fill",
                                    color: LWPalette.hudInk,
                                    foreground: LWPalette.broadcastWhite,
                                    compact: true
                                ) {
                                    store.completeAuthAsGuest(name: guestName)
                                }
                            }

                            Text("بصفتك ضيفاً يمكنك اللعب المحلي الكامل مع أندرويد ومتابعة المتصدرين العالميين — إضافة الأصدقاء وحفظ الحساب تتطلب قوقل.")
                                .font(LWFont.cairo(10))
                                .foregroundColor(pal.studioMuted)
                                .multilineTextAlignment(.center)
                                .padding(8)
                                .frame(maxWidth: .infinity)
                                .background(pal.studioPanel)
                                .clipShape(ChamferedRectShape(cut: 6))
                        }
                        .padding(isTablet ? 24 : 16)
                    }
                    .frame(maxWidth: .infinity)
                    .background(cardShape.fill(pal.studioSurface.opacity(0.96)))
                    .overlay(cardShape.stroke(pal.studioInk, lineWidth: 2))
                }
                .padding(.horizontal, isTablet ? 36 : 18)
                .padding(.vertical, isTablet ? 20 : 12)
            }
        }
        .onAppear { guestName = store.playerName }
        .sheet(isPresented: $store.showGoogleClientSetupSheet) {
            GoogleIosClientSetupSheet(store: store)
                .environment(\.lwPalette, pal)
        }
    }

    private func featureLine(icon: String, text: String, tint: Color) -> some View {
        HStack(spacing: 8) {
            Image(systemName: icon)
                .font(.system(size: 14, weight: .bold))
                .foregroundColor(tint)
            Text(text)
                .font(LWFont.cairo(11, weight: .bold))
                .foregroundColor(pal.studioInk)
        }
    }
}

// MARK: - 2) HomeView (Exact 1:1 RTL Valorant Sidebar + Non-Overlapping Hero Weapon Stage Matching Android HomeScreen.kt)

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
                                            playShape.fill(pal.broadcastRed)
                                            TacticalDiagonalHatchOverlay(color: .white, alpha: 0.08, step: 14).clipShape(playShape)
                                        }
                                    )
                                    .overlay(playShape.stroke(pal.studioInk, lineWidth: 1.8))
                                    .shadow(color: pal.studioInk.opacity(0.28), radius: 0, x: 4, y: 4)
                                }
                                .buttonStyle(.plain)

                                Spacer().frame(height: 7)

                                // Blue Join Plate
                                Button {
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
                                    .background(joinShape.fill(pal.alphaBlue))
                                    .overlay(joinShape.stroke(pal.studioInk, lineWidth: 1.5))
                                    .shadow(color: pal.studioInk.opacity(0.18), radius: 0, x: 3, y: 3)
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
                                        text: "تتبع ARKit 360°",
                                        backgroundColor: LWPalette.hudInk,
                                        contentColor: LWPalette.tungstenGoldBright
                                    )
                                    BroadcastTagPill(
                                        text: "وميض بصري + صوت",
                                        backgroundColor: pal.studioSurface,
                                        contentColor: pal.studioInk
                                    )
                                    .overlay(SlantedPlateShape(skew: 6).stroke(pal.isDark ? pal.studioBorder : pal.studioInk, lineWidth: 1))
                                }

                                Spacer()

                                Button {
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
                                store.screen = .loadout
                            } label: {
                                ZStack {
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
                                .shadow(color: pal.studioInk.opacity(0.20), radius: 0, x: 6, y: 6)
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
        Button(action: action) {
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

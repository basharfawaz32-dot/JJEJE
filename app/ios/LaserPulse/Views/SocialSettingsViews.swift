import SwiftUI
import UIKit

// MARK: - 11) LeaderboardView (Exact Match to Android LeaderboardScreen.kt + Google Friends Sync)

struct LeaderboardView: View {
    @ObservedObject var store: GameStore
    @State private var showGlobal: Bool = true
    @Environment(\.lwPalette) private var pal

    private var activeEntries: [LeaderboardEntry] {
        showGlobal ? store.globalLeaderboard : store.leaderboard
    }

    private var myGlobalRank: Int? {
        store.globalLeaderboard.first(where: { $0.isLocal })?.rank
    }

    var body: some View {
        TacticalMenuFrame(currentScreen: .leaderboard, store: store, backdropImage: "img_studio_lobby_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: "المتصدرون",
                    onBack: { store.screen = .home },
                    trailingText: "\(store.pendingLootBoxes.count)"
                )

                HStack(spacing: isTablet ? 20 : 12) {
                    // Right Column (RTL): Current Player Rank Card
                    LWCard(accent: pal.tungstenGold, padding: isTablet ? 18 : 12) {
                        ScrollView(showsIndicators: false) {
                            VStack(spacing: 8) {
                                Image(systemName: "trophy.fill")
                                    .font(.system(size: isTablet ? 44 : 34))
                                    .foregroundColor(pal.tungstenGold)

                                Text(showGlobal ? "ترتيبك العالمي" : "ترتيبك المحلي")
                                    .font(LWFont.cairo(11, weight: .bold))
                                    .foregroundColor(pal.studioMuted)

                                Text(showGlobal ? (myGlobalRank.map { "#\($0)" } ?? "—") : "#\(store.localRank)")
                                    .font(LWFont.chakra(isTablet ? 42 : 32, weight: .bold))
                                    .foregroundColor(pal.tungstenGold)

                                Text(store.playerName)
                                    .font(LWFont.alexandria(16, weight: .black))
                                    .foregroundColor(pal.studioInk)
                                    .lineLimit(1)

                                GeometryReader { pg in
                                    ZStack(alignment: .leading) {
                                        Capsule().fill(pal.studioPanel)
                                        Capsule().fill(pal.alphaBlue)
                                            .frame(width: max(4, pg.size.width * store.xpProgress))
                                    }
                                }
                                .frame(height: 7)

                                Text("المستوى \(store.level) • \(store.xp) نقطة خبرة")
                                    .font(LWFont.cairo(11, weight: .bold))
                                    .foregroundColor(pal.alphaBlue)

                                HStack(spacing: 8) {
                                    TacticalStatBadge(label: "الفوز", value: "\(store.totalWins)", accent: pal.tungstenGold)
                                    TacticalStatBadge(label: "الإقصاءات", value: "\(store.totalEliminations)", accent: pal.tacticalGreen)
                                }

                                if !store.isGoogleSignedIn {
                                    Text("قراءة الترتيب العالمي متاحة فوراً للضيوف؛ اربط حسابك بقوقل لتظهر نقاطك عالمياً وتضيف الأصدقاء.")
                                        .font(LWFont.cairo(10))
                                        .foregroundColor(pal.tungstenGold)
                                        .multilineTextAlignment(.center)
                                        .padding(.top, 2)

                                    Button {
                                        store.signInWithGoogle()
                                    } label: {
                                        HStack(spacing: 8) {
                                            if store.authLoading {
                                                ProgressView().tint(Color(hex: 0x4285F4))
                                            } else {
                                                GoogleLogoView(size: 16)
                                            }
                                            Text("ربط بحساب قوقل")
                                                .font(LWFont.alexandria(11, weight: .bold))
                                                .foregroundColor(Color(hex: 0x1F1F1F))
                                        }
                                        .frame(maxWidth: .infinity, minHeight: 48)
                                        .background(Color.white)
                                        .clipShape(RoundedRectangle(cornerRadius: 8))
                                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0xDADCE0), lineWidth: 1.2))
                                    }
                                    .buttonStyle(.plain)
                                    .disabled(store.authLoading)
                                }
                            }
                            .frame(maxWidth: .infinity)
                        }
                    }
                    .frame(width: isTablet ? 310 : 230)

                    // Left Column (RTL): Global / Local Tabs + Leaderboard List
                    VStack(spacing: 10) {
                        HStack(spacing: 8) {
                            boardTabChip(label: "السيرفر العالمي", icon: "globe", selected: showGlobal, accent: pal.tungstenGold) {
                                showGlobal = true
                            }
                            boardTabChip(label: "الغرفة المحلية", icon: "wifi", selected: !showGlobal, accent: pal.alphaBlue) {
                                showGlobal = false
                            }
                            if showGlobal {
                                Button {
                                    store.fetchGlobalLeaderboard()
                                } label: {
                                    Image(systemName: "arrow.clockwise")
                                        .font(.system(size: 17, weight: .bold))
                                        .foregroundColor(pal.tungstenGold)
                                        .frame(width: 48, height: 48)
                                        .background(ChamferedRectShape(cut: 7).fill(pal.studioSurface))
                                        .overlay(ChamferedRectShape(cut: 7).stroke(pal.tungstenGold.opacity(0.65), lineWidth: 1.2))
                                }
                                .buttonStyle(.plain)
                                .accessibilityLabel("تحديث المتصدرين")
                            }
                        }

                        HStack {
                            TacticalSectionHeader(
                                title: showGlobal ? "أفضل اللاعبين الحقيقيين (\(activeEntries.count))" : "نتائج الأجهزة المحلية (\(activeEntries.count))",
                                accent: showGlobal ? pal.tungstenGold : pal.alphaBlue
                            )
                            Spacer()
                        }

                        if showGlobal && store.globalLeaderboardLoading && activeEntries.isEmpty {
                            LWCard(padding: 20) {
                                VStack(spacing: 10) {
                                    ProgressView().tint(pal.tungstenGold)
                                    Text("جاري جلب قائمة المتصدرين من السيرفر...")
                                        .font(LWFont.cairo(12))
                                        .foregroundColor(pal.studioMuted)
                                }
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                            }
                        } else if showGlobal, let err = store.globalLeaderboardError, activeEntries.isEmpty {
                            LWCard(accent: pal.broadcastRed, padding: 20) {
                                VStack(spacing: 10) {
                                    Text(err)
                                        .font(LWFont.cairo(12, weight: .bold))
                                        .foregroundColor(pal.broadcastRed)
                                        .multilineTextAlignment(.center)
                                    LWPrimaryButton(title: "إعادة المحاولة", icon: "arrow.clockwise", color: pal.tungstenGold, compact: true) {
                                        store.fetchGlobalLeaderboard()
                                    }
                                    .frame(maxWidth: 200)
                                }
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                            }
                        } else {
                            ScrollView {
                                VStack(spacing: 8) {
                                    ForEach(activeEntries) { entry in
                                        let rankColor: Color = {
                                            switch entry.rank {
                                            case 1: return pal.tungstenGold
                                            case 2: return pal.alphaBlue
                                            case 3: return pal.tacticalGreen
                                            default: return pal.studioMuted
                                            }
                                        }()
                                        let isFriendAlready = store.friends.contains(where: { $0.friendUid == entry.id })
                                        LWCard(accent: entry.isLocal ? pal.alphaBlue : rankColor.opacity(0.65), padding: 10) {
                                            HStack(spacing: 10) {
                                                Text("#\(entry.rank)")
                                                    .font(LWFont.chakra(14, weight: .bold))
                                                    .foregroundColor(rankColor)
                                                    .frame(width: 38, height: 38)
                                                    .background(Circle().fill(rankColor.opacity(0.18)))
                                                    .overlay(Circle().stroke(rankColor, lineWidth: 1.4))

                                                VStack(alignment: .leading, spacing: 2) {
                                                    Text(entry.isLocal ? "\(entry.name) (أنت)" : entry.name)
                                                        .font(LWFont.alexandria(13, weight: .black))
                                                        .foregroundColor(pal.studioInk)
                                                        .lineLimit(1)
                                                    Text("المستوى \(entry.level) • \(entry.xp) نقطة خبرة")
                                                        .font(LWFont.cairo(10))
                                                        .foregroundColor(pal.studioMuted)
                                                }
                                                Spacer()
                                                HStack(spacing: 6) {
                                                    TacticalStatBadge(label: "فوز", value: "\(entry.wins)", accent: pal.tungstenGold)
                                                        .frame(minWidth: 74, maxWidth: 88)
                                                    TacticalStatBadge(label: "إقصاء", value: "\(entry.eliminations)", accent: pal.tacticalGreen)
                                                        .frame(minWidth: 78, maxWidth: 92)
                                                }

                                                if showGlobal && store.isGoogleSignedIn && !entry.isLocal {
                                                    Button {
                                                        if !isFriendAlready {
                                                            store.addFriendFromLeaderboard(entry)
                                                        }
                                                    } label: {
                                                        Image(systemName: isFriendAlready ? "checkmark.circle.fill" : "person.badge.plus")
                                                            .font(.system(size: 17, weight: .bold))
                                                            .foregroundColor(isFriendAlready ? pal.tacticalGreen : pal.alphaBlue)
                                                            .frame(width: 48, height: 48)
                                                    }
                                                    .buttonStyle(.plain)
                                                    .disabled(isFriendAlready)
                                                    .accessibilityLabel(isFriendAlready ? "صديق مضاف" : "إضافة صديق")
                                                }
                                            }
                                        }
                                    }

                                    if activeEntries.isEmpty {
                                        LWCard(padding: 20) {
                                            Text(showGlobal
                                                 ? "لا يوجد لاعبون مسجلون على السيرفر بعد."
                                                 : "العب جولات محلية ضد أصدقائك ليظهروا معك في قائمة المتصدرين.")
                                                .font(LWFont.cairo(12, weight: .bold))
                                                .foregroundColor(pal.studioMuted)
                                                .multilineTextAlignment(.center)
                                                .frame(maxWidth: .infinity)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .padding(.horizontal, isTablet ? 22 : 14)
                .padding(.vertical, 10)
            }
        }
        .onAppear {
            store.syncLocalLeaderboard()
            if store.globalLeaderboard.isEmpty {
                store.fetchGlobalLeaderboard()
            }
        }
        .sheet(isPresented: $store.showGoogleClientSetupSheet) {
            GoogleIosClientSetupSheet(store: store)
                .environment(\.lwPalette, pal)
        }
    }

    private func boardTabChip(label: String, icon: String, selected: Bool, accent: Color, action: @escaping () -> Void) -> some View {
        let shape = ChamferedRectShape(cut: 7)
        return Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: icon)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundColor(selected ? LWPalette.hudInk : pal.studioInk)
                Text(label)
                    .font(LWFont.alexandria(12, weight: .black))
                    .foregroundColor(selected ? LWPalette.hudInk : pal.studioInk)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(shape.fill(selected ? accent : pal.studioSurface))
            .overlay(shape.stroke(selected ? accent : pal.studioBorder, lineWidth: 1.3))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - 12) FriendsView (Matches Android FriendsScreen.kt + Cloud Google Friends Sync)

struct FriendsView: View {
    @ObservedObject var store: GameStore
    @State private var codeInput: String = ""
    @State private var nameInput: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        TacticalMenuFrame(currentScreen: .friends, store: store, backdropImage: "img_armory_studio_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: "الأصدقاء (\(store.friends.count))",
                    subtitle: store.isGoogleSignedIn ? "قائمة أصدقاء موثّقة ومزامنة عبر قوقل" : "شارك كودك وأضف أصدقاءك للمنافسة المحلية",
                    onBack: { store.screen = .home },
                    trailingText: store.myFriendCode
                )

                HStack(spacing: isTablet ? 20 : 12) {
                    // Right Column (RTL): My Friend Code + Add Friend
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: 10) {
                            LWCard(accent: pal.tungstenGold, padding: 14) {
                                VStack(alignment: .leading, spacing: 8) {
                                    TacticalSectionHeader(
                                        title: "كود الصديق الخاص بك",
                                        subtitle: "شاركه مع أصدقائك ليضيفوك فوراً",
                                        accent: pal.tungstenGold
                                    )
                                    HStack {
                                        Text(store.myFriendCode)
                                            .font(LWFont.barlow(26, weight: .black))
                                            .foregroundColor(LWPalette.tungstenGoldBright)
                                            .tracking(3)
                                        Spacer()
                                        Button {
                                            UIPasteboard.general.string = store.myFriendCode
                                            store.showToast("تم نسخ كود الصداقة!")
                                        } label: {
                                            Image(systemName: "doc.on.doc.fill")
                                                .font(.system(size: 16))
                                                .foregroundColor(LWPalette.broadcastWhite)
                                                .frame(width: 48, height: 48)
                                        }
                                        .accessibilityLabel("نسخ الكود")
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .background(ChamferedRectShape(cut: 9).fill(LWPalette.hudInk))
                                }
                            }

                            LWCard(accent: pal.alphaBlue, padding: 14) {
                                VStack(alignment: .leading, spacing: 8) {
                                    TacticalSectionHeader(
                                        title: "إضافة صديق بالكود",
                                        subtitle: store.isGoogleSignedIn ? "يبحث سحابياً عن كود صديقك (6 أحرف/أرقام)" : "أدخل الكود المكوّن من 6 أحرف/أرقام",
                                        accent: pal.alphaBlue
                                    )
                                    TextField("مثال: A7K9P2", text: $codeInput)
                                        .font(LWFont.mono(13))
                                        .autocorrectionDisabled()
                                        .textInputAutocapitalization(.characters)
                                        .padding(.horizontal, 10)
                                        .frame(minHeight: 48)
                                        .background(pal.studioPanel)
                                        .clipShape(ChamferedRectShape(cut: 7))
                                        .overlay(ChamferedRectShape(cut: 7).stroke(pal.studioBorder, lineWidth: 1))
                                        .foregroundColor(pal.studioInk)

                                    if !store.isGoogleSignedIn {
                                        TextField("اسم الصديق (اختياري)", text: $nameInput)
                                            .font(LWFont.cairo(12))
                                            .padding(.horizontal, 10)
                                            .frame(minHeight: 48)
                                            .background(pal.studioPanel)
                                            .clipShape(ChamferedRectShape(cut: 7))
                                            .overlay(ChamferedRectShape(cut: 7).stroke(pal.studioBorder, lineWidth: 1))
                                            .foregroundColor(pal.studioInk)
                                    }

                                    LWPrimaryButton(
                                        title: store.isGoogleSignedIn ? "إضافة صديق من السحابة" : "إضافة صديق محلي",
                                        icon: "person.badge.plus",
                                        color: pal.alphaBlue,
                                        compact: true,
                                        enabled: codeInput.trimmingCharacters(in: .whitespacesAndNewlines).count >= (store.isGoogleSignedIn ? 6 : 4)
                                    ) {
                                        store.addFriend(code: codeInput, name: nameInput)
                                        codeInput = ""; nameInput = ""
                                    }
                                }
                            }
                        }
                    }
                    .frame(width: isTablet ? 320 : 250)

                    // Left Column (RTL): Friends List
                    LWCard(accent: pal.studioInk, padding: 14) {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack {
                                TacticalSectionHeader(
                                    title: "قائمة أصدقائك (\(store.friends.count))",
                                    subtitle: store.isGoogleSignedIn ? "متزامنة عبر حساب قوقل • اللعب 100% محلي" : "المنافسة واللعب عبر الواي فاي المحلي 100%",
                                    accent: pal.tacticalGreen
                                )
                                Spacer()
                                if store.isGoogleSignedIn {
                                    Button {
                                        store.refreshCloudFriends()
                                        store.showToast("تم تحديث قائمة الأصدقاء")
                                    } label: {
                                        Image(systemName: "arrow.clockwise")
                                            .font(.system(size: 16, weight: .bold))
                                            .foregroundColor(pal.tacticalGreen)
                                            .frame(width: 48, height: 48)
                                    }
                                    .accessibilityLabel("تحديث الأصدقاء")
                                }
                            }

                            if store.friends.isEmpty {
                                VStack(spacing: 8) {
                                    Spacer()
                                    Text(store.isGoogleSignedIn
                                         ? "لا يوجد أصدقاء مضافون سحابياً بعد.\nأدخل كود صديقك أعلاه أو أضف لاعباً من قائمة المتصدرين."
                                         : "لا يوجد أصدقاء بعد.\nأضف صديقك بالكود أعلاه للمقارنة في لوحة الصدارة المحلية.")
                                        .font(LWFont.cairo(12, weight: .bold))
                                        .foregroundColor(pal.studioMuted)
                                        .multilineTextAlignment(.center)
                                    Spacer()
                                }
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                                .background(ChamferedRectShape(cut: 10).fill(pal.studioPanel))
                            } else {
                                ScrollView {
                                    VStack(spacing: 8) {
                                        ForEach(store.friends) { f in
                                            HStack(spacing: 10) {
                                                VStack(alignment: .leading, spacing: 2) {
                                                    Text(f.displayName)
                                                        .font(LWFont.alexandria(14, weight: .black))
                                                        .foregroundColor(pal.studioInk)
                                                    Text("الكود: \(f.friendCode) • المستوى \(f.level)")
                                                        .font(LWFont.cairo(11))
                                                        .foregroundColor(pal.studioMuted)
                                                }
                                                Spacer()
                                                TacticalStatBadge(label: "فوز", value: "\(f.wins)", accent: pal.tungstenGold)
                                                    .frame(minWidth: 76, maxWidth: 92)
                                                Button {
                                                    store.removeFriend(f)
                                                } label: {
                                                    Image(systemName: "trash")
                                                        .font(.system(size: 16, weight: .bold))
                                                        .foregroundColor(pal.broadcastRed)
                                                        .frame(width: 48, height: 48)
                                                }
                                                .accessibilityLabel("حذف صديق")
                                            }
                                            .padding(.horizontal, 12)
                                            .padding(.vertical, 6)
                                            .background(ChamferedRectShape(cut: 8).fill(pal.studioPanel))
                                            .overlay(ChamferedRectShape(cut: 8).stroke(pal.studioBorder, lineWidth: 1))
                                        }
                                    }
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                }
                .padding(.horizontal, isTablet ? 22 : 14)
                .padding(.vertical, 10)
            }
        }
        .onAppear {
            if store.isGoogleSignedIn {
                store.refreshCloudFriends()
            }
        }
    }
}

// MARK: - 13) SettingsView (Exact Match to Android SettingsScreen.kt — Google Sign-In & Zero Apple Mentions)

struct SettingsView: View {
    @ObservedObject var store: GameStore
    @State private var nameDraft: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        TacticalMenuFrame(currentScreen: .settings, store: store, backdropImage: "img_studio_lobby_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: "الإعدادات",
                    onBack: { store.screen = .home },
                    trailingText: "v\(LWBrand.versionName)"
                )

                HStack(spacing: isTablet ? 20 : 14) {
                    // Right Column (RTL): Google Account, Name, Stats, Version/Developer
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: 10) {
                            // Account Card (Matches Android SettingsScreen.kt)
                            LWCard(accent: store.isGoogleSignedIn ? pal.tacticalGreen : pal.tungstenGold, padding: 14) {
                                VStack(alignment: .leading, spacing: 8) {
                                    if store.isGoogleSignedIn {
                                        TacticalSectionHeader(
                                            title: "حساب قوقل موثّق",
                                            subtitle: store.authEmail ?? "متصل بالمزامنة السحابية الآمنة",
                                            accent: pal.tacticalGreen
                                        )
                                        HStack(spacing: 8) {
                                            LWSecondaryButton(title: "مزامنة السحابة الآن", icon: "arrow.triangle.2.circlepath", accent: pal.alphaBlue) {
                                                store.syncCloudProgress()
                                                store.showToast("تمت مزامنة التقدم مع السيرفر!")
                                            }
                                            LWSecondaryButton(title: "تسجيل الخروج", icon: "rectangle.portrait.and.arrow.right", accent: pal.broadcastRed) {
                                                store.signOutGoogle()
                                            }
                                        }
                                    } else {
                                        TacticalSectionHeader(
                                            title: "حساب ضيف",
                                            subtitle: "اربط حسابك عبر قوقل لحفظ التقدم وإضافة الأصدقاء",
                                            accent: pal.tungstenGold
                                        )
                                        Button {
                                            store.signInWithGoogle()
                                        } label: {
                                            HStack(spacing: 10) {
                                                if store.authLoading {
                                                    ProgressView().tint(Color(hex: 0x4285F4))
                                                } else {
                                                    GoogleLogoView(size: 18)
                                                }
                                                Text(store.authLoading ? "جاري الربط..." : "تسجيل الدخول عبر قوقل")
                                                    .font(LWFont.alexandria(13, weight: .bold))
                                                    .foregroundColor(Color(hex: 0x1F1F1F))
                                                Spacer()
                                            }
                                            .padding(.horizontal, 14)
                                            .frame(maxWidth: .infinity, minHeight: 48)
                                            .background(Color.white)
                                            .clipShape(RoundedRectangle(cornerRadius: 9))
                                            .overlay(RoundedRectangle(cornerRadius: 9).stroke(Color(hex: 0xDADCE0), lineWidth: 1.3))
                                        }
                                        .buttonStyle(.plain)
                                        .disabled(store.authLoading)

                                        if let err = store.authErrorMessage, !err.isEmpty {
                                            Text(err)
                                                .font(LWFont.cairo(10, weight: .bold))
                                                .foregroundColor(pal.broadcastRed)
                                        }
                                    }
                                }
                            }

                            // Name Card
                            LWCard(accent: pal.alphaBlue, padding: 14) {
                                VStack(alignment: .leading, spacing: 8) {
                                    TacticalSectionHeader(
                                        title: "اسم اللاعب",
                                        subtitle: "يظهر لأصدقائك داخل الغرف المحلية والمتصدرين",
                                        accent: pal.alphaBlue
                                    )
                                    HStack(spacing: 8) {
                                        TextField("اسم المقاتل", text: $nameDraft)
                                            .font(LWFont.cairo(13, weight: .bold))
                                            .padding(.horizontal, 10)
                                            .frame(minHeight: 48)
                                            .background(pal.studioPanel)
                                            .clipShape(ChamferedRectShape(cut: 7))
                                            .overlay(ChamferedRectShape(cut: 7).stroke(pal.studioBorder, lineWidth: 1))
                                            .foregroundColor(pal.studioInk)

                                        LWSecondaryButton(title: "حفظ", icon: "checkmark", accent: pal.tacticalGreen) {
                                            store.playerName = store.sanitizePlayerName(nameDraft)
                                            nameDraft = store.playerName
                                            store.save()
                                            if store.isGoogleSignedIn {
                                                store.syncCloudProgress()
                                            }
                                            store.showToast("تم تحديث الاسم!")
                                        }
                                    }
                                }
                            }

                            // Stats Summary Card
                            LWCard(accent: pal.tungstenGold, padding: 14) {
                                VStack(alignment: .leading, spacing: 8) {
                                    TacticalSectionHeader(title: "ملخص الإنجازات", accent: pal.tungstenGold)
                                    HStack(spacing: 8) {
                                        TacticalStatBadge(label: "الترتيب", value: "#\(store.localRank)", accent: pal.tungstenGold)
                                        TacticalStatBadge(label: "المستوى", value: "\(store.level)", accent: pal.alphaBlue)
                                        TacticalStatBadge(label: "الخبرة", value: "\(store.xp)", accent: pal.tacticalGreen)
                                    }
                                    HStack(spacing: 8) {
                                        TacticalStatBadge(label: "الفوز", value: "\(store.totalWins)", accent: pal.tungstenGold)
                                        TacticalStatBadge(label: "الإقصاءات", value: "\(store.totalEliminations)", accent: pal.broadcastRed)
                                    }
                                    LWPrimaryButton(title: "تصفير الترتيب والإحصائيات", icon: "trash.fill", color: pal.broadcastRed, compact: true) {
                                        store.resetProgress()
                                    }
                                }
                            }

                            // Version & Developer Card
                            LWCard(accent: pal.tacticalGreen, padding: 14) {
                                VStack(alignment: .leading, spacing: 10) {
                                    HStack(spacing: 10) {
                                        Image("ic_pulse_logo")
                                            .resizable()
                                            .scaledToFill()
                                            .frame(width: 44, height: 44)
                                            .clipShape(ChamferedRectShape(cut: 9))
                                            .overlay(ChamferedRectShape(cut: 9).stroke(pal.tacticalGreen, lineWidth: 1.5))
                                        VStack(alignment: .leading, spacing: 3) {
                                            Text(LWBrand.appNameAr)
                                                .font(LWFont.alexandria(15, weight: .black))
                                                .foregroundColor(pal.studioInk)
                                            DeveloperCreditBadge(compact: true)
                                        }
                                        Spacer()
                                    }
                                    HStack(spacing: 8) {
                                        TacticalStatBadge(label: "الإصدار", value: "v\(LWBrand.versionName)", accent: pal.tacticalGreen)
                                        TacticalStatBadge(label: "رقم البناء", value: "#\(LWBrand.buildCode)", accent: pal.alphaBlue)
                                    }
                                }
                            }
                        }
                        .padding(.bottom, 10)
                    }
                    .frame(maxWidth: .infinity)

                    // Left Column (RTL): Gameplay & Audio Preferences
                    LWCard(padding: isTablet ? 18 : 12) {
                        ScrollView(showsIndicators: false) {
                            VStack(alignment: .leading, spacing: 12) {
                                TacticalSectionHeader(
                                    title: "تفضيلات اللعب والصوت",
                                    subtitle: "مخصصة للعب السلس على آيفون وآيباد",
                                    accent: pal.tacticalGreen
                                )

                                HStack(spacing: 8) {
                                    TacticalStatBadge(label: "وضع التتبع المكتشف", value: "ARKit 360°", accent: pal.tungstenGold)
                                    TacticalStatBadge(label: "تأكيد الإصابة", value: "وميض + صوت", accent: pal.alphaBlue)
                                }

                                settingToggleRow(
                                    title: "وضع الأداء للأجهزة الضعيفة",
                                    subtitle: "يخفف المؤثرات لضمان سلاسة اللعب",
                                    icon: "speedometer",
                                    isOn: $store.lowPowerMode
                                )
                                settingToggleRow(
                                    title: "الوضع الداكن",
                                    subtitle: store.isDarkMode ? "واجهة قتالية داكنة مريحة للعين" : "واجهة بث صناعية مشرقة",
                                    icon: store.isDarkMode ? "moon.fill" : "sun.max.fill",
                                    isOn: $store.isDarkMode
                                )
                                settingToggleRow(
                                    title: "المؤثرات الصوتية",
                                    subtitle: "أصوات الإطلاق والتلقيم والانفجارات",
                                    icon: "speaker.wave.2.fill",
                                    isOn: $store.soundEnabled
                                )
                                LWSecondaryButton(title: "تجربة صوت الإطلاق الآن", icon: "speaker.wave.3.fill", accent: pal.alphaBlue) {
                                    if store.soundEnabled {
                                        SoundEngine.shared.soundEnabled = true
                                        SoundEngine.shared.playShot(type: store.selectedBlaster.soundType)
                                    } else {
                                        store.showToast("فعّل المؤثرات الصوتية أولاً")
                                    }
                                }
                                settingToggleRow(
                                    title: "الاهتزاز",
                                    subtitle: "اهتزاز تفاعلي عند الإطلاق والإصابة",
                                    icon: "iphone.radiowaves.left.and.right",
                                    isOn: $store.hapticsEnabled
                                )
                                settingToggleRow(
                                    title: "الكاميرا المباشرة (ARKit)",
                                    subtitle: "أطفئها لاستخدام خلفية الساحة الرقمية",
                                    icon: "camera.fill",
                                    isOn: $store.cameraEnabled
                                )
                                settingToggleRow(
                                    title: "التصويب بالجيروسكوب",
                                    subtitle: "تحريك الكاميرا واليدين بحركة الجهاز",
                                    icon: "gyroscope",
                                    isOn: $store.gyroAimEnabled
                                )
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                .padding(.horizontal, isTablet ? 22 : 14)
                .padding(.vertical, 10)
            }
        }
        .onAppear { nameDraft = store.playerName }
        .onChange(of: store.isDarkMode) { _ in store.save() }
        .onChange(of: store.soundEnabled) { newVal in
            SoundEngine.shared.soundEnabled = newVal
            if newVal { SoundEngine.shared.playUiConfirm() }
            store.save()
        }
        .onChange(of: store.hapticsEnabled) { newVal in
            SoundEngine.shared.hapticsEnabled = newVal
            store.save()
        }
        .onChange(of: store.cameraEnabled) { _ in store.save() }
        .onChange(of: store.gyroAimEnabled) { _ in store.save() }
        .onChange(of: store.lowPowerMode) { _ in store.save() }
        .sheet(isPresented: $store.showGoogleClientSetupSheet) {
            GoogleIosClientSetupSheet(store: store)
                .environment(\.lwPalette, pal)
        }
    }

    private func settingToggleRow(title: String, subtitle: String, icon: String, isOn: Binding<Bool>) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 17, weight: .bold))
                .foregroundColor(isOn.wrappedValue ? pal.alphaBlue : pal.studioMuted)
                .frame(width: 38, height: 38)
                .background(RoundedRectangle(cornerRadius: 10).fill((isOn.wrappedValue ? pal.alphaBlue : pal.studioBorder).opacity(0.18)))

            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(LWFont.alexandria(13, weight: .bold))
                    .foregroundColor(pal.studioInk)
                Text(subtitle)
                    .font(LWFont.cairo(10))
                    .foregroundColor(pal.studioMuted)
                    .lineLimit(1)
            }
            Spacer()
            Toggle("", isOn: isOn)
                .labelsHidden()
                .tint(pal.alphaBlue)
        }
    }
}

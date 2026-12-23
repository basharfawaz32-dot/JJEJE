import SwiftUI
import UIKit

// MARK: - 11) LeaderboardView

struct LeaderboardView: View {
    @ObservedObject var store: GameStore
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.28)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: "قائمة المتصدرين",
                    subtitle: "تصنيفك وترتيب أصدقائك حسب نقاط الخبرة",
                    onBack: { store.screen = .home },
                    trailingText: "م\(store.level) • \(store.totalWins) فوز"
                )

                LWCard(padding: 12) {
                    ScrollView {
                        VStack(spacing: 8) {
                            ForEach(Array(store.leaderboard.enumerated()), id: \.element.id) { idx, entry in
                                HStack(spacing: 10) {
                                    Text("#\(idx + 1)")
                                        .font(LWFont.chakra(15, weight: .black))
                                        .foregroundColor(idx == 0 ? pal.tungstenGold : pal.studioMuted)
                                        .frame(width: 34)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(entry.isLocal ? "\(entry.name) (أنت)" : entry.name)
                                            .font(LWFont.alexandria(13, weight: .bold))
                                            .foregroundColor(pal.studioInk)
                                        Text("المستوى \(entry.level) • \(entry.eliminations) إقصاء")
                                            .font(LWFont.cairo(10))
                                            .foregroundColor(pal.studioMuted)
                                    }
                                    Spacer()
                                    Text("\(entry.xp) XP")
                                        .font(LWFont.chakra(13, weight: .bold))
                                        .foregroundColor(pal.tacticalGreen)
                                }
                                .padding(10)
                                .background(entry.isLocal ? pal.alphaBlue.opacity(0.16) : pal.studioPanel)
                                .clipShape(ChamferedRectShape(cut: 7))
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
        .onAppear { store.syncLocalLeaderboard() }
    }
}

// MARK: - 12) FriendsView

struct FriendsView: View {
    @ObservedObject var store: GameStore
    @State private var codeInput: String = ""
    @State private var nameInput: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.28)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: "الأصدقاء",
                    subtitle: "شارك كودك لإضافة أصدقائك ومقارنة النتائج",
                    onBack: { store.screen = .home },
                    trailingText: "كودك: \(store.myFriendCode)"
                )

                HStack(spacing: 12) {
                    LWCard(accent: pal.tacticalTeal, padding: 14) {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack {
                                Text(store.myFriendCode)
                                    .font(LWFont.mono(18, weight: .bold))
                                    .foregroundColor(pal.tacticalTeal)
                                Spacer()
                                Button {
                                    UIPasteboard.general.string = store.myFriendCode
                                    store.showToast("تم نسخ كود الصداقة!")
                                } label: {
                                    Label("نسخ", systemImage: "doc.on.doc")
                                        .font(LWFont.cairo(11, weight: .bold))
                                        .padding(.horizontal, 10)
                                        .frame(minHeight: 40)
                                        .background(pal.studioPanel)
                                        .clipShape(ChamferedRectShape(cut: 6))
                                }
                            }

                            TextField("كود الصديق (مثال: K9X4LM)", text: $codeInput)
                                .font(LWFont.mono(13))
                                .padding(.horizontal, 10)
                                .frame(minHeight: 46)
                                .background(pal.studioPanel)
                                .clipShape(ChamferedRectShape(cut: 7))

                            TextField("اسم الصديق (اختياري)", text: $nameInput)
                                .font(LWFont.cairo(13))
                                .padding(.horizontal, 10)
                                .frame(minHeight: 46)
                                .background(pal.studioPanel)
                                .clipShape(ChamferedRectShape(cut: 7))

                            LWPrimaryButton(title: "إضافة صديق", icon: "person.badge.plus", color: pal.tacticalTeal, compact: true) {
                                store.addFriend(code: codeInput, name: nameInput)
                                codeInput = ""; nameInput = ""
                            }
                            Spacer(minLength: 0)
                        }
                    }
                    .frame(width: 280)

                    LWCard(padding: 12) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("قائمة أصدقائك (\(store.friends.count))")
                                .font(LWFont.alexandria(14, weight: .heavy))
                                .foregroundColor(pal.studioInk)
                            if store.friends.isEmpty {
                                Spacer()
                                Text("لا يوجد أصدقاء مضافون بعد.")
                                    .font(LWFont.cairo(12))
                                    .foregroundColor(pal.studioMuted)
                                    .frame(maxWidth: .infinity)
                                Spacer()
                            } else {
                                ScrollView {
                                    VStack(spacing: 6) {
                                        ForEach(store.friends) { f in
                                            HStack {
                                                VStack(alignment: .leading, spacing: 2) {
                                                    Text(f.displayName)
                                                        .font(LWFont.alexandria(12, weight: .bold))
                                                        .foregroundColor(pal.studioInk)
                                                    Text("\(f.friendCode) • م\(f.level) • \(f.wins) فوز")
                                                        .font(LWFont.cairo(10))
                                                        .foregroundColor(pal.studioMuted)
                                                }
                                                Spacer()
                                                Button {
                                                    store.removeFriend(f)
                                                } label: {
                                                    Image(systemName: "trash")
                                                        .foregroundColor(pal.broadcastRed)
                                                        .frame(width: 48, height: 48)
                                                }
                                                .accessibilityLabel("حذف الصديق")
                                            }
                                            .padding(.horizontal, 10)
                                            .background(pal.studioPanel)
                                            .clipShape(ChamferedRectShape(cut: 7))
                                        }
                                    }
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }
}

// MARK: - 13) SettingsView (Dual Theme + Controls + Credit)

struct SettingsView: View {
    @ObservedObject var store: GameStore
    @State private var nameDraft: String = ""
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_studio_lobby_bg", opacity: 0.28)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: "الإعدادات",
                    subtitle: "الإصدار 4.0.0 • تطوير: بشار فواز الهذلي",
                    onBack: { store.screen = .home }
                )

                HStack(spacing: 12) {
                    LWCard(padding: 14) {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("ملف اللاعب")
                                .font(LWFont.alexandria(14, weight: .heavy))
                                .foregroundColor(pal.studioInk)

                            HStack(spacing: 8) {
                                TextField("اسم المقاتل", text: $nameDraft)
                                    .font(LWFont.cairo(13))
                                    .padding(.horizontal, 10)
                                    .frame(minHeight: 48)
                                    .background(pal.studioPanel)
                                    .clipShape(ChamferedRectShape(cut: 7))
                                LWSecondaryButton(title: "حفظ", icon: "checkmark", accent: pal.tacticalGreen) {
                                    let trimmed = nameDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                                    if !trimmed.isEmpty {
                                        store.playerName = String(trimmed.prefix(18))
                                        store.save()
                                        store.showToast("تم تحديث الاسم!")
                                    }
                                }
                            }

                            Toggle("الوضع الليلي", isOn: $store.isDarkMode)
                            Toggle("المؤثرات الصوتية", isOn: $store.soundEnabled)
                            Toggle("الاهتزازات اللمسية", isOn: $store.hapticsEnabled)
                            Spacer(minLength: 0)
                        }
                        .font(LWFont.cairo(13, weight: .bold))
                        .foregroundColor(pal.studioInk)
                        .tint(pal.broadcastRed)
                    }

                    LWCard(padding: 14) {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("الكاميرا والأداء")
                                .font(LWFont.alexandria(14, weight: .heavy))
                                .foregroundColor(pal.studioInk)
                            Toggle("كاميرا الواقع المعزز (ARKit)", isOn: $store.cameraEnabled)
                            Toggle("تثبيت السلاح بالجيروسكوب", isOn: $store.gyroAimEnabled)
                            Toggle("وضع توفير الطاقة", isOn: $store.lowPowerMode)

                            Spacer(minLength: 0)

                            LWSecondaryButton(title: "إعادة ضبط التقدم", icon: "trash.fill", accent: pal.broadcastRed) {
                                store.resetProgress()
                            }
                            .frame(maxWidth: .infinity)

                            Text("نبض الليزر — الإصدار 4.0.0\nتصميم وتطوير: بشار فواز الهذلي")
                                .font(LWFont.cairo(10, weight: .semibold))
                                .foregroundColor(pal.studioMuted)
                                .multilineTextAlignment(.center)
                                .frame(maxWidth: .infinity)
                        }
                        .font(LWFont.cairo(13, weight: .bold))
                        .foregroundColor(pal.studioInk)
                        .tint(pal.alphaBlue)
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
        .onAppear { nameDraft = store.playerName }
        .onChange(of: store.isDarkMode) { _ in store.save() }
        .onChange(of: store.soundEnabled) { _ in SoundEngine.shared.soundEnabled = store.soundEnabled; store.save() }
        .onChange(of: store.hapticsEnabled) { _ in SoundEngine.shared.hapticsEnabled = store.hapticsEnabled; store.save() }
        .onChange(of: store.cameraEnabled) { _ in store.save() }
        .onChange(of: store.gyroAimEnabled) { _ in store.save() }
        .onChange(of: store.lowPowerMode) { _ in store.save() }
    }
}

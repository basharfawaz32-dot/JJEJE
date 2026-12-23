import SwiftUI

// MARK: - 7) LoadoutView (23 Blasters + Bundled Artwork + "أسلحتي" Filter)

struct LoadoutView: View {
    @ObservedObject var store: GameStore
    @State private var ownedOnly: Bool = false
    @State private var selectedCategory: WeaponCategory? = nil
    @Environment(\.lwPalette) private var pal

    private var filtered: [BlasterItem] {
        LightWarsCatalog.blasters.filter { item in
            let matchOwned = !ownedOnly || store.unlockedBlasterIds.contains(item.id)
            let matchCat = selectedCategory == nil || item.category == selectedCategory
            return matchOwned && matchCat
        }
    }

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_armory_studio_bg", opacity: 0.30)

            VStack(spacing: 8) {
                LWTopHeader(
                    title: "ترسانة الأسلحة",
                    subtitle: "23 سلاحاً رسمياً بصورها الكاملة",
                    onBack: { store.screen = .home },
                    trailingText: "\(store.unlockedBlasterIds.count)/23 مفتوح"
                )

                // Filters including "أسلحتي"
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        filterChip(title: "الكل", active: !ownedOnly && selectedCategory == nil) {
                            ownedOnly = false; selectedCategory = nil
                        }
                        filterChip(title: "أسلحتي", active: ownedOnly) {
                            ownedOnly.toggle()
                        }
                        ForEach(WeaponCategory.allCases) { cat in
                            filterChip(title: cat.labelAr, active: selectedCategory == cat) {
                                selectedCategory = (selectedCategory == cat) ? nil : cat
                            }
                        }
                    }
                }

                HStack(spacing: 12) {
                    // Grid
                    ScrollView {
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                            ForEach(filtered) { item in
                                let unlocked = store.unlockedBlasterIds.contains(item.id)
                                let selected = store.selectedBlasterId == item.id
                                Button {
                                    store.selectBlaster(item.id)
                                } label: {
                                    VStack(alignment: .leading, spacing: 4) {
                                        ZStack(alignment: .topTrailing) {
                                            Image(item.imageName)
                                                .resizable()
                                                .scaledToFill()
                                                .frame(height: 70)
                                                .frame(maxWidth: .infinity)
                                                .clipped()
                                                .opacity(unlocked ? 1 : 0.45)
                                                .clipShape(RoundedRectangle(cornerRadius: 6))

                                            if !unlocked {
                                                Image(systemName: "lock.fill")
                                                    .font(.system(size: 11))
                                                    .foregroundColor(.white)
                                                    .padding(4)
                                                    .background(Color.black.opacity(0.65))
                                                    .clipShape(Circle())
                                                    .padding(4)
                                            }
                                        }
                                        HStack {
                                            Text(item.nameAr)
                                                .font(LWFont.alexandria(11, weight: .bold))
                                                .foregroundColor(pal.studioInk)
                                                .lineLimit(1)
                                            Spacer()
                                            Circle().fill(item.rarity.color).frame(width: 8, height: 8)
                                        }
                                    }
                                    .padding(6)
                                    .background(ChamferedRectShape(cut: 8).fill(selected ? pal.broadcastRed.opacity(0.16) : pal.studioSurface.opacity(0.95)))
                                    .overlay(ChamferedRectShape(cut: 8).stroke(selected ? pal.broadcastRed : pal.studioBorder, lineWidth: selected ? 2 : 1))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)

                    // Detail Card
                    LWCard(accent: store.selectedBlaster.rarity.color, padding: 12) {
                        let w = store.selectedBlaster
                        VStack(alignment: .leading, spacing: 8) {
                            Image(w.imageName)
                                .resizable()
                                .scaledToFill()
                                .frame(height: 110)
                                .frame(maxWidth: .infinity)
                                .clipped()
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            Text(w.nameAr)
                                .font(LWFont.alexandria(17, weight: .heavy))
                                .foregroundColor(pal.studioInk)
                            Text(w.featureAr)
                                .font(LWFont.cairo(11))
                                .foregroundColor(pal.studioMuted)
                            LWStatBar(label: "الضرر", valueText: "\(w.damage)", progress: Double(w.damage) / 190.0, color: pal.broadcastRed)
                            LWStatBar(label: "معدل الإطلاق", valueText: "\(w.rpm) RPM", progress: Double(w.rpm) / 920.0, color: pal.alphaBlue)
                            LWStatBar(label: "المخزن", valueText: "\(w.magazineSize)", progress: Double(w.magazineSize) / 50.0, color: pal.tungstenGold)
                            Spacer(minLength: 0)
                            LWPrimaryButton(title: "تعديل في الورشة", icon: "wrench.and.screwdriver.fill", color: pal.alphaBlue, compact: true) {
                                store.screen = .gunsmith
                            }
                        }
                    }
                    .frame(width: 240)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }

    private func filterChip(title: String, active: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(LWFont.alexandria(11, weight: .bold))
                .foregroundColor(active ? .white : pal.studioInk)
                .padding(.horizontal, 12)
                .frame(minHeight: 40)
                .background(ChamferedRectShape(cut: 6).fill(active ? pal.broadcastRed : pal.studioSurface))
                .overlay(ChamferedRectShape(cut: 6).stroke(active ? pal.broadcastRed : pal.studioBorder, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - 8) GunsmithView (9 Attachment Slots + Live 3D Turntable)

struct GunsmithView: View {
    @ObservedObject var store: GameStore
    @State private var activeSlot: AttachmentSlot = .optic
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_gunsmith_bg", opacity: 0.34)

            VStack(spacing: 8) {
                LWTopHeader(
                    title: "ورشة تعديل السلاح",
                    subtitle: "\(store.selectedBlaster.nameAr) • 9 خانات تخصيص مباشرة",
                    onBack: { store.screen = .home }
                )

                // Slot selector strip
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(AttachmentSlot.allCases) { slot in
                            let selected = activeSlot == slot
                            Button { activeSlot = slot } label: {
                                Text(slot.shortAr)
                                    .font(LWFont.alexandria(11, weight: .bold))
                                    .foregroundColor(selected ? .white : pal.studioInk)
                                    .padding(.horizontal, 12)
                                    .frame(minHeight: 40)
                                    .background(ChamferedRectShape(cut: 6).fill(selected ? pal.alphaBlue : pal.studioSurface))
                                    .overlay(ChamferedRectShape(cut: 6).stroke(selected ? pal.alphaBlue : pal.studioBorder, lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                HStack(spacing: 12) {
                    // Live 3D Preview
                    LWCard(accent: pal.alphaBlue, padding: 8) {
                        VStack {
                            GunsmithPreviewView(blaster: store.selectedBlaster, customization: store.customization, autoSpin: true)
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                            HStack(spacing: 10) {
                                LWStatBar(label: "ضرر", valueText: "\(store.selectedBlaster.damage)", progress: Double(store.selectedBlaster.damage) / 190.0, color: pal.broadcastRed)
                                LWStatBar(label: "سرعة", valueText: "\(store.selectedBlaster.rpm)", progress: Double(store.selectedBlaster.rpm) / 1000.0, color: pal.alphaBlue)
                                LWStatBar(label: "مخزن", valueText: "\(store.selectedBlaster.magazineSize)", progress: Double(store.selectedBlaster.magazineSize) / 55.0, color: pal.tungstenGold)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity)

                    // Items list for selected slot
                    ScrollView {
                        VStack(spacing: 7) {
                            ForEach(GunsmithCatalog.items(for: activeSlot)) { item in
                                let unlocked = GunsmithCatalog.isUnlocked(item, unlockedCosmetics: store.unlockedCosmetics, level: store.level)
                                let equipped = store.customization.id(for: activeSlot) == item.id
                                Button {
                                    store.equipAttachment(item)
                                } label: {
                                    HStack(spacing: 8) {
                                        RoundedRectangle(cornerRadius: 4)
                                            .fill(item.color)
                                            .frame(width: 24, height: 24)
                                            .overlay(RoundedRectangle(cornerRadius: 4).stroke(item.accent, lineWidth: 1.5))
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(item.nameAr)
                                                .font(LWFont.alexandria(12, weight: .bold))
                                                .foregroundColor(pal.studioInk)
                                            Text(item.statSummaryAr)
                                                .font(LWFont.cairo(10))
                                                .foregroundColor(pal.studioMuted)
                                                .lineLimit(1)
                                        }
                                        Spacer()
                                        if equipped {
                                            Image(systemName: "checkmark.circle.fill").foregroundColor(pal.tacticalGreen)
                                        } else if !unlocked {
                                            Text("م\(item.requiredLevel)")
                                                .font(LWFont.chakra(10, weight: .bold))
                                                .foregroundColor(pal.tungstenGold)
                                        }
                                    }
                                    .padding(10)
                                    .frame(minHeight: 50)
                                    .background(ChamferedRectShape(cut: 7).fill(equipped ? pal.alphaBlue.opacity(0.18) : pal.studioSurface))
                                    .overlay(ChamferedRectShape(cut: 7).stroke(equipped ? pal.alphaBlue : pal.studioBorder, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .frame(width: 280)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }
}

// MARK: - 9) SeasonPassView (12 Free Tiers)

struct SeasonPassView: View {
    @ObservedObject var store: GameStore
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_season_pass_bg", opacity: 0.36)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: SeasonPassCatalog.titleAr,
                    subtitle: SeasonPassCatalog.subtitleAr,
                    onBack: { store.screen = .home },
                    trailingText: "المستوى \(store.level)"
                )

                LWStatBar(
                    label: "تقدمك في الموسم",
                    valueText: "\(store.claimedSeasonTiers.count) / 12 مستلم",
                    progress: Double(store.claimedSeasonTiers.count) / 12.0,
                    color: pal.tungstenGold
                )

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 10) {
                        ForEach(SeasonPassCatalog.tiers) { tier in
                            let reached = store.level >= tier.requiredLevel
                            let claimed = store.claimedSeasonTiers.contains(tier.tier)
                            LWCard(accent: reached ? tier.rarity.color : pal.studioBorder, padding: 12) {
                                VStack(alignment: .leading, spacing: 8) {
                                    HStack {
                                        Text("المستوى \(tier.tier)")
                                            .font(LWFont.chakra(12, weight: .bold))
                                            .foregroundColor(tier.rarity.color)
                                        Spacer()
                                        Text(tier.rarity.labelAr)
                                            .font(LWFont.cairo(9, weight: .bold))
                                            .foregroundColor(.white)
                                            .padding(.horizontal, 7)
                                            .padding(.vertical, 2)
                                            .background(tier.rarity.color)
                                            .clipShape(Capsule())
                                    }
                                    Text(tier.titleAr)
                                        .font(LWFont.alexandria(13, weight: .heavy))
                                        .foregroundColor(pal.studioInk)
                                        .lineLimit(2)
                                    Text(tier.subtitleAr)
                                        .font(LWFont.cairo(10))
                                        .foregroundColor(pal.studioMuted)
                                        .lineLimit(2)
                                    Spacer(minLength: 0)
                                    if claimed {
                                        Label("تم الاستلام", systemImage: "checkmark.seal.fill")
                                            .font(LWFont.cairo(11, weight: .bold))
                                            .foregroundColor(pal.tacticalGreen)
                                    } else if reached {
                                        LWPrimaryButton(title: "استلام", icon: "gift.fill", color: tier.rarity.color, compact: true) {
                                            store.claimSeasonTier(tier)
                                        }
                                    } else {
                                        Text("يتطلب المستوى \(tier.requiredLevel)")
                                            .font(LWFont.cairo(10, weight: .bold))
                                            .foregroundColor(pal.studioMuted)
                                    }
                                }
                                .frame(width: 175, height: 180)
                            }
                        }
                    }
                    .padding(.vertical, 4)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }
}

// MARK: - 10) CratesView (Daily Box + Vault Crates)

struct CratesView: View {
    @ObservedObject var store: GameStore
    @Environment(\.lwPalette) private var pal

    var body: some View {
        ZStack {
            LWStudioBackdrop(imageName: "img_broadcast_vault_bg", opacity: 0.38)

            VStack(spacing: 10) {
                LWTopHeader(
                    title: "خزنة الصناديق",
                    subtitle: "افتح الصناديق لترقية ترسانة الأسلحة والعملات",
                    onBack: { store.screen = .home },
                    trailingText: "\(store.lBucks) L-Bucks"
                )

                HStack(spacing: 14) {
                    // Main crate opening hero
                    LWCard(accent: pal.tungstenGold, padding: 14) {
                        VStack(spacing: 10) {
                            Image("img_loot_crate")
                                .resizable()
                                .scaledToFill()
                                .frame(height: 120)
                                .frame(maxWidth: .infinity)
                                .clipped()
                                .clipShape(RoundedRectangle(cornerRadius: 10))

                            Text("لديك \(store.pendingLootBoxes.count) صندوق جاهز للفتح")
                                .font(LWFont.alexandria(14, weight: .heavy))
                                .foregroundColor(pal.studioInk)

                            LWPrimaryButton(
                                title: store.pendingLootBoxes.isEmpty ? "لا توجد صناديق" : "افتح صندوقاً الآن",
                                icon: "shippingbox.fill",
                                color: store.pendingLootBoxes.isEmpty ? pal.studioMuted : pal.tungstenGold,
                                foreground: .black,
                                compact: true
                            ) {
                                store.openNextBox()
                            }

                            if store.dailyLoginAvailable {
                                LWSecondaryButton(title: "استلام الصندوق اليومي (+100 L-Bucks)", icon: "gift.fill", accent: pal.tacticalGreen) {
                                    store.claimDailyBox()
                                }
                                .frame(maxWidth: .infinity)
                            }
                        }
                    }
                    .frame(maxWidth: 320)

                    // Queue & Reward Card
                    VStack(spacing: 10) {
                        if let reward = store.lastLootReward {
                            LWCard(accent: reward.rarity.color, padding: 14) {
                                VStack(alignment: .leading, spacing: 6) {
                                    Text("آخر مكافأة (\(reward.rarity.labelAr))")
                                        .font(LWFont.cairo(11, weight: .bold))
                                        .foregroundColor(reward.rarity.color)
                                    Text(reward.titleAr)
                                        .font(LWFont.alexandria(17, weight: .heavy))
                                        .foregroundColor(pal.studioInk)
                                    Text(reward.subtitleAr)
                                        .font(LWFont.cairo(12))
                                        .foregroundColor(pal.studioMuted)
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }

                        LWCard(padding: 12) {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("الصناديق المتاحة")
                                    .font(LWFont.alexandria(13, weight: .heavy))
                                    .foregroundColor(pal.studioInk)
                                if store.pendingLootBoxes.isEmpty {
                                    Text("العب مباريات Wi-Fi أو تقدّم في تذكرة الموسم للحصول على صناديق جديدة.")
                                        .font(LWFont.cairo(11))
                                        .foregroundColor(pal.studioMuted)
                                } else {
                                    ScrollView(.horizontal, showsIndicators: false) {
                                        HStack(spacing: 8) {
                                            ForEach(Array(store.pendingLootBoxes.enumerated()), id: \.offset) { _, r in
                                                Button { store.openNextBox(preferredRarity: r) } label: {
                                                    VStack(spacing: 4) {
                                                        Image(systemName: "shippingbox.fill")
                                                            .font(.system(size: 22))
                                                            .foregroundColor(r.color)
                                                        Text(r.labelAr)
                                                            .font(LWFont.cairo(10, weight: .bold))
                                                            .foregroundColor(pal.studioInk)
                                                    }
                                                    .frame(width: 72, height: 68)
                                                    .background(pal.studioPanel)
                                                    .clipShape(ChamferedRectShape(cut: 7))
                                                    .overlay(ChamferedRectShape(cut: 7).stroke(r.color, lineWidth: 1.5))
                                                }
                                                .buttonStyle(.plain)
                                            }
                                        }
                                    }
                                }
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        Spacer(minLength: 0)
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 10)
        }
    }
}

import SwiftUI

// MARK: - 7) LoadoutView (Exact Match to Android LoadoutScreen.kt)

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
        let equipped = store.selectedBlaster
        let reloadSec = String(format: "%.1f", Double(equipped.reloadMs) / 1000.0)

        TacticalMenuFrame(currentScreen: .loadout, store: store, backdropImage: "img_armory_studio_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: "الترسانة (\(store.unlockedBlasterIds.count)/\(LightWarsCatalog.blasters.count))",
                    onBack: { store.screen = .home },
                    trailingText: "\(store.pendingLootBoxes.count)"
                )

                HStack(spacing: isTablet ? 18 : 12) {
                    // Right Column (RTL): Equipped Hero Blaster + Gunsmith Button + Tactical Gadgets
                    ScrollView(showsIndicators: false) {
                        VStack(spacing: 8) {
                            LWCard(accent: pal.studioInk, background: pal.studioWeaponPad, padding: isTablet ? 14 : 10) {
                                VStack(alignment: .leading, spacing: 6) {
                                    HStack(alignment: .top) {
                                        VStack(alignment: .leading, spacing: 1) {
                                            Text("السلاح المجهّز • \(equipped.category.labelAr)")
                                                .font(LWFont.cairo(10, weight: .bold))
                                                .foregroundColor(Color(hex: 0x4A505C))
                                            Text(equipped.nameAr)
                                                .font(LWFont.alexandria(isTablet ? 22 : 18, weight: .black))
                                                .foregroundColor(LWPalette.hudInk)
                                                .lineLimit(1)
                                        }
                                        Spacer()
                                        BroadcastTagPill(
                                            text: equipped.rarity.labelAr,
                                            backgroundColor: equipped.rarity.color,
                                            contentColor: LWPalette.broadcastWhite
                                        )
                                    }

                                    Image(equipped.imageName)
                                        .resizable()
                                        .scaledToFit()
                                        .frame(maxWidth: .infinity)
                                        .frame(height: isTablet ? 124 : 74)

                                    Text("\(equipped.fireMode.labelAr) • \(equipped.featureAr)")
                                        .font(LWFont.cairo(10, weight: .bold))
                                        .foregroundColor(Color(hex: 0x4A505C))
                                        .lineLimit(1)
                                        .minimumScaleFactor(0.82)

                                    HStack(spacing: 5) {
                                        TacticalStatBadge(label: "الضرر", value: "\(equipped.damage)", accent: pal.broadcastRed)
                                        TacticalStatBadge(label: "المعدل", value: "\(equipped.rpm)", accent: pal.alphaBlue)
                                        TacticalStatBadge(label: "المخزن", value: "\(equipped.magazineSize)", accent: pal.tungstenGold)
                                        TacticalStatBadge(label: "التلقيم", value: "\(reloadSec)ث", accent: pal.tacticalGreen)
                                    }
                                }
                            }

                            LWPrimaryButton(
                                title: "ورشة تعديل السلاح",
                                icon: "wrench.and.screwdriver.fill",
                                color: pal.tungstenGold,
                                compact: true
                            ) {
                                store.screen = .gunsmith
                            }

                            HStack {
                                TacticalSectionHeader(title: "الأجهزة التكتيكية", accent: pal.alphaBlue)
                                Spacer()
                            }

                            tacticalEquipCard(type: .flashBang, charges: store.flashCharges, isOn: $store.equipFlashBang)
                            tacticalEquipCard(type: .cooldown, charges: store.cooldownCharges, isOn: $store.equipCooldownDevice)
                        }
                        .padding(.bottom, 8)
                    }
                    .frame(width: isTablet ? 350 : 270)

                    // Left Column (RTL): Slanted Filter Chips + 23-Blaster Grid
                    VStack(spacing: 8) {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                filterChip(title: "الكل (\(LightWarsCatalog.blasters.count))", active: !ownedOnly && selectedCategory == nil) {
                                    ownedOnly = false; selectedCategory = nil
                                }
                                filterChip(title: "أسلحتي (\(store.unlockedBlasterIds.count))", active: ownedOnly) {
                                    ownedOnly.toggle()
                                }
                                ForEach(WeaponCategory.allCases) { cat in
                                    let count = ownedOnly
                                        ? LightWarsCatalog.blasters.filter { $0.category == cat && store.unlockedBlasterIds.contains($0.id) }.count
                                        : LightWarsCatalog.blasters.filter { $0.category == cat }.count
                                    filterChip(title: "\(cat.labelAr) (\(count))", active: selectedCategory == cat) {
                                        selectedCategory = (selectedCategory == cat) ? nil : cat
                                    }
                                }
                            }
                        }

                        if filtered.isEmpty {
                            LWCard(padding: 24) {
                                Text("لا تملك أسلحة في هذه الفئة بعد — افتح الصناديق أو تقدّم في تذكرة الموسم!")
                                    .font(LWFont.cairo(13, weight: .bold))
                                    .foregroundColor(pal.studioMuted)
                                    .multilineTextAlignment(.center)
                                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                            }
                        } else {
                            ScrollView {
                                LazyVGrid(
                                    columns: [GridItem(.adaptive(minimum: isTablet ? 195 : 162), spacing: 10)],
                                    spacing: 10
                                ) {
                                    ForEach(filtered) { item in
                                        blasterTierCard(item, isTablet: isTablet)
                                    }
                                }
                                .padding(.bottom, 8)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .padding(.horizontal, isTablet ? 22 : 14)
                .padding(.vertical, 8)
            }
        }
        .onChange(of: store.equipFlashBang) { _ in
            SoundEngine.shared.playUiClick()
            store.save()
        }
        .onChange(of: store.equipCooldownDevice) { _ in
            SoundEngine.shared.playUiClick()
            store.save()
        }
    }

    private func filterChip(title: String, active: Bool, action: @escaping () -> Void) -> some View {
        let shape = SlantedPlateShape(skew: 7)
        return Button {
            SoundEngine.shared.playUiClick()
            action()
        } label: {
            Text(title)
                .font(LWFont.alexandria(11, weight: .black))
                .foregroundColor(active ? LWPalette.broadcastWhite : pal.studioInk)
                .padding(.horizontal, 16)
                .frame(minHeight: 48)
                .background(shape.fill(active ? pal.broadcastRed : pal.studioSurface))
                .overlay(shape.stroke(pal.studioInk, lineWidth: 1.4))
        }
        .buttonStyle(.plain)
    }

    private func tacticalEquipCard(type: PowerUpType, charges: Int, isOn: Binding<Bool>) -> some View {
        LWCard(accent: isOn.wrappedValue ? pal.studioInk : pal.studioBorder, padding: 10) {
            HStack(spacing: 10) {
                Image(systemName: "bolt.fill")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(isOn.wrappedValue ? LWPalette.broadcastWhite : pal.studioInk)
                    .frame(width: 34, height: 34)
                    .background(ChamferedRectShape(cut: 6).fill(isOn.wrappedValue ? pal.broadcastRed : pal.studioPanel))

                VStack(alignment: .leading, spacing: 1) {
                    Text(type.labelAr)
                        .font(LWFont.alexandria(12, weight: .black))
                        .foregroundColor(pal.studioInk)
                        .lineLimit(1)
                    Text("الشحنات: \(charges)")
                        .font(LWFont.cairo(10, weight: .bold))
                        .foregroundColor(pal.studioMuted)
                }
                Spacer()
                Toggle("", isOn: isOn)
                    .labelsHidden()
                    .tint(pal.broadcastRed)
            }
        }
    }

    private func blasterTierCard(_ blaster: BlasterItem, isTablet: Bool) -> some View {
        let unlocked = store.unlockedBlasterIds.contains(blaster.id)
        let selected = store.selectedBlasterId == blaster.id
        let extraNote = blaster.pelletCount > 1 ? " • \(blaster.pelletCount) شظايا" : ""

        return Button {
            store.selectBlaster(blaster.id)
        } label: {
            LWCard(accent: selected ? pal.broadcastRed : pal.studioInk, padding: 0) {
                VStack(spacing: 0) {
                    ZStack {
                        pal.studioWeaponPad
                        Image(blaster.imageName)
                            .resizable()
                            .scaledToFit()
                            .padding(6)
                            .opacity(unlocked ? 1.0 : 0.42)

                        VStack {
                            HStack {
                                Spacer()
                                HStack(spacing: 3) {
                                    if selected {
                                        Image(systemName: "checkmark").font(.system(size: 9, weight: .black)).foregroundColor(LWPalette.broadcastWhite)
                                    } else if !unlocked {
                                        Image(systemName: "lock.fill").font(.system(size: 9)).foregroundColor(pal.studioInk)
                                    }
                                    Text(selected ? "مُجهّز" : (unlocked ? "اختيار" : "صندوق"))
                                        .font(LWFont.cairo(9, weight: .black))
                                        .foregroundColor((selected || unlocked) ? LWPalette.broadcastWhite : pal.studioInk)
                                }
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(SlantedPlateShape(skew: 5).fill(selected ? pal.broadcastRed : (unlocked ? LWPalette.hudInk : pal.studioPanel)))
                                .padding(6)
                            }
                            Spacer()
                            Rectangle().fill(blaster.rarity.color).frame(height: 3)
                        }
                    }
                    .frame(height: isTablet ? 110 : 88)

                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(blaster.nameAr)
                                .font(LWFont.alexandria(14, weight: .black))
                                .foregroundColor(pal.studioInk)
                                .lineLimit(1)
                            Spacer()
                            Text(blaster.rarity.labelAr)
                                .font(LWFont.cairo(9, weight: .black))
                                .foregroundColor(blaster.rarity.color)
                        }
                        Text("\(blaster.fireMode.labelAr)\(extraNote) • مخزن \(blaster.magazineSize)")
                            .font(LWFont.cairo(10))
                            .foregroundColor(pal.studioMuted)
                            .lineLimit(1)

                        HStack(spacing: 8) {
                            LWStatBar(label: "ضرر", valueText: "\(blaster.damage)", progress: Double(blaster.damage) / 188.0, color: pal.broadcastRed)
                            LWStatBar(label: "معدل", valueText: "\(blaster.rpm)", progress: Double(blaster.rpm) / 900.0, color: pal.alphaBlue)
                        }
                    }
                    .padding(9)
                }
            }
        }
        .buttonStyle(.plain)
    }
}

// MARK: - 8) GunsmithView (Exact Match to Android GunsmithScreen.kt + Live 3D Turntable)

struct GunsmithView: View {
    @ObservedObject var store: GameStore
    @State private var activeSlot: AttachmentSlot = .optic
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let base = store.baseBlaster
        let effective = store.selectedBlaster
        let finish = store.activeFinish
        let beam = store.activeBeam
        let charm = store.activeCharm
        let tagCard = store.activeTagCard

        TacticalMenuFrame(currentScreen: .gunsmith, store: store, backdropImage: "img_gunsmith_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: "ورشة التعديل • \(base.nameAr)",
                    onBack: { store.screen = .home },
                    trailingText: "\(store.pendingLootBoxes.count)"
                )

                HStack(spacing: isTablet ? 18 : 12) {
                    // Left/Right Preview + Live 3D Turntable + Beam + Tag Card + Base->New Stats
                    LWCard(accent: finish?.accent ?? base.rarity.color, padding: isTablet ? 16 : 11) {
                        ScrollView(showsIndicators: false) {
                            VStack(alignment: .leading, spacing: 9) {
                                HStack {
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(base.nameAr)
                                            .font(LWFont.alexandria(isTablet ? 21 : 17, weight: .black))
                                            .foregroundColor(pal.studioInk)
                                        Text("\(base.category.labelAr) • \(finish?.nameAr ?? "تشطيب المصنع")")
                                            .font(LWFont.cairo(10))
                                            .foregroundColor(pal.studioMuted)
                                    }
                                    Spacer()
                                    if let c = charm, c.id != "charm_none" {
                                        BroadcastTagPill(text: c.nameAr, backgroundColor: LWPalette.hudInk, contentColor: LWPalette.tungstenGoldBright)
                                    }
                                }

                                let stageShape = ChamferedRectShape(cut: 14)
                                ZStack {
                                    stageShape.fill(pal.studioWeaponPad)
                                    GunsmithPreviewView(blaster: effective, customization: store.customization, autoSpin: true)
                                    stageShape.stroke(finish?.accent ?? pal.studioInk, lineWidth: 2)
                                    TacticalCornerTicksOverlay(color: finish?.accent ?? pal.broadcastRed, tickLength: 14, strokeWidth: 2.5)

                                    VStack {
                                        HStack {
                                            if let b = beam {
                                                Text("شعاع: \(b.nameAr)")
                                                    .font(LWFont.cairo(10, weight: .black))
                                                    .foregroundColor(LWPalette.broadcastWhite)
                                                    .padding(.horizontal, 8)
                                                    .padding(.vertical, 2)
                                                    .background(SlantedPlateShape(skew: 4).fill(LWPalette.hudInk.opacity(0.9)))
                                                    .padding(7)
                                            }
                                            Spacer()
                                        }
                                        Spacer()
                                        LinearGradient(
                                            colors: [.clear, effective.bulletColor, .white, effective.bulletColor, .clear],
                                            startPoint: .leading,
                                            endPoint: .trailing
                                        )
                                        .frame(height: 6)
                                    }
                                }
                                .frame(height: isTablet ? 185 : 132)
                                .clipShape(stageShape)

                                // Tag Card Preview
                                if let tc = tagCard {
                                    let cardShape = ChamferedRectShape(cut: 9)
                                    HStack {
                                        Image(systemName: "shield.fill")
                                            .font(.system(size: 16))
                                            .foregroundColor(tc.accent)
                                        VStack(alignment: .leading, spacing: 0) {
                                            Text(store.playerName)
                                                .font(LWFont.alexandria(12, weight: .black))
                                                .foregroundColor(LWPalette.broadcastWhite)
                                            Text("بطاقة: \(tc.nameAr)")
                                                .font(LWFont.cairo(10))
                                                .foregroundColor(tc.accent)
                                        }
                                        Spacer()
                                        Text("LV.\(store.level)")
                                            .font(LWFont.barlow(15, weight: .black))
                                            .foregroundColor(LWPalette.broadcastWhite)
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(cardShape.fill(tc.color))
                                    .overlay(cardShape.stroke(tc.accent, lineWidth: 1.5))
                                }

                                TacticalSectionHeader(title: "مواصفات المعركة الفعلية", accent: pal.broadcastRed)

                                effectiveStatRow(
                                    label: "الضرر",
                                    baseText: "\(base.damage)",
                                    newText: "\(effective.damage)",
                                    improved: effective.damage > base.damage,
                                    progress: Double(effective.damage) / 190.0,
                                    color: pal.broadcastRed
                                )
                                effectiveStatRow(
                                    label: "المخزن",
                                    baseText: "\(base.magazineSize)",
                                    newText: "\(effective.magazineSize)",
                                    improved: effective.magazineSize > base.magazineSize,
                                    progress: Double(effective.magazineSize) / 52.0,
                                    color: pal.alphaBlue
                                )
                                effectiveStatRow(
                                    label: "التلقيم",
                                    baseText: String(format: "%.2fث", Double(base.reloadMs) / 1000.0),
                                    newText: String(format: "%.2fث", Double(effective.reloadMs) / 1000.0),
                                    improved: effective.reloadMs < base.reloadMs,
                                    progress: max(0.12, 1.0 - Double(effective.reloadMs) / 3200.0),
                                    color: pal.tacticalGreen
                                )
                                effectiveStatRow(
                                    label: "معدل الإطلاق",
                                    baseText: "\(base.rpm)",
                                    newText: "\(effective.rpm)",
                                    improved: effective.rpm > base.rpm,
                                    progress: Double(effective.rpm) / 950.0,
                                    color: pal.tungstenGold
                                )

                                LWPrimaryButton(title: "استعادة إعدادات المصنع", icon: "arrow.counterclockwise", color: pal.studioInk, foreground: pal.studioSurface, compact: true) {
                                    store.customization = BlasterCustomization()
                                    store.ammoInMag = store.selectedBlaster.magazineSize
                                    store.save()
                                    store.showToast("تمت استعادة إعدادات المصنع")
                                }
                            }
                        }
                    }
                    .frame(width: isTablet ? 360 : 280)

                    // Slots & Parts Column
                    VStack(alignment: .leading, spacing: 8) {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(AttachmentSlot.allCases) { slot in
                                    let active = activeSlot == slot
                                    let shape = SlantedPlateShape(skew: 6)
                                    Button {
                                        SoundEngine.shared.playUiClick()
                                        activeSlot = slot
                                    } label: {
                                        Text(slot.shortAr)
                                            .font(LWFont.alexandria(12, weight: .black))
                                            .foregroundColor(active ? LWPalette.broadcastWhite : pal.studioInk)
                                            .padding(.horizontal, 14)
                                            .frame(minHeight: 48)
                                            .background(shape.fill(active ? pal.broadcastRed : pal.studioSurface))
                                            .overlay(shape.stroke(active ? pal.studioInk : pal.studioBorder, lineWidth: 1.4))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        Text(activeSlot.labelAr)
                            .font(LWFont.alexandria(14, weight: .black))
                            .foregroundColor(pal.studioInk)

                        ScrollView {
                            VStack(spacing: 8) {
                                ForEach(GunsmithCatalog.items(for: activeSlot)) { item in
                                    let unlocked = GunsmithCatalog.isUnlocked(item, unlockedCosmetics: store.unlockedCosmetics, level: store.level)
                                    let equipped = store.customization.id(for: activeSlot) == item.id
                                    partCard(item: item, unlocked: unlocked, equipped: equipped)
                                }
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .padding(.horizontal, isTablet ? 22 : 14)
                .padding(.vertical, 8)
            }
        }
    }

    private func effectiveStatRow(label: String, baseText: String, newText: String, improved: Bool, progress: Double, color: Color) -> some View {
        LWStatBar(
            label: label,
            valueText: improved ? "\(baseText) → \(newText)" : newText,
            progress: progress,
            color: improved ? pal.tacticalGreen : color
        )
    }

    private func partCard(item: GunsmithItem, unlocked: Bool, equipped: Bool) -> some View {
        let shape = ChamferedRectShape(cut: 10)
        return Button {
            store.equipAttachment(item)
        } label: {
            HStack(spacing: 10) {
                ZStack {
                    Circle()
                        .fill((activeSlot == .finish || activeSlot == .beam || activeSlot == .tagCard) ? item.color : item.rarity.color.opacity(0.22))
                        .frame(width: 32, height: 32)
                    Circle()
                        .stroke(equipped ? LWPalette.tungstenGoldBright : item.accent, lineWidth: 2)
                        .frame(width: 32, height: 32)
                    if !unlocked {
                        Image(systemName: "lock.fill").font(.system(size: 13)).foregroundColor(pal.studioMuted)
                    } else if equipped {
                        Image(systemName: "checkmark").font(.system(size: 14, weight: .black)).foregroundColor(activeSlot == .beam ? LWPalette.hudInk : LWPalette.tungstenGoldBright)
                    }
                }

                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(item.nameAr)
                            .font(LWFont.alexandria(13, weight: .black))
                            .foregroundColor(equipped ? LWPalette.broadcastWhite : pal.studioInk)
                        Text(item.rarity.labelAr)
                            .font(LWFont.cairo(10, weight: .bold))
                            .foregroundColor(item.rarity.color)
                    }
                    Text(item.statSummaryAr)
                        .font(LWFont.cairo(10))
                        .foregroundColor(equipped ? LWPalette.broadcastWhite.opacity(0.78) : pal.studioMuted)
                        .lineLimit(1)
                }
                Spacer()
                Text(equipped ? "مركّب" : (!unlocked ? "مستوى \(item.requiredLevel)" : "تركيب"))
                    .font(LWFont.cairo(10, weight: .black))
                    .foregroundColor(equipped ? LWPalette.hudInk : (!unlocked ? pal.studioInk : LWPalette.broadcastWhite))
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(SlantedPlateShape(skew: 4).fill(equipped ? LWPalette.tungstenGoldBright : (!unlocked ? pal.studioBorder : pal.tacticalGreen)))
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .frame(minHeight: 54)
            .background(shape.fill(equipped ? LWPalette.hudInk : (unlocked ? pal.studioSurface : pal.studioPanel.opacity(0.75))))
            .overlay(shape.stroke(equipped ? LWPalette.tungstenGoldBright : (unlocked ? item.rarity.color.opacity(0.75) : pal.studioBorder), lineWidth: equipped ? 2 : 1.2))
        }
        .buttonStyle(.plain)
    }
}

// MARK: - 9) SeasonPassView (Exact Match to Android SeasonPassScreen.kt)

struct SeasonPassView: View {
    @ObservedObject var store: GameStore
    @Environment(\.lwPalette) private var pal

    var body: some View {
        let claimable = store.claimableSeasonCount
        let maxTier = SeasonPassCatalog.tiers.count

        TacticalMenuFrame(currentScreen: .seasonPass, store: store, backdropImage: "img_season_pass_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: SeasonPassCatalog.titleAr,
                    onBack: { store.screen = .home },
                    trailingText: "\(store.pendingLootBoxes.count)"
                )

                VStack(spacing: isTablet ? 14 : 10) {
                    // Season Header Card
                    LWCard(accent: pal.tungstenGold, padding: isTablet ? 16 : 11) {
                        HStack(spacing: 14) {
                            VStack(spacing: 0) {
                                Text("مستوى")
                                    .font(LWFont.cairo(9, weight: .bold))
                                    .foregroundColor(LWPalette.broadcastWhite.opacity(0.85))
                                Text("\(store.level)")
                                    .font(LWFont.barlow(isTablet ? 26 : 21, weight: .black))
                                    .foregroundColor(LWPalette.broadcastWhite)
                            }
                            .frame(width: isTablet ? 60 : 50, height: isTablet ? 60 : 50)
                            .background(ChamferedRectShape(cut: 11).fill(pal.broadcastRed))

                            VStack(alignment: .leading, spacing: 5) {
                                HStack {
                                    Text(SeasonPassCatalog.subtitleAr)
                                        .font(LWFont.alexandria(isTablet ? 14 : 12, weight: .black))
                                        .foregroundColor(pal.studioInk)
                                    Spacer()
                                    BroadcastTagPill(
                                        text: "خبرة \(store.xp)/\(store.xpForNextLevel)",
                                        backgroundColor: LWPalette.hudInk,
                                        contentColor: LWPalette.tungstenGoldBright
                                    )
                                }
                                GeometryReader { g in
                                    ZStack(alignment: .leading) {
                                        Rectangle().fill(pal.studioPanel)
                                        Rectangle().fill(pal.broadcastRed).frame(width: max(4, g.size.width * store.xpProgress))
                                    }
                                }
                                .frame(height: 7)

                                GeometryReader { g in
                                    ZStack(alignment: .leading) {
                                        Rectangle().fill(pal.studioPanel)
                                        Rectangle().fill(pal.tacticalGreen).frame(width: max(4, g.size.width * Double(store.claimedSeasonTiers.count) / Double(maxTier)))
                                    }
                                }
                                .frame(height: 5)
                            }

                            VStack(spacing: 1) {
                                Text("\(store.claimedSeasonTiers.count)/\(maxTier)")
                                    .font(LWFont.barlow(isTablet ? 24 : 19, weight: .black))
                                    .foregroundColor(pal.studioInk)
                                Text(claimable > 0 ? "\(claimable) جاهزة" : "مكافآت مستلمة")
                                    .font(LWFont.cairo(10, weight: .black))
                                    .foregroundColor(claimable > 0 ? pal.broadcastRed : pal.studioMuted)
                            }
                        }
                    }

                    // Horizontal 12-Tier Track
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: isTablet ? 14 : 10) {
                            ForEach(SeasonPassCatalog.tiers) { tier in
                                seasonTierCard(tier, isTablet: isTablet)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    .frame(maxHeight: .infinity)
                }
                .padding(.horizontal, isTablet ? 22 : 14)
                .padding(.vertical, 10)
            }
        }
    }

    private func seasonTierCard(_ tier: SeasonPassTier, isTablet: Bool) -> some View {
        let claimed = store.claimedSeasonTiers.contains(tier.tier)
        let unlocked = store.level >= tier.requiredLevel
        let activeHighlight = unlocked && !claimed
        let badgeAccent = claimed ? pal.tacticalGreen : (unlocked ? LWPalette.tungstenGoldBright : tier.rarity.color)

        let iconName: String = {
            if claimed { return "checkmark.circle.fill" }
            switch tier.rewardType {
            case .lootBox: return "gift.fill"
            case .xpBoost: return "bolt.fill"
            case .gadgetCharge: return "sparkles"
            case .blasterUnlock: return "shippingbox.fill"
            case .cosmeticItem: return "crown.fill"
            }
        }()

        return LWCard(
            accent: activeHighlight ? LWPalette.tungstenGoldBright : pal.studioBorder,
            background: activeHighlight ? LWPalette.hudInk : pal.studioSurface,
            padding: isTablet ? 14 : 11
        ) {
            VStack(spacing: 10) {
                HStack {
                    Text("#\(tier.tier)")
                        .font(LWFont.barlow(14, weight: .black))
                        .foregroundColor(LWPalette.hudInk)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 2)
                        .background(SlantedPlateShape(skew: 5).fill(badgeAccent))
                    Spacer()
                    Text(tier.rarity.labelAr)
                        .font(LWFont.cairo(10, weight: .black))
                        .foregroundColor(tier.rarity.color)
                }

                Spacer(minLength: 0)

                Image(systemName: iconName)
                    .font(.system(size: isTablet ? 32 : 26, weight: .bold))
                    .foregroundColor(claimed ? pal.tacticalGreen : tier.rarity.color)
                    .frame(width: isTablet ? 68 : 54, height: isTablet ? 68 : 54)
                    .background(ChamferedRectShape(cut: 11).fill(tier.rarity.color.opacity(0.18)))
                    .overlay(ChamferedRectShape(cut: 11).stroke(tier.rarity.color, lineWidth: 1.5))

                Text(tier.titleAr)
                    .font(LWFont.alexandria(isTablet ? 14 : 13, weight: .black))
                    .foregroundColor(activeHighlight ? LWPalette.broadcastWhite : pal.studioInk)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)

                Text(tier.subtitleAr)
                    .font(LWFont.cairo(10))
                    .foregroundColor(activeHighlight ? LWPalette.broadcastWhite.opacity(0.78) : pal.studioMuted)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)

                Spacer(minLength: 0)

                if claimed {
                    Text("تم الاستلام ✓")
                        .font(LWFont.cairo(12, weight: .black))
                        .foregroundColor(pal.tacticalGreen)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(SlantedPlateShape(skew: 6).fill(pal.tacticalGreen.opacity(0.18)))
                        .overlay(SlantedPlateShape(skew: 6).stroke(pal.tacticalGreen, lineWidth: 1))
                } else if unlocked {
                    LWPrimaryButton(title: "استلام المكافأة", icon: "gift.fill", color: LWPalette.tungstenGoldBright, foreground: LWPalette.hudInk, compact: true) {
                        store.claimSeasonTier(tier)
                    }
                } else {
                    HStack(spacing: 5) {
                        Image(systemName: "lock.fill").font(.system(size: 12)).foregroundColor(pal.studioMuted)
                        Text("يتطلب مستوى \(tier.requiredLevel)")
                            .font(LWFont.cairo(11, weight: .bold))
                            .foregroundColor(pal.studioMuted)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(SlantedPlateShape(skew: 6).fill(pal.studioPanel))
                    .overlay(SlantedPlateShape(skew: 6).stroke(pal.studioBorder, lineWidth: 1))
                }
            }
            .frame(width: isTablet ? 200 : 176)
        }
    }
}

// MARK: - 10) CratesView (Exact Match to Android CratesScreen.kt)

struct CratesView: View {
    @ObservedObject var store: GameStore
    @Environment(\.lwPalette) private var pal

    var body: some View {
        TacticalMenuFrame(currentScreen: .lootBoxes, store: store, backdropImage: "img_broadcast_vault_bg") { isTablet in
            VStack(spacing: 0) {
                LWTopHeader(
                    title: "صناديق الإمدادات",
                    onBack: { store.screen = .home },
                    trailingText: "\(store.pendingLootBoxes.count)"
                )

                HStack(spacing: isTablet ? 26 : 16) {
                    // Crate Showcase + Drop Rates
                    VStack(spacing: 12) {
                        let crateShape = ChamferedRectShape(cut: 20)
                        ZStack {
                            crateShape.fill(pal.studioWeaponPad)
                            Image("img_loot_crate")
                                .resizable()
                                .scaledToFill()
                            crateShape.stroke(pal.studioInk, lineWidth: 2)
                            TacticalCornerTicksOverlay(color: pal.tungstenGold, tickLength: 14, strokeWidth: 2.5)
                        }
                        .frame(width: isTablet ? 220 : 152, height: isTablet ? 220 : 152)
                        .clipShape(crateShape)
                        .background(
                            crateShape.fill(LWPalette.hudInk.opacity(0.24)).offset(x: 5, y: 5)
                        )

                        Text("نسب الحصول على الندرة")
                            .font(LWFont.cairo(11, weight: .black))
                            .foregroundColor(pal.studioInk)

                        HStack(spacing: 7) {
                            ForEach(LootRarity.allCases) { r in
                                VStack(spacing: 1) {
                                    Text(r.labelAr)
                                        .font(LWFont.cairo(10, weight: .black))
                                        .foregroundColor(r.color)
                                    Text("\(r.weight)%")
                                        .font(LWFont.barlow(14, weight: .black))
                                        .foregroundColor(pal.studioInk)
                                }
                                .padding(.horizontal, isTablet ? 11 : 8)
                                .padding(.vertical, 5)
                                .background(SlantedPlateShape(skew: 5).fill(pal.studioSurface))
                                .overlay(SlantedPlateShape(skew: 5).stroke(r.color, lineWidth: 1.4))
                            }
                        }
                    }
                    .frame(width: isTablet ? 330 : 250)

                    // Right Side: Reward Reveal Card OR Pending Boxes Queue
                    VStack(spacing: 12) {
                        if let reward = store.lastLootReward {
                            let unlockedWeapon = reward.unlockedBlasterId.map { LightWarsCatalog.blaster(id: $0) }
                            LWCard(accent: pal.studioInk, padding: isTablet ? 22 : 16) {
                                VStack(spacing: 10) {
                                    BroadcastTagPill(
                                        text: "صندوق \(reward.rarity.labelAr)",
                                        backgroundColor: reward.rarity.color,
                                        contentColor: LWPalette.broadcastWhite
                                    )

                                    if let w = unlockedWeapon {
                                        let wShape = ChamferedRectShape(cut: 11)
                                        Image(w.imageName)
                                            .resizable()
                                            .scaledToFit()
                                            .padding(10)
                                            .frame(maxWidth: .infinity)
                                            .frame(height: isTablet ? 140 : 102)
                                            .background(wShape.fill(pal.studioWeaponPad))
                                            .overlay(wShape.stroke(pal.studioInk, lineWidth: 1.5))
                                    } else {
                                        Image(systemName: "star.fill")
                                            .font(.system(size: 42))
                                            .foregroundColor(reward.rarity.color)
                                    }

                                    Text(reward.titleAr)
                                        .font(LWFont.alexandria(isTablet ? 22 : 18, weight: .black))
                                        .foregroundColor(pal.studioInk)
                                        .multilineTextAlignment(.center)

                                    Text(reward.subtitleAr)
                                        .font(LWFont.cairo(12))
                                        .foregroundColor(pal.studioMuted)
                                        .multilineTextAlignment(.center)

                                    LWPrimaryButton(title: "حسناً", icon: "checkmark", color: reward.rarity.color, compact: true) {
                                        store.lastLootReward = nil
                                    }
                                }
                            }
                        } else {
                            LWPrimaryButton(
                                title: store.dailyLoginAvailable ? "استلام صندوق الدخول اليومي" : "تم استلام صندوق اليوم",
                                icon: "gift.fill",
                                color: pal.tacticalGreen,
                                enabled: store.dailyLoginAvailable
                            ) {
                                store.claimDailyBox()
                            }

                            if store.pendingLootBoxes.isEmpty {
                                LWCard(padding: 20) {
                                    VStack(spacing: 8) {
                                        Image(systemName: "shippingbox.fill")
                                            .font(.system(size: 32))
                                            .foregroundColor(pal.studioMuted)
                                        Text("لا توجد صناديق في الانتظار")
                                            .font(LWFont.alexandria(15, weight: .black))
                                            .foregroundColor(pal.studioInk)
                                        Text("ارفع مستواك باللعب أو عد غداً لاستلام صندوق الدخول اليومي وفتح أسلحة جديدة.")
                                            .font(LWFont.cairo(12))
                                            .foregroundColor(pal.studioMuted)
                                            .multilineTextAlignment(.center)
                                    }
                                    .frame(maxWidth: .infinity)
                                }
                            } else {
                                HStack {
                                    TacticalSectionHeader(
                                        title: "الصناديق المتاحة للفتح (\(store.pendingLootBoxes.count))",
                                        accent: pal.tungstenGold
                                    )
                                    Spacer()
                                }
                                ScrollView {
                                    VStack(spacing: 8) {
                                        ForEach(Array(store.pendingLootBoxes.enumerated()), id: \.offset) { _, rarity in
                                            LWPrimaryButton(
                                                title: "فتح صندوق \(rarity.labelAr)",
                                                icon: "shippingbox.fill",
                                                color: rarity.color,
                                                compact: true
                                            ) {
                                                store.openNextBox(preferredRarity: rarity)
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(minLength: 0)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .padding(.horizontal, isTablet ? 24 : 16)
                .padding(.vertical, 12)
            }
        }
    }
}

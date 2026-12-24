import Foundation
import SwiftUI

// MARK: - Navigation (12 App Routes + Auth Gate)

enum GameScreen: String, CaseIterable {
    case home
    case hostLobby
    case joinLobby
    case lanBattle
    case matchResult
    case loadout
    case gunsmith
    case seasonPass
    case lootBoxes
    case leaderboard
    case friends
    case settings
}

// MARK: - Core Enums (Exact Match to Android GameModels.kt)

enum GameMode: String, Codable, CaseIterable, Identifiable {
    case teams2v2 = "TEAMS_2V2"
    case teams = "TEAMS"
    case freeForAll = "FREE_FOR_ALL"

    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .teams2v2: return "فريق ضد فريق (2 ضد 2)"
        case .teams: return "طور الفرق (3 ضد 3)"
        case .freeForAll: return "الطور الحر (حتى 8 لاعبين)"
        }
    }

    var shortAr: String {
        switch self {
        case .teams2v2: return "2 ضد 2"
        case .teams: return "3 ضد 3"
        case .freeForAll: return "حر 8"
        }
    }

    var maxPlayers: Int {
        switch self {
        case .teams2v2: return 4
        case .teams: return 6
        case .freeForAll: return 8
        }
    }

    var isTeamMode: Bool {
        self == .teams || self == .teams2v2
    }
}

enum Team: String, Codable, CaseIterable {
    case alpha = "ALPHA"
    case bravo = "BRAVO"
    case none = "NONE"

    var labelAr: String {
        switch self {
        case .alpha: return "ألفا"
        case .bravo: return "برافو"
        case .none: return "مستقل"
        }
    }

    var color: Color {
        switch self {
        case .alpha: return Color(hex: 0x0088FF)
        case .bravo: return Color(hex: 0xD31F3C)
        case .none: return Color(hex: 0xF5B700)
        }
    }
}

enum LootRarity: String, Codable, CaseIterable, Identifiable {
    case common = "COMMON"
    case rare = "RARE"
    case epic = "EPIC"
    case legendary = "LEGENDARY"

    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .common: return "عادي"
        case .rare: return "نادر"
        case .epic: return "ملحمي"
        case .legendary: return "أسطوري"
        }
    }

    var color: Color {
        switch self {
        case .common: return Color(hex: 0x9BB0D4)
        case .rare: return Color(hex: 0x00AEEF)
        case .epic: return Color(hex: 0x9D4EDD)
        case .legendary: return Color(hex: 0xF5B700)
        }
    }

    var weight: Int {
        switch self {
        case .common: return 48
        case .rare: return 30
        case .epic: return 15
        case .legendary: return 7
        }
    }
}

enum WeaponCategory: String, Codable, CaseIterable, Identifiable {
    case pistol, smg, rifle, shotgun, heavy
    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .pistol: return "مسدسات"
        case .smg: return "رشاشات خفيفة"
        case .rifle: return "بنادق وقناصات"
        case .shotgun: return "شوتقن"
        case .heavy: return "أسلحة ثقيلة"
        }
    }
}

enum FireMode: String, Codable {
    case semi, burst, auto, shotgun, rocket

    var labelAr: String {
        switch self {
        case .semi: return "نصف آلي"
        case .burst: return "دفعات ثلاثية"
        case .auto: return "آلي كامل"
        case .shotgun: return "شوتقن"
        case .rocket: return "صواريخ"
        }
    }
}

enum BlasterSoundType: String, Codable {
    case pistol, smg, rifle, shotgun, sniper, heavy, rocket
}

enum PowerUpType: String, Codable, CaseIterable, Identifiable {
    case flashBang = "FLASH_BANG"
    case cooldown = "COOLDOWN"

    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .flashBang: return "قنبلة صاعقة"
        case .cooldown: return "مبرد السلاح"
        }
    }

    var shortAr: String {
        switch self {
        case .flashBang: return "صاعقة"
        case .cooldown: return "مبرد"
        }
    }

    var descAr: String {
        switch self {
        case .flashBang: return "تعمي شاشات الخصوم داخل الغرفة مؤقتاً"
        case .cooldown: return "يبرد السلاح ويعيد تعبئة المخزن فوراً"
        }
    }

    var defaultCharges: Int { 2 }
    var cooldownSec: Double { self == .flashBang ? 6.5 : 4.5 }
    var color: Color { self == .flashBang ? .white : Color(hex: 0x00D4FF) }
}

// MARK: - Weapons (23 Blasters Matching Android LightWarsCatalog)

struct BlasterItem: Identifiable, Hashable {
    let id: String
    let nameAr: String
    let category: WeaponCategory
    let rarity: LootRarity
    let damage: Int
    let rpm: Int
    let magazineSize: Int
    let reloadMs: Int
    let fireMode: FireMode
    let heatPerShot: Float
    let coolRatePerSec: Float
    let soundType: BlasterSoundType
    let bulletHex: UInt64
    let pelletCount: Int
    let spreadNorm: Float
    let recoilKick: Float
    let featureAr: String

    var imageName: String { "blaster_\(id)" }
    var fireRateSec: Double { max(0.055, 60.0 / Double(max(1, rpm))) }
    var bulletColor: Color { Color(hex: bulletHex) }
    var bulletArgB: Int64 { Int64(bitPattern: 0xFF000000 | bulletHex) }
}

enum LightWarsCatalog {
    static let starterIds: Set<String> = ["viper", "onyx"]

    static let blasters: [BlasterItem] = [
        // المسدسات (5)
        BlasterItem(id: "viper", nameAr: "فايبر", category: .pistol, rarity: .common, damage: 25, rpm: 306, magazineSize: 17, reloadMs: 1350, fireMode: .semi, heatPerShot: 0.06, coolRatePerSec: 0.34, soundType: .pistol, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.008, recoilKick: 0.55, featureAr: "سلاح بداية متوازن بمخزن 17 طلقة"),
        BlasterItem(id: "onyx", nameAr: "أونيكس", category: .pistol, rarity: .common, damage: 43, rpm: 170, magazineSize: 8, reloadMs: 1450, fireMode: .semi, heatPerShot: 0.11, coolRatePerSec: 0.30, soundType: .pistol, bulletHex: 0xFFB703, pelletCount: 1, spreadNorm: 0.008, recoilKick: 0.85, featureAr: "سلاح بداية بضرر عالٍ للطلقات الدقيقة"),
        BlasterItem(id: "piranha", nameAr: "بيرانا", category: .pistol, rarity: .common, damage: 9, rpm: 870, magazineSize: 30, reloadMs: 1600, fireMode: .auto, heatPerShot: 0.036, coolRatePerSec: 0.36, soundType: .smg, bulletHex: 0xFFC857, pelletCount: 1, spreadNorm: 0.022, recoilKick: 0.35, featureAr: "مسدس آلي سريع جداً للمسافات القريبة"),
        BlasterItem(id: "volt", nameAr: "فولت", category: .pistol, rarity: .epic, damage: 58, rpm: 144, magazineSize: 6, reloadMs: 1750, fireMode: .semi, heatPerShot: 0.15, coolRatePerSec: 0.28, soundType: .sniper, bulletHex: 0xFF9F1C, pelletCount: 1, spreadNorm: 0.008, recoilKick: 1.0, featureAr: "مسدس ثقيل بـ 6 طلقات قاتلة"),
        BlasterItem(id: "condor", nameAr: "كوندور", category: .pistol, rarity: .legendary, damage: 57, rpm: 131, magazineSize: 7, reloadMs: 1800, fireMode: .semi, heatPerShot: 0.145, coolRatePerSec: 0.28, soundType: .heavy, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.008, recoilKick: 1.1, featureAr: "ماغنوم أسطوري بقوة ارتداد وضربة هائلة"),
        // الرشاشات الخفيفة (4)
        BlasterItem(id: "hornet", nameAr: "هورنت", category: .smg, rarity: .common, damage: 11, rpm: 698, magazineSize: 30, reloadMs: 1700, fireMode: .auto, heatPerShot: 0.042, coolRatePerSec: 0.34, soundType: .smg, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.018, recoilKick: 0.38, featureAr: "رشاش خفيف سريع الحركة والتوجيه"),
        BlasterItem(id: "mongoose", nameAr: "مانغوس", category: .smg, rarity: .rare, damage: 12, rpm: 625, magazineSize: 30, reloadMs: 1650, fireMode: .auto, heatPerShot: 0.045, coolRatePerSec: 0.35, soundType: .smg, bulletHex: 0xFFCA3A, pelletCount: 1, spreadNorm: 0.014, recoilKick: 0.42, featureAr: "رشاش تكتيكي بثبات ممتاز"),
        BlasterItem(id: "locust", nameAr: "لوكست", category: .smg, rarity: .rare, damage: 10, rpm: 750, magazineSize: 40, reloadMs: 1850, fireMode: .auto, heatPerShot: 0.036, coolRatePerSec: 0.35, soundType: .smg, bulletHex: 0xFFC857, pelletCount: 1, spreadNorm: 0.020, recoilKick: 0.34, featureAr: "مخزن ضخم 40 طلقة لإمطار الخصوم"),
        BlasterItem(id: "mantis", nameAr: "مانتيس", category: .smg, rarity: .epic, damage: 9, rpm: 896, magazineSize: 32, reloadMs: 1550, fireMode: .auto, heatPerShot: 0.034, coolRatePerSec: 0.38, soundType: .smg, bulletHex: 0xFFE066, pelletCount: 1, spreadNorm: 0.017, recoilKick: 0.32, featureAr: "أعلى سرعة إطلاق في فئة الرشاشات"),
        // البنادق والقناصات (9)
        BlasterItem(id: "gepard", nameAr: "غيبارد", category: .rifle, rarity: .common, damage: 13, rpm: 588, magazineSize: 30, reloadMs: 1900, fireMode: .auto, heatPerShot: 0.050, coolRatePerSec: 0.30, soundType: .rifle, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.012, recoilKick: 0.52, featureAr: "بندقية هجومية متوازنة لجميع المسافات"),
        BlasterItem(id: "stingray", nameAr: "ستينغراي", category: .rifle, rarity: .rare, damage: 14, rpm: 545, magazineSize: 30, reloadMs: 1850, fireMode: .auto, heatPerShot: 0.052, coolRatePerSec: 0.31, soundType: .rifle, bulletHex: 0xFFC857, pelletCount: 1, spreadNorm: 0.011, recoilKick: 0.50, featureAr: "بندقية حديثة بدقة عالية وارتداد منخفض"),
        BlasterItem(id: "rattler", nameAr: "راتلر", category: .rifle, rarity: .rare, damage: 19, rpm: 480, magazineSize: 21, reloadMs: 1800, fireMode: .burst, heatPerShot: 0.048, coolRatePerSec: 0.33, soundType: .rifle, bulletHex: 0xFFB703, pelletCount: 1, spreadNorm: 0.008, recoilKick: 0.56, featureAr: "بندقية دفعات ثلاثية (3 طلقات بالضغطة)"),
        BlasterItem(id: "kodiak", nameAr: "كودياك", category: .rifle, rarity: .rare, damage: 17, rpm: 451, magazineSize: 24, reloadMs: 1950, fireMode: .auto, heatPerShot: 0.060, coolRatePerSec: 0.29, soundType: .rifle, bulletHex: 0xFFCA3A, pelletCount: 1, spreadNorm: 0.010, recoilKick: 0.62, featureAr: "بندقية قتالية متينة بضرر مركز"),
        BlasterItem(id: "osprey", nameAr: "أوسبري", category: .rifle, rarity: .epic, damage: 15, rpm: 522, magazineSize: 27, reloadMs: 1850, fireMode: .auto, heatPerShot: 0.049, coolRatePerSec: 0.32, soundType: .rifle, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.008, recoilKick: 0.44, featureAr: "بندقية كاتمة بدقة عالية وثبات"),
        BlasterItem(id: "bison", nameAr: "بايسون", category: .rifle, rarity: .epic, damage: 21, rpm: 368, magazineSize: 20, reloadMs: 2000, fireMode: .auto, heatPerShot: 0.072, coolRatePerSec: 0.28, soundType: .rifle, bulletHex: 0xFF9F1C, pelletCount: 1, spreadNorm: 0.009, recoilKick: 0.72, featureAr: "بندقية معركة ثقيلة العيار"),
        BlasterItem(id: "caracal", nameAr: "كاراكال", category: .rifle, rarity: .legendary, damage: 18, rpm: 448, magazineSize: 23, reloadMs: 1700, fireMode: .auto, heatPerShot: 0.052, coolRatePerSec: 0.33, soundType: .rifle, bulletHex: 0xFFE066, pelletCount: 1, spreadNorm: 0.007, recoilKick: 0.46, featureAr: "بندقية نخبوية سرية فائقة التوازن"),
        BlasterItem(id: "longbow", nameAr: "لونغبو", category: .rifle, rarity: .epic, damage: 52, rpm: 150, magazineSize: 8, reloadMs: 2100, fireMode: .semi, heatPerShot: 0.145, coolRatePerSec: 0.25, soundType: .sniper, bulletHex: 0xFFB703, pelletCount: 1, spreadNorm: 0.003, recoilKick: 0.95, featureAr: "بندقية قناص تكتيكي بدقة إصابة عالية"),
        BlasterItem(id: "kestrel", nameAr: "كيستريل", category: .rifle, rarity: .legendary, damage: 93, rpm: 80, magazineSize: 4, reloadMs: 2350, fireMode: .semi, heatPerShot: 0.22, coolRatePerSec: 0.23, soundType: .sniper, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.001, recoilKick: 1.25, featureAr: "قناصة أسطورية بضرر مدمر 93 للطلقة"),
        // الشوتقن (3)
        BlasterItem(id: "squall", nameAr: "سكوال", category: .shotgun, rarity: .rare, damage: 56, rpm: 143, magazineSize: 5, reloadMs: 2100, fireMode: .shotgun, heatPerShot: 0.16, coolRatePerSec: 0.26, soundType: .shotgun, bulletHex: 0xFF9F1C, pelletCount: 5, spreadNorm: 0.055, recoilKick: 1.15, featureAr: "شوتقن 5 طلقات سريعة للغرف الضيقة"),
        BlasterItem(id: "breaker", nameAr: "بريكر", category: .shotgun, rarity: .epic, damage: 77, rpm: 98, magazineSize: 4, reloadMs: 2200, fireMode: .shotgun, heatPerShot: 0.20, coolRatePerSec: 0.25, soundType: .shotgun, bulletHex: 0xFF8800, pelletCount: 6, spreadNorm: 0.062, recoilKick: 1.25, featureAr: "شوتقن بمب أكشن بقوة اقتحام عالية"),
        BlasterItem(id: "warthog", nameAr: "وارثوغ", category: .shotgun, rarity: .epic, damage: 95, rpm: 168, magazineSize: 2, reloadMs: 1750, fireMode: .shotgun, heatPerShot: 0.26, coolRatePerSec: 0.26, soundType: .shotgun, bulletHex: 0xFF6B00, pelletCount: 7, spreadNorm: 0.068, recoilKick: 1.4, featureAr: "شوتقن مزدوج السبطانة بضرر 95"),
        // الأسلحة الثقيلة (2)
        BlasterItem(id: "mammoth", nameAr: "ماموث", category: .heavy, rarity: .epic, damage: 16, rpm: 896, magazineSize: 46, reloadMs: 2800, fireMode: .auto, heatPerShot: 0.025, coolRatePerSec: 0.28, soundType: .heavy, bulletHex: 0xFFD166, pelletCount: 1, spreadNorm: 0.022, recoilKick: 0.45, featureAr: "رشاش ثقيل 46 طلقة بمعدل 896 طلقة/دقيقة"),
        BlasterItem(id: "havoc", nameAr: "هافوك", category: .heavy, rarity: .legendary, damage: 188, rpm: 22, magazineSize: 1, reloadMs: 2600, fireMode: .rocket, heatPerShot: 0.42, coolRatePerSec: 0.22, soundType: .rocket, bulletHex: 0xFF4D00, pelletCount: 1, spreadNorm: 0.002, recoilKick: 1.55, featureAr: "قاذف صواريخ أسطوري بضرر 188 وانفجار")
    ]

    static func blaster(id: String) -> BlasterItem {
        blasters.first { $0.id == id } ?? blasters[0]
    }

    static func rollRarity() -> LootRarity {
        let total = LootRarity.allCases.reduce(0) { $0 + $1.weight }
        var pick = Int.random(in: 0..<total)
        for r in LootRarity.allCases {
            if pick < r.weight { return r }
            pick -= r.weight
        }
        return .common
    }
}

// MARK: - Gunsmith (9 Slots Matching Android GunsmithCatalog)

enum AttachmentSlot: String, Codable, CaseIterable, Identifiable {
    case optic, emitter, grip, laser, cell, finish, beam, charm, tagCard
    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .optic: return "المناظير"
        case .emitter: return "المشعّات والفوهات"
        case .grip: return "المقابض"
        case .laser: return "وحدة الليزر"
        case .cell: return "خلايا الطاقة"
        case .finish: return "التشطيبات والألوان"
        case .beam: return "شعاع الطاقة"
        case .charm: return "التعليقات"
        case .tagCard: return "بطاقة التعريف"
        }
    }

    var shortAr: String {
        switch self {
        case .optic: return "منظار"
        case .emitter: return "مشعّ"
        case .grip: return "مقبض"
        case .laser: return "ليزر"
        case .cell: return "خلية"
        case .finish: return "طلاء"
        case .beam: return "شعاع"
        case .charm: return "تعليقة"
        case .tagCard: return "بطاقة"
        }
    }
}

struct GunsmithItem: Identifiable, Hashable {
    let id: String
    let slot: AttachmentSlot
    let nameAr: String
    let descAr: String
    var rarity: LootRarity = .common
    var defaultUnlocked: Bool = false
    var requiredLevel: Int = 1
    var damageDelta: Int = 0
    var damagePercent: Float = 0
    var rpmDelta: Int = 0
    var magBonus: Int = 0
    var reloadMultiplier: Float = 1
    var heatMultiplier: Float = 1
    var coolBonus: Float = 0
    var spreadMultiplier: Float = 1
    var recoilMultiplier: Float = 1
    var colorHex: UInt64 = 0x14171D
    var accentHex: UInt64 = 0xD99300

    var color: Color { Color(hex: colorHex) }
    var accent: Color { Color(hex: accentHex) }

    var statSummaryAr: String {
        var parts: [String] = []
        if damageDelta > 0 { parts.append("+\(damageDelta) ضرر") }
        if damagePercent > 0 { parts.append("+\(Int((damagePercent * 100).rounded()))% ضرر") }
        if rpmDelta > 0 { parts.append("+\(rpmDelta) سرعة") }
        if magBonus > 0 { parts.append("+\(magBonus) طلقة") }
        if reloadMultiplier < 0.99 { parts.append("-\(Int(((1 - reloadMultiplier) * 100).rounded()))% تلقيم") }
        if heatMultiplier < 0.99 { parts.append("-\(Int(((1 - heatMultiplier) * 100).rounded()))% حرارة") }
        if coolBonus > 0 { parts.append("+\(Int((coolBonus * 100).rounded()))% تبريد") }
        if spreadMultiplier < 0.99 { parts.append("+\(Int(((1 - spreadMultiplier) * 100).rounded()))% دقة") }
        if recoilMultiplier < 0.99 { parts.append("-\(Int(((1 - recoilMultiplier) * 100).rounded()))% ارتداد") }
        return parts.isEmpty ? descAr : parts.joined(separator: " • ")
    }
}

struct BlasterCustomization: Codable, Equatable {
    var opticId: String = "optic_iron"
    var emitterId: String = "emit_std"
    var gripId: String = "grip_std"
    var laserId: String = "laser_off"
    var cellId: String = "cell_std"
    var finishId: String = "finish_factory"
    var beamId: String = "beam_gold"
    var charmId: String = "charm_none"
    var tagCardId: String = "card_broadcast"

    func id(for slot: AttachmentSlot) -> String {
        switch slot {
        case .optic: return opticId
        case .emitter: return emitterId
        case .grip: return gripId
        case .laser: return laserId
        case .cell: return cellId
        case .finish: return finishId
        case .beam: return beamId
        case .charm: return charmId
        case .tagCard: return tagCardId
        }
    }

    mutating func set(_ itemId: String, for slot: AttachmentSlot) {
        switch slot {
        case .optic: opticId = itemId
        case .emitter: emitterId = itemId
        case .grip: gripId = itemId
        case .laser: laserId = itemId
        case .cell: cellId = itemId
        case .finish: finishId = itemId
        case .beam: beamId = itemId
        case .charm: charmId = itemId
        case .tagCard: tagCardId = itemId
        }
    }
}

enum GunsmithCatalog {
    static let items: [GunsmithItem] = [
        // Optics
        GunsmithItem(id: "optic_iron", slot: .optic, nameAr: "نيشان قياسي", descAr: "رؤية مفتوحة متوازنة وسريعة", defaultUnlocked: true),
        GunsmithItem(id: "optic_reddot", slot: .optic, nameAr: "نقطة حمراء", descAr: "تحديد أوضح وتقليل التشتت", requiredLevel: 2, spreadMultiplier: 0.88, colorHex: 0xD31F3C),
        GunsmithItem(id: "optic_holo", slot: .optic, nameAr: "منظار هولوغرافي", descAr: "إطار واسع مع دقة ممتازة", rarity: .rare, requiredLevel: 3, spreadMultiplier: 0.80, recoilMultiplier: 0.94, colorHex: 0x0088FF),
        GunsmithItem(id: "optic_scout", slot: .optic, nameAr: "منظار قناص خفيف", descAr: "دقة بعيدة للمواجهات المفتوحة", rarity: .epic, requiredLevel: 5, damageDelta: 2, spreadMultiplier: 0.72, colorHex: 0x6D28D9),
        GunsmithItem(id: "optic_thermal", slot: .optic, nameAr: "حراري تكتيكي", descAr: "رصد حاد وثبات أقصى عند الإطلاق", rarity: .legendary, requiredLevel: 8, damageDelta: 3, spreadMultiplier: 0.65, recoilMultiplier: 0.90, colorHex: 0xD99300),
        // Emitters
        GunsmithItem(id: "emit_std", slot: .emitter, nameAr: "فوهة قياسية", descAr: "أداء المصنع الأصلي", defaultUnlocked: true),
        GunsmithItem(id: "emit_focus", slot: .emitter, nameAr: "مكثف الطاقة", descAr: "يرفع تركيز الشعاع ويزيد الضرر", requiredLevel: 2, damagePercent: 0.06, heatMultiplier: 0.95),
        GunsmithItem(id: "emit_suppress", slot: .emitter, nameAr: "مثبّت صوتي", descAr: "يقلل الارتداد ويحافظ على الحرارة", rarity: .rare, requiredLevel: 4, heatMultiplier: 0.86, recoilMultiplier: 0.84, colorHex: 0x0E9AA7),
        GunsmithItem(id: "emit_plasma", slot: .emitter, nameAr: "مضخّم البلازما", descAr: "زيادة ملحوظة في ضرر كل طلقة", rarity: .epic, requiredLevel: 6, damagePercent: 0.12, heatMultiplier: 0.96, colorHex: 0x7B3FE4),
        GunsmithItem(id: "emit_apex", slot: .emitter, nameAr: "فوهة أبيكس", descAr: "توازن أسطوري بين الضرر والسرعة", rarity: .legendary, requiredLevel: 10, damagePercent: 0.16, rpmDelta: 22, heatMultiplier: 0.90, colorHex: 0xD99300),
        // Grips
        GunsmithItem(id: "grip_std", slot: .grip, nameAr: "مقبض قياسي", descAr: "تحكم أساسي مريح", defaultUnlocked: true),
        GunsmithItem(id: "grip_rubber", slot: .grip, nameAr: "مقبض مطاطي", descAr: "قبضة ثابتة تقلل الارتداد", defaultUnlocked: true, recoilMultiplier: 0.88, colorHex: 0x242934),
        GunsmithItem(id: "grip_angled", slot: .grip, nameAr: "مقبض أمامي مائل", descAr: "تبديل وتلقيم أسرع للغرف الضيقة", rarity: .rare, requiredLevel: 3, reloadMultiplier: 0.86, recoilMultiplier: 0.90, colorHex: 0x0088FF),
        GunsmithItem(id: "grip_carbon", slot: .grip, nameAr: "مقبض كربوني رياضي", descAr: "أقصى سرعة تلقيم وثبات", rarity: .epic, requiredLevel: 7, reloadMultiplier: 0.78, recoilMultiplier: 0.80, colorHex: 0xD31F3C),
        // Lasers
        GunsmithItem(id: "laser_off", slot: .laser, nameAr: "بدون ليزر", descAr: "وضع اقتصادي بدون مؤشر", defaultUnlocked: true),
        GunsmithItem(id: "laser_tac", slot: .laser, nameAr: "ليزر تكتيكي", descAr: "يحسّن دقة الإطلاق السريع", rarity: .rare, requiredLevel: 2, spreadMultiplier: 0.90, colorHex: 0x16A35B),
        GunsmithItem(id: "laser_lock", slot: .laser, nameAr: "مؤشر قفل سريع", descAr: "يزيد ثبات الدفعات المتتالية", rarity: .epic, requiredLevel: 5, rpmDelta: 18, spreadMultiplier: 0.82, colorHex: 0xD31F3C),
        GunsmithItem(id: "laser_dual", slot: .laser, nameAr: "ليزر مزدوج النطاق", descAr: "دقة فائقة وتقليل ملحوظ للارتداد", rarity: .legendary, requiredLevel: 9, spreadMultiplier: 0.74, recoilMultiplier: 0.88, colorHex: 0xD99300),
        // Cells
        GunsmithItem(id: "cell_std", slot: .cell, nameAr: "خلية قياسية", descAr: "سعة وتبريد قياسيان", defaultUnlocked: true),
        GunsmithItem(id: "cell_ext", slot: .cell, nameAr: "خلية موسّعة", descAr: "مخزن أكبر لقتال أطول", requiredLevel: 2, magBonus: 4, colorHex: 0x0088FF),
        GunsmithItem(id: "cell_cryo", slot: .cell, nameAr: "خلية مبردة فائقاً", descAr: "تبريد أسرع ومقاومة عالية للسخونة", rarity: .rare, requiredLevel: 4, heatMultiplier: 0.82, coolBonus: 0.10, colorHex: 0x0E9AA7),
        GunsmithItem(id: "cell_overdrive", slot: .cell, nameAr: "خلية أوفردرايف", descAr: "سعة إضافية + تبريد فوري محسّن", rarity: .legendary, requiredLevel: 8, magBonus: 6, heatMultiplier: 0.85, coolBonus: 0.14, colorHex: 0xD99300),
        // Finishes
        GunsmithItem(id: "finish_factory", slot: .finish, nameAr: "تشطيب المصنع", descAr: "المظهر الرسمي الأصلي للسلاح", defaultUnlocked: true, colorHex: 0xE8E4DC, accentHex: 0x14171D),
        GunsmithItem(id: "finish_ceramic", slot: .finish, nameAr: "أبيض سيراميكي", descAr: "طلاء لامع مستوحى من The Finals", defaultUnlocked: true, colorHex: 0xFAF8F4, accentHex: 0xD31F3C),
        GunsmithItem(id: "finish_carbon", slot: .finish, nameAr: "كربون ليلي", descAr: "ألياف كربون داكنة مطفية", rarity: .rare, requiredLevel: 3, colorHex: 0x1D222B, accentHex: 0x9BA5B6),
        GunsmithItem(id: "finish_titanium", slot: .finish, nameAr: "تيتانيوم ألفا", descAr: "أزرق معدني حاد وتباين عالٍ", rarity: .rare, requiredLevel: 4, colorHex: 0x0B2545, accentHex: 0x29A0FF),
        GunsmithItem(id: "finish_crimson", slot: .finish, nameAr: "قرمزي البث", descAr: "إصدار البطولة باللون الأحمر القاني", rarity: .epic, requiredLevel: 6, colorHex: 0x4A0E17, accentHex: 0xFF3B52),
        GunsmithItem(id: "finish_gold", slot: .finish, nameAr: "ذهبي ملكي", descAr: "إصدار الموسم الأول الأسطوري", rarity: .legendary, requiredLevel: 10, colorHex: 0x2B2110, accentHex: 0xF5B700),
        // Beams
        GunsmithItem(id: "beam_gold", slot: .beam, nameAr: "ذهبي قياسي", descAr: "شعاع الليزر الافتراضي", defaultUnlocked: true, colorHex: 0xFFD166, accentHex: 0xD99300),
        GunsmithItem(id: "beam_alpha", slot: .beam, nameAr: "أزرق ألفا", descAr: "طلقات زرقاء ساطعة", defaultUnlocked: true, colorHex: 0x00D4FF, accentHex: 0x0088FF),
        GunsmithItem(id: "beam_crimson", slot: .beam, nameAr: "قرمزي برافو", descAr: "شعاع أحمر تنافسي حاد", rarity: .rare, requiredLevel: 3, colorHex: 0xFF3B52, accentHex: 0xD31F3C),
        GunsmithItem(id: "beam_emerald", slot: .beam, nameAr: "زمردي طاقي", descAr: "شعاع أخضر فائق الوضوح", rarity: .rare, requiredLevel: 4, colorHex: 0x22C574, accentHex: 0x16A35B),
        GunsmithItem(id: "beam_plasma", slot: .beam, nameAr: "بنفسجي بلازمي", descAr: "طاقة بنفسجية مكثفة", rarity: .epic, requiredLevel: 6, colorHex: 0xA855F7, accentHex: 0x6D28D9),
        GunsmithItem(id: "beam_hyper", slot: .beam, nameAr: "أبيض ليزري", descAr: "شعاع بلازما أبيض نقي", rarity: .legendary, requiredLevel: 9, colorHex: 0xFFFFFF, accentHex: 0x00D4FF),
        // Charms
        GunsmithItem(id: "charm_none", slot: .charm, nameAr: "بدون تعليقة", descAr: "مظهر نظيف للسلاح", defaultUnlocked: true),
        GunsmithItem(id: "charm_shield", slot: .charm, nameAr: "درع ألفا", descAr: "تعليقة الفرسان التكتيكية", defaultUnlocked: true, colorHex: 0x0088FF),
        GunsmithItem(id: "charm_bolt", slot: .charm, nameAr: "صاعقة البرق", descAr: "شارة السرعة والإطلاق الفوري", rarity: .rare, requiredLevel: 3, colorHex: 0xF5B700),
        GunsmithItem(id: "charm_star", slot: .charm, nameAr: "نجمة القناص", descAr: "لأصحاب الإصابات الدقيقة", rarity: .epic, requiredLevel: 5, colorHex: 0xD31F3C),
        GunsmithItem(id: "charm_crown", slot: .charm, nameAr: "تاج البطل", descAr: "تُمنح لمتصدري المواجهات", rarity: .legendary, requiredLevel: 8, colorHex: 0xF5B700),
        GunsmithItem(id: "charm_core", slot: .charm, nameAr: "نواة البلازما", descAr: "تعليقة الموسم الأول النادرة", rarity: .legendary, requiredLevel: 11, colorHex: 0xA855F7),
        // Tag cards
        GunsmithItem(id: "card_broadcast", slot: .tagCard, nameAr: "بث الصناعي", descAr: "هوية الموسم الأول الأساسية", defaultUnlocked: true, colorHex: 0x14171D, accentHex: 0xD31F3C),
        GunsmithItem(id: "card_alpha", slot: .tagCard, nameAr: "فرقة ألفا", descAr: "شعار أزرق تكتيكي للغرف المحلية", defaultUnlocked: true, colorHex: 0x0B2545, accentHex: 0x29A0FF),
        GunsmithItem(id: "card_volt", slot: .tagCard, nameAr: "تيار فولت", descAr: "تصميم ذهبي فائق الوضوح", rarity: .rare, requiredLevel: 3, colorHex: 0x2B2110, accentHex: 0xF5B700),
        GunsmithItem(id: "card_emerald", slot: .tagCard, nameAr: "درع الزمرد", descAr: "شارة الصمود والدفاع", rarity: .rare, requiredLevel: 4, colorHex: 0x0D2B1F, accentHex: 0x22C574),
        GunsmithItem(id: "card_phantom", slot: .tagCard, nameAr: "طيف البنفسج", descAr: "بطاقة ملحمية نادرة", rarity: .epic, requiredLevel: 7, colorHex: 0x26123B, accentHex: 0xA78BFA),
        GunsmithItem(id: "card_champion", slot: .tagCard, nameAr: "بطل الموسم 1", descAr: "بطاقة النخبة الأسطورية", rarity: .legendary, requiredLevel: 12, colorHex: 0x3E0B14, accentHex: 0xF5B700)
    ]

    static let defaultUnlockedIds: Set<String> = Set(items.filter { $0.defaultUnlocked }.map { $0.id })

    static func items(for slot: AttachmentSlot) -> [GunsmithItem] {
        items.filter { $0.slot == slot }
    }

    static func item(id: String) -> GunsmithItem? {
        items.first { $0.id == id }
    }

    static func isUnlocked(_ item: GunsmithItem, unlockedCosmetics: Set<String>, level: Int) -> Bool {
        item.defaultUnlocked || unlockedCosmetics.contains(item.id) || level >= item.requiredLevel
    }

    static func apply(_ custom: BlasterCustomization, to base: BlasterItem) -> BlasterItem {
        let active = [custom.opticId, custom.emitterId, custom.gripId, custom.laserId, custom.cellId].compactMap { item(id: $0) }
        let beam = item(id: custom.beamId)

        let flatDmg = active.reduce(0) { $0 + $1.damageDelta }
        let pctDmg = active.reduce(Float(0)) { $0 + $1.damagePercent }
        let dmg = max(base.damage, Int((Float(base.damage + flatDmg) * (1 + pctDmg)).rounded()))
        let rpm = min(1200, max(base.rpm, base.rpm + active.reduce(0) { $0 + $1.rpmDelta }))
        let magBonus = base.fireMode == .rocket ? 0 : active.reduce(0) { $0 + $1.magBonus }
        let mag = max(1, base.magazineSize + magBonus)
        let reloadMult = min(1.0, max(0.65, active.reduce(Float(1)) { $0 * $1.reloadMultiplier }))
        let reloadMs = max(650, Int(Float(base.reloadMs) * reloadMult))
        let heatMult = min(1.0, max(0.55, active.reduce(Float(1)) { $0 * $1.heatMultiplier }))
        let heat = max(0.015, base.heatPerShot * heatMult)
        let cool = max(base.coolRatePerSec, base.coolRatePerSec + active.reduce(Float(0)) { $0 + $1.coolBonus })
        let spreadMult = min(1.0, max(0.45, active.reduce(Float(1)) { $0 * $1.spreadMultiplier }))
        let spread = max(0.001, base.spreadNorm * spreadMult)
        let recoilMult = min(1.0, max(0.55, active.reduce(Float(1)) { $0 * $1.recoilMultiplier }))
        let recoil = max(0.18, base.recoilKick * recoilMult)
        let hex = (beam != nil && beam?.id != "beam_gold") ? beam!.colorHex : base.bulletHex

        return BlasterItem(
            id: base.id, nameAr: base.nameAr, category: base.category, rarity: base.rarity,
            damage: dmg, rpm: rpm, magazineSize: mag, reloadMs: reloadMs, fireMode: base.fireMode,
            heatPerShot: heat, coolRatePerSec: cool, soundType: base.soundType, bulletHex: hex,
            pelletCount: base.pelletCount, spreadNorm: spread, recoilKick: recoil, featureAr: base.featureAr
        )
    }
}

// MARK: - Season Pass (12 Tiers Matching Android SeasonPassCatalog)

enum SeasonRewardType: String {
    case lootBox, xpBoost, gadgetCharge, cosmeticItem, blasterUnlock
}

struct SeasonPassTier: Identifiable {
    let tier: Int
    let requiredLevel: Int
    let titleAr: String
    let subtitleAr: String
    let rarity: LootRarity
    let rewardType: SeasonRewardType
    var lootRarity: LootRarity? = nil
    var xpBonus: Int = 0
    var flashAdd: Int = 0
    var cooldownAdd: Int = 0
    var cosmeticId: String? = nil
    var blasterId: String? = nil

    var id: Int { tier }
}

enum SeasonPassCatalog {
    static let titleAr = "تذكرة الموسم الأول"
    static let subtitleAr = "الموسم الافتتاحي • 12 مستوى مكافآت مجانية"

    static let tiers: [SeasonPassTier] = [
        SeasonPassTier(tier: 1, requiredLevel: 1, titleAr: "صندوق إمداد ترحيبي", subtitleAr: "صندوق عادي جاهز للاستلام الفوري", rarity: .common, rewardType: .lootBox, lootRarity: .common),
        SeasonPassTier(tier: 2, requiredLevel: 2, titleAr: "نقطة حمراء + ليزر", subtitleAr: "منظار نقطة حمراء لزيادة الدقة", rarity: .common, rewardType: .cosmeticItem, cosmeticId: "optic_reddot"),
        SeasonPassTier(tier: 3, requiredLevel: 3, titleAr: "سلاح: هورنت SMG", subtitleAr: "فتح رشاش هورنت الخفيف في الترسانة", rarity: .rare, rewardType: .blasterUnlock, blasterId: "hornet"),
        SeasonPassTier(tier: 4, requiredLevel: 4, titleAr: "حزمة شحنات تكتيكية", subtitleAr: "+1 قنبلة صاعقة و +1 مبرد سلاح", rarity: .rare, rewardType: .gadgetCharge, flashAdd: 1, cooldownAdd: 1),
        SeasonPassTier(tier: 5, requiredLevel: 5, titleAr: "صندوق نادر", subtitleAr: "فرصة عالية لفتح أسلحة نادرة وملحمية", rarity: .rare, rewardType: .lootBox, lootRarity: .rare),
        SeasonPassTier(tier: 6, requiredLevel: 6, titleAr: "طلاء: قرمزي البث", subtitleAr: "تشطيب حصري للموسم الأول", rarity: .epic, rewardType: .cosmeticItem, cosmeticId: "finish_crimson"),
        SeasonPassTier(tier: 7, requiredLevel: 7, titleAr: "دفعة خبرة +250", subtitleAr: "تسرّع تقدمك نحو المستويات الأسطورية", rarity: .rare, rewardType: .xpBoost, xpBonus: 250),
        SeasonPassTier(tier: 8, requiredLevel: 8, titleAr: "تعليقة: تاج البطل", subtitleAr: "تعليقة أسطورية لسلاحك في البطولة", rarity: .legendary, rewardType: .cosmeticItem, cosmeticId: "charm_crown"),
        SeasonPassTier(tier: 9, requiredLevel: 9, titleAr: "صندوق ملحمي", subtitleAr: "يضمن مكافأة من فئة ملحمي أو أعلى", rarity: .epic, rewardType: .lootBox, lootRarity: .epic),
        SeasonPassTier(tier: 10, requiredLevel: 10, titleAr: "طلاء: ذهبي ملكي", subtitleAr: "أفخم تشطيب معدني للموسم الأول", rarity: .legendary, rewardType: .cosmeticItem, cosmeticId: "finish_gold"),
        SeasonPassTier(tier: 11, requiredLevel: 11, titleAr: "سلاح: ستينغراي", subtitleAr: "بندقية حديثة بدقة وثبات استثنائي", rarity: .epic, rewardType: .blasterUnlock, blasterId: "stingray"),
        SeasonPassTier(tier: 12, requiredLevel: 12, titleAr: "صندوق أسطوري + بطاقة البطل", subtitleAr: "أعلى جائزة في الموسم الأول بالكامل", rarity: .legendary, rewardType: .lootBox, lootRarity: .legendary, cosmeticId: "card_champion")
    ]

    static func claimableCount(level: Int, claimed: Set<Int>) -> Int {
        tiers.filter { level >= $0.requiredLevel && !claimed.contains($0.tier) }.count
    }
}

// MARK: - LAN & Social Models (Exact Match to Android LanNetworkManager JSON)

struct MatchConfig: Codable, Equatable {
    var mode: GameMode = .teams2v2
    var durationSec: Int = 180
    var maxHp: Int = 500
    var friendlyFire: Bool = false
    var respawnSec: Int = 4

    var maxPlayers: Int { mode.maxPlayers }
}

struct PlayerState: Identifiable, Codable, Equatable {
    var id: String
    var name: String
    var rank: Int = 1
    var team: Team = .none
    var hp: Int = 500
    var maxHp: Int = 500
    var score: Int = 0
    var eliminations: Int = 0
    var deaths: Int = 0
    var isHost: Bool = false
    var isEliminated: Bool = false
    var respawnRemainingSec: Int = 0
    var isFlashed: Bool = false
    var blasterId: String = "viper"
    var laserColorHex: Int64 = Int64(bitPattern: 0xFFFFD166)
    var slotNumber: Int = 1
    var outfitSigCompact: String = ""
    var poseX: Float = 0
    var poseY: Float = 0
    var poseZ: Float = 0
    var headingDeg: Float = 0
    var trackingModeName: String = "ARKIT_360"
}

struct DiscoveredRoom: Identifiable, Equatable {
    var id: String { hostIp }
    var hostName: String
    var hostIp: String
    var port: Int
    var roomCode: String
    var mode: GameMode
    var playerCount: Int
    var maxPlayers: Int
    var isStarted: Bool
    var lastSeenMs: Int64
}

struct KillFeedEntry: Identifiable {
    let id = UUID()
    let text: String
    let color: Color
}

struct LootBoxReward: Identifiable {
    let id = UUID()
    let rarity: LootRarity
    let titleAr: String
    let subtitleAr: String
    let xpBonus: Int
    let lBucksBonus: Int
    let unlockedBlasterId: String?
}

struct MatchResultSummary {
    let mode: GameMode
    let victory: Bool
    let winningLabelAr: String
    let players: [PlayerState]
    let localPlayerId: String
    let xpEarned: Int
    let lootBoxRarity: LootRarity?
    let leveledUp: Bool
}

struct FriendItem: Identifiable, Codable, Equatable {
    var id: String { friendUid.isEmpty ? friendCode : friendUid }
    var friendUid: String = ""
    var displayName: String
    var friendCode: String
    var level: Int
    var wins: Int

    init(friendUid: String = "", displayName: String, friendCode: String, level: Int, wins: Int) {
        self.friendUid = friendUid
        self.displayName = displayName
        self.friendCode = friendCode
        self.level = level
        self.wins = wins
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.friendUid = try c.decodeIfPresent(String.self, forKey: .friendUid) ?? ""
        self.displayName = try c.decode(String.self, forKey: .displayName)
        self.friendCode = try c.decode(String.self, forKey: .friendCode)
        self.level = try c.decode(Int.self, forKey: .level)
        self.wins = try c.decode(Int.self, forKey: .wins)
    }
}

struct LeaderboardEntry: Identifiable, Codable, Equatable {
    var id: String
    var name: String
    var rank: Int = 1
    var level: Int
    var xp: Int
    var wins: Int
    var eliminations: Int
    var isLocal: Bool = false
}

enum IdentityCaptureMode: String, CaseIterable, Identifiable {
    case faceAndOutfit = "FACE_AND_OUTFIT"
    case outfitOnly = "OUTFIT_ONLY"

    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .faceAndOutfit: return "الوجه + الملابس"
        case .outfitOnly: return "الملابس فقط"
        }
    }

    var descAr: String {
        switch self {
        case .faceAndOutfit: return "يلتقط ملامح الرأس ولون الملابس معاً لأعلى دقة تمييز"
        case .outfitOnly: return "خصوصية تامة — يلتقط ألوان ملابسك فقط دون تصوير الوجه"
        }
    }
}

enum ReticleTargetStatus: String, Equatable {
    case noTarget = "NO_TARGET"
    case bodyLocked = "BODY_LOCKED"
    case headLocked = "HEAD_LOCKED"
    case blockedCover = "BLOCKED_COVER"
}

struct PersonSightResult: Equatable {
    var status: ReticleTargetStatus = .noTarget
    var boxLeftNorm: Float = 0
    var boxTopNorm: Float = 0
    var boxRightNorm: Float = 0
    var boxBottomNorm: Float = 0
    var hasBox: Bool = false
    var isHeadshot: Bool = false
    var visibilityScore: Float = 0
    var liveOutfitSigCompact: String = ""
    var matchedSlotNumber: Int = 0
}

struct OutfitSignature: Equatable {
    static let binCount = 12
    static let minOutfitMatchThreshold: Float = 0.70
    static let minFullMatchThreshold: Float = 0.70
    static let minDisambiguationMargin: Float = 0.08
    static let minHeadingTiebreakDiff: Float = 0.35
    static let minHeadingTiebreakScore: Float = 0.75

    var hueBins: [Float]
    var avgSat: Float
    var avgVal: Float
    var faceHue: Float = -1
    var faceSat: Float = -1
    var faceVal: Float = -1
    var upperHueBins: [Float] = []
    var upperSat: Float = -1
    var upperVal: Float = -1
    var lowerHueBins: [Float] = []
    var lowerSat: Float = -1
    var lowerVal: Float = -1
    var neutralRatio: Float = -1
    var valContrast: Float = -1

    var hasFaceZone: Bool { faceVal >= 0 && faceSat >= 0 && faceHue >= 0 }
    var hasMultiBand: Bool {
        upperHueBins.count == Self.binCount &&
        lowerHueBins.count == Self.binCount &&
        upperSat >= 0 && upperVal >= 0 &&
        lowerSat >= 0 && lowerVal >= 0 &&
        neutralRatio >= 0 && valContrast >= 0
    }

    func withoutFace() -> OutfitSignature {
        var copy = self
        copy.faceHue = -1
        copy.faceSat = -1
        copy.faceVal = -1
        return copy
    }

    func toCompactString() -> String {
        if hasMultiBand {
            let uBins = upperHueBins.map { String(format: "%.3f", $0) }.joined(separator: ",")
            let lBins = lowerHueBins.map { String(format: "%.3f", $0) }.joined(separator: ",")
            let base = "v2|\(uBins)|\(String(format: "%.3f", upperSat))|\(String(format: "%.3f", upperVal))|\(lBins)|\(String(format: "%.3f", lowerSat))|\(String(format: "%.3f", lowerVal))|\(String(format: "%.3f", neutralRatio))|\(String(format: "%.3f", valContrast))"
            if hasFaceZone {
                return "\(base)|\(String(format: "%.1f", faceHue))|\(String(format: "%.3f", faceSat))|\(String(format: "%.3f", faceVal))"
            }
            return base
        }
        let bins = hueBins.map { String(format: "%.3f", $0) }.joined(separator: ",")
        let base = "\(bins)|\(String(format: "%.3f", avgSat))|\(String(format: "%.3f", avgVal))"
        if hasFaceZone {
            return "\(base)|\(String(format: "%.1f", faceHue))|\(String(format: "%.3f", faceSat))|\(String(format: "%.3f", faceVal))"
        }
        return base
    }

    static func fromCompactString(_ raw: String) -> OutfitSignature? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        let parts = trimmed.split(separator: "|", omittingEmptySubsequences: false).map(String.init)
        if parts.first == "v2" {
            guard parts.count == 9 || parts.count == 12 else { return nil }
            let uBins = parts[1].split(separator: ",").compactMap { Float($0) }
            let lBins = parts[4].split(separator: ",").compactMap { Float($0) }
            guard uBins.count == binCount, lBins.count == binCount,
                  let uSat = Float(parts[2]), let uVal = Float(parts[3]),
                  let lSat = Float(parts[5]), let lVal = Float(parts[6]),
                  let nRatio = Float(parts[7]), let vContrast = Float(parts[8]) else {
                return nil
            }
            let cUSat = min(1, max(0, uSat))
            let cUVal = min(1, max(0, uVal))
            let cLSat = min(1, max(0, lSat))
            let cLVal = min(1, max(0, lVal))
            let cNRatio = min(1, max(0, nRatio))
            let cVContrast = min(1, max(0, vContrast))
            let merged = (0..<binCount).map { (uBins[$0] + lBins[$0]) * 0.5 }
            let fHue = (parts.count == 12 ? Float(parts[9]) : nil).map { min(360, max(0, $0)) } ?? -1
            let fSat = (parts.count == 12 ? Float(parts[10]) : nil).map { min(1, max(0, $0)) } ?? -1
            let fVal = (parts.count == 12 ? Float(parts[11]) : nil).map { min(1, max(0, $0)) } ?? -1
            return OutfitSignature(
                hueBins: merged,
                avgSat: min(1, max(0, (cUSat + cLSat) * 0.5)),
                avgVal: min(1, max(0, (cUVal + cLVal) * 0.5)),
                faceHue: fHue,
                faceSat: fSat,
                faceVal: fVal,
                upperHueBins: uBins,
                upperSat: cUSat,
                upperVal: cUVal,
                lowerHueBins: lBins,
                lowerSat: cLSat,
                lowerVal: cLVal,
                neutralRatio: cNRatio,
                valContrast: cVContrast
            )
        }
        guard parts.count == 3 || parts.count == 6 else { return nil }
        let bins = parts[0].split(separator: ",").compactMap { Float($0) }
        guard bins.count == binCount,
              let sat = Float(parts[1]),
              let val = Float(parts[2]) else { return nil }
        let clampedSat = min(1, max(0, sat))
        let clampedVal = min(1, max(0, val))
        if parts.count == 6,
           let fHue = Float(parts[3]),
           let fSat = Float(parts[4]),
           let fVal = Float(parts[5]) {
            return OutfitSignature(
                hueBins: bins,
                avgSat: clampedSat,
                avgVal: clampedVal,
                faceHue: min(360, max(0, fHue)),
                faceSat: min(1, max(0, fSat)),
                faceVal: min(1, max(0, fVal))
            )
        }
        return OutfitSignature(hueBins: bins, avgSat: clampedSat, avgVal: clampedVal)
    }

    var dominantPreviewColor: Color {
        if avgSat < 0.16 {
            let v = Double(min(0.94, max(0.11, avgVal)))
            return Color(red: v, green: v, blue: v)
        }
        var maxIdx = 0
        var maxVal: Float = -1
        for (i, b) in hueBins.enumerated() where b > maxVal {
            maxVal = b
            maxIdx = i
        }
        let hueDeg = Double(maxIdx) * 30.0 + 15.0
        return Color(
            hue: hueDeg / 360.0,
            saturation: Double(min(1, max(0.25, avgSat))),
            brightness: Double(min(1, max(0.30, avgVal)))
        )
    }

    private static func computeColorBandSimilarity(
        binsA: [Float], satA: Float, valA: Float,
        binsB: [Float], satB: Float, valB: Float
    ) -> Float {
        guard binsA.count == binsB.count, !binsA.isEmpty else { return 0 }
        var dot: Float = 0
        var magA: Float = 0
        var magB: Float = 0
        for i in binsA.indices {
            let va = binsA[i]
            let vb = binsB[i]
            dot += va * vb
            magA += va * va
            magB += vb * vb
        }
        let histSim: Float = (magA > 1e-5 && magB > 1e-5) ? min(1, max(0, dot / (sqrt(magA) * sqrt(magB)))) : 0
        let satSim = min(1, max(0, 1 - abs(satA - satB) * 1.85))
        let valSim = min(1, max(0, 1 - abs(valA - valB) * 1.65))

        let aNeutral = satA < 0.22
        let bNeutral = satB < 0.22
        if aNeutral && bNeutral {
            let strictVal = min(1, max(0, 1 - abs(valA - valB) * 2.15))
            return min(1, max(0, strictVal * 0.84 + satSim * 0.16))
        } else if aNeutral != bNeutral {
            return min(0.48, max(0, (histSim * 0.20 + satSim * 0.55 + valSim * 0.25) * 0.45))
        } else {
            return min(1, max(0, histSim * 0.66 + satSim * 0.18 + valSim * 0.16))
        }
    }

    static func computeOutfitSimilarity(_ a: OutfitSignature, _ b: OutfitSignature, includeFace: Bool = true) -> Float {
        guard a.hueBins.count == b.hueBins.count, !a.hueBins.isEmpty else { return 0 }
        let overallSim = computeColorBandSimilarity(
            binsA: a.hueBins, satA: a.avgSat, valA: a.avgVal,
            binsB: b.hueBins, satB: b.avgSat, valB: b.avgVal
        )

        let outfitSim: Float
        if a.hasMultiBand && b.hasMultiBand {
            let upperSim = computeColorBandSimilarity(
                binsA: a.upperHueBins, satA: a.upperSat, valA: a.upperVal,
                binsB: b.upperHueBins, satB: b.upperSat, valB: b.upperVal
            )
            let lowerSim = computeColorBandSimilarity(
                binsA: a.lowerHueBins, satA: a.lowerSat, valA: a.lowerVal,
                binsB: b.lowerHueBins, satB: b.lowerSat, valB: b.lowerVal
            )
            let neutralRatioSim = min(1, max(0, 1 - abs(a.neutralRatio - b.neutralRatio) * 1.60))
            let contrastSim = min(1, max(0, 1 - abs(a.valContrast - b.valContrast) * 2.20))
            let blended = upperSim * 0.34 + lowerSim * 0.34 + overallSim * 0.16 +
                neutralRatioSim * 0.10 + contrastSim * 0.06
            outfitSim = min(upperSim, lowerSim) < 0.42 ? min(1, max(0, blended * 0.78)) : min(1, max(0, blended))
        } else {
            outfitSim = overallSim
        }

        if includeFace && a.hasFaceZone && b.hasFaceZone {
            let fValSim = min(1, max(0, 1 - abs(a.faceVal - b.faceVal) * 1.55))
            let fSatSim = min(1, max(0, 1 - abs(a.faceSat - b.faceSat) * 1.55))
            let rawHueDiff = abs(a.faceHue - b.faceHue)
            let hueDist = min(rawHueDiff, 360 - rawHueDiff) / 180
            let fHueSim = min(1, max(0, 1 - hueDist * 1.8))
            let faceSim = min(1, max(0, fValSim * 0.45 + fSatSim * 0.25 + fHueSim * 0.30))
            let combined = min(1, max(0, outfitSim * 0.72 + faceSim * 0.28))
            return faceSim < 0.42 ? min(1, max(0, combined * 0.80)) : combined
        }
        return outfitSim
    }

    static func computeOppositeHeadingScore(myHeadingDeg: Float, enemyHeadingDeg: Float) -> Float {
        let expectedOpposite = (myHeadingDeg + 180).truncatingRemainder(dividingBy: 360)
        var diff = abs(enemyHeadingDeg - expectedOpposite).truncatingRemainder(dividingBy: 360)
        if diff > 180 { diff = 360 - diff }
        return min(1, max(0, 1 - diff / 180))
    }

    static func matchSpectrumAndBearing(
        liveSignature: OutfitSignature?,
        myHeadingDeg: Float,
        candidates: [PlayerState]
    ) -> (targetId: String, slotNumber: Int, confidence: Float)? {
        guard !candidates.isEmpty, let live = liveSignature else { return nil }

        var passing: [(player: PlayerState, baseOutfit: Float, fullScore: Float, bearing: Float)] = []
        for p in candidates {
            guard let stored = fromCompactString(p.outfitSigCompact) else { continue }
            let baseOutfit = computeOutfitSimilarity(live, stored, includeFace: false)
            guard baseOutfit >= minOutfitMatchThreshold else { continue }
            let fullScore = computeOutfitSimilarity(live, stored, includeFace: true)
            guard fullScore >= minFullMatchThreshold else { continue }
            let bearing = computeOppositeHeadingScore(myHeadingDeg: myHeadingDeg, enemyHeadingDeg: p.headingDeg)
            passing.append((p, baseOutfit, fullScore, bearing))
        }

        guard !passing.isEmpty else { return nil }
        if passing.count == 1, let only = passing.first {
            return (only.player.id, only.player.slotNumber, min(1, max(0, only.fullScore)))
        }

        let sortedByVisual = passing.sorted { $0.fullScore > $1.fullScore }
        let top1 = sortedByVisual[0]
        let top2 = sortedByVisual[1]
        if (top1.fullScore - top2.fullScore) >= minDisambiguationMargin {
            return (top1.player.id, top1.player.slotNumber, min(1, max(0, top1.fullScore)))
        }

        let tied = passing.filter { (top1.fullScore - $0.fullScore) < minDisambiguationMargin }
        let sortedByBearing = tied.sorted { $0.bearing > $1.bearing }
        if sortedByBearing.count >= 2,
           sortedByBearing[0].bearing >= minHeadingTiebreakScore,
           (sortedByBearing[0].bearing - sortedByBearing[1].bearing) >= minHeadingTiebreakDiff {
            let b = sortedByBearing[0]
            return (b.player.id, b.player.slotNumber, min(1, max(0, b.fullScore * 0.85 + b.bearing * 0.15)))
        }
        return nil
    }
}

enum SlotBadgeColors {
    static let palette: [Color] = [
        Color(hex: 0x00F0FF),
        Color(hex: 0xFF2A6D),
        Color(hex: 0x00E676),
        Color(hex: 0xFFB800),
        Color(hex: 0x9D4EDD),
        Color(hex: 0xFF6B00),
        Color(hex: 0x2979FF),
        Color(hex: 0xFFEA00)
    ]

    static func color(for slotNumber: Int) -> Color {
        let idx = max(0, slotNumber - 1) % palette.count
        return palette[idx]
    }
}

// MARK: - Persistent App Store (Matches Android GameUiState + GamePreferences)

final class GameStore: ObservableObject {
    @Published var screen: GameScreen = .home

    @Published var playerId: String
    @Published var playerName: String = "مقاتل"
    @Published var myFriendCode: String = ""
    @Published var xp: Int = 0
    @Published var level: Int = 1
    @Published var totalWins: Int = 0
    @Published var totalEliminations: Int = 0
    @Published var lBucks: Int = 250

    @Published var selectedBlasterId: String = "viper"
    @Published var unlockedBlasterIds: Set<String> = LightWarsCatalog.starterIds
    @Published var customization: BlasterCustomization = BlasterCustomization()
    @Published var unlockedCosmetics: Set<String> = GunsmithCatalog.defaultUnlockedIds
    @Published var claimedSeasonTiers: Set<Int> = []
    @Published var pendingLootBoxes: [LootRarity] = [.common]
    @Published var dailyLoginAvailable: Bool = true
    @Published var lastLootReward: LootBoxReward? = nil

    @Published var friends: [FriendItem] = []
    @Published var leaderboard: [LeaderboardEntry] = []
    @Published var globalLeaderboard: [LeaderboardEntry] = []
    @Published var globalLeaderboardLoading: Bool = false
    @Published var globalLeaderboardError: String? = nil

    // Settings
    @Published var isDarkMode: Bool = true
    @Published var soundEnabled: Bool = true
    @Published var hapticsEnabled: Bool = true
    @Published var cameraEnabled: Bool = true
    @Published var gyroAimEnabled: Bool = true
    @Published var lowPowerMode: Bool = false

    // Identity Capture & Real-Person Vision Tracking
    @Published var myOutfitSigCompact: String = ""
    @Published var outfitCaptured: Bool = false
    @Published var showIdentityScanner: Bool = false
    @Published var identityCaptureMode: IdentityCaptureMode = .faceAndOutfit
    @Published var personSight: PersonSightResult = PersonSightResult()
    @Published var aimedLanEnemyId: String? = nil
    @Published var aimedLanSlotNumber: Int = 0

    // Battle HUD
    @Published var ammoInMag: Int = 17
    @Published var isReloading: Bool = false
    @Published var reloadProgress: Double = 0
    @Published var heat: Float = 0
    @Published var isOverheated: Bool = false
    @Published var flashCharges: Int = 2
    @Published var cooldownCharges: Int = 2
    @Published var equipFlashBang: Bool = true
    @Published var equipCooldownDevice: Bool = true
    @Published var isAds: Bool = false
    @Published var inspectActive: Bool = false
    @Published var damageFlashAlpha: Double = 0
    @Published var flashedByEnemyAlpha: Double = 0
    @Published var hitMarkerAlpha: Double = 0
    @Published var killFeed: [KillFeedEntry] = []
    @Published var countdownValue: Int = 0
    @Published var lastMatchResult: MatchResultSummary? = nil
    @Published var toastMessage: String? = nil

    private let defaults = UserDefaults.standard

    var baseBlaster: BlasterItem { LightWarsCatalog.blaster(id: selectedBlasterId) }
    var selectedBlaster: BlasterItem { GunsmithCatalog.apply(customization, to: baseBlaster) }
    var activeFinish: GunsmithItem? { GunsmithCatalog.item(id: customization.finishId) }
    var activeBeam: GunsmithItem? { GunsmithCatalog.item(id: customization.beamId) }
    var activeCharm: GunsmithItem? { GunsmithCatalog.item(id: customization.charmId) }
    var activeTagCard: GunsmithItem? { GunsmithCatalog.item(id: customization.tagCardId) }
    var localRank: Int { leaderboard.first(where: { $0.isLocal })?.rank ?? 1 }
    var xpForNextLevel: Int { 150 + (level - 1) * 100 }
    var xpProgress: Double { min(1, max(0, Double(xp) / Double(max(1, xpForNextLevel)))) }
    var claimableSeasonCount: Int { SeasonPassCatalog.claimableCount(level: level, claimed: claimedSeasonTiers) }

    init() {
        let savedId = defaults.string(forKey: "lp_player_id")
        if let savedId = savedId, !savedId.isEmpty {
            self.playerId = savedId
        } else {
            let newId = String(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(8))
            defaults.set(newId, forKey: "lp_player_id")
            self.playerId = newId
        }
        load()
        ammoInMag = selectedBlaster.magazineSize
        syncLocalLeaderboard()
        fetchGlobalLeaderboard()
    }

    func load() {
        if let n = defaults.string(forKey: "lp_player_name"), !n.isEmpty { playerName = n }
        if let code = defaults.string(forKey: "lp_friend_code"), !code.isEmpty {
            myFriendCode = code
        } else {
            let alpha = Array("ABCDEFGHJKLMNPQRSTUVWXYZ23456789")
            let generated = String((0..<6).map { _ in alpha.randomElement()! })
            myFriendCode = generated
            defaults.set(generated, forKey: "lp_friend_code")
        }
        xp = defaults.integer(forKey: "lp_xp")
        level = max(1, defaults.integer(forKey: "lp_level"))
        totalWins = defaults.integer(forKey: "lp_wins")
        totalEliminations = defaults.integer(forKey: "lp_elims")
        lBucks = defaults.object(forKey: "lp_lbucks") as? Int ?? 250
        if let b = defaults.string(forKey: "lp_blaster") { selectedBlasterId = b }
        if let arr = defaults.stringArray(forKey: "lp_unlocked_blasters"), !arr.isEmpty {
            unlockedBlasterIds = Set(arr)
        }
        if let arr = defaults.stringArray(forKey: "lp_unlocked_cosmetics"), !arr.isEmpty {
            unlockedCosmetics = Set(arr).union(GunsmithCatalog.defaultUnlockedIds)
        }
        if let data = defaults.data(forKey: "lp_custom"), let c = try? JSONDecoder().decode(BlasterCustomization.self, from: data) {
            customization = c
        }
        if let arr = defaults.array(forKey: "lp_claimed_tiers") as? [Int] {
            claimedSeasonTiers = Set(arr)
        }
        if let arr = defaults.stringArray(forKey: "lp_boxes") {
            pendingLootBoxes = arr.compactMap { LootRarity(rawValue: $0) }
        }
        if let data = defaults.data(forKey: "lp_friends"), let f = try? JSONDecoder().decode([FriendItem].self, from: data) {
            friends = f
        }
        isDarkMode = defaults.object(forKey: "lp_dark_mode") as? Bool ?? true
        soundEnabled = defaults.object(forKey: "lp_sound") as? Bool ?? true
        hapticsEnabled = defaults.object(forKey: "lp_haptics") as? Bool ?? true
        cameraEnabled = defaults.object(forKey: "lp_camera") as? Bool ?? true
        gyroAimEnabled = defaults.object(forKey: "lp_gyro") as? Bool ?? true
        lowPowerMode = defaults.bool(forKey: "lp_low_power")
        equipFlashBang = defaults.object(forKey: "lp_eq_flash") as? Bool ?? true
        equipCooldownDevice = defaults.object(forKey: "lp_eq_cool") as? Bool ?? true
        let lastDaily = defaults.double(forKey: "lp_last_daily")
        dailyLoginAvailable = Date().timeIntervalSince1970 - lastDaily > 86400
    }

    func save() {
        defaults.set(playerName, forKey: "lp_player_name")
        defaults.set(xp, forKey: "lp_xp")
        defaults.set(level, forKey: "lp_level")
        defaults.set(totalWins, forKey: "lp_wins")
        defaults.set(totalEliminations, forKey: "lp_elims")
        defaults.set(lBucks, forKey: "lp_lbucks")
        defaults.set(selectedBlasterId, forKey: "lp_blaster")
        defaults.set(Array(unlockedBlasterIds), forKey: "lp_unlocked_blasters")
        defaults.set(Array(unlockedCosmetics), forKey: "lp_unlocked_cosmetics")
        if let data = try? JSONEncoder().encode(customization) { defaults.set(data, forKey: "lp_custom") }
        defaults.set(Array(claimedSeasonTiers), forKey: "lp_claimed_tiers")
        defaults.set(pendingLootBoxes.map { $0.rawValue }, forKey: "lp_boxes")
        if let data = try? JSONEncoder().encode(friends) { defaults.set(data, forKey: "lp_friends") }
        defaults.set(isDarkMode, forKey: "lp_dark_mode")
        defaults.set(soundEnabled, forKey: "lp_sound")
        defaults.set(hapticsEnabled, forKey: "lp_haptics")
        defaults.set(cameraEnabled, forKey: "lp_camera")
        defaults.set(gyroAimEnabled, forKey: "lp_gyro")
        defaults.set(lowPowerMode, forKey: "lp_low_power")
        defaults.set(equipFlashBang, forKey: "lp_eq_flash")
        defaults.set(equipCooldownDevice, forKey: "lp_eq_cool")
        syncLocalLeaderboard()
    }

    func sanitizePlayerName(_ raw: String) -> String {
        let cleaned = raw
            .replacingOccurrences(of: "\n", with: "")
            .replacingOccurrences(of: "\r", with: "")
            .replacingOccurrences(of: "\t", with: "")
            .replacingOccurrences(of: "<", with: "")
            .replacingOccurrences(of: ">", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return cleaned.isEmpty ? "مقاتل" : String(cleaned.prefix(16))
    }

    func fetchGlobalLeaderboard() {
        globalLeaderboardLoading = true
        globalLeaderboardError = nil
        let uid = playerId
        Task {
            do {
                let entries = try await FirebaseRestService.shared.fetchGlobalLeaderboard(localUserId: uid, limit: 50)
                await MainActor.run {
                    self.globalLeaderboard = entries
                    self.globalLeaderboardLoading = false
                    self.globalLeaderboardError = nil
                }
            } catch {
                await MainActor.run {
                    self.globalLeaderboardLoading = false
                    self.globalLeaderboardError = "تعذر تحميل قائمة المتصدرين العالمية (تحقق من الاتصال بالإنترنت)"
                }
            }
        }
    }

    func selectBlaster(_ id: String) {
        guard unlockedBlasterIds.contains(id) else {
            SoundEngine.shared.playUiDenied()
            showToast("افتح هذا السلاح من الصناديق أو تذكرة الموسم")
            return
        }
        selectedBlasterId = id
        ammoInMag = selectedBlaster.magazineSize
        isReloading = false
        heat = 0
        isOverheated = false
        SoundEngine.shared.playUiClick()
        save()
    }

    func equipAttachment(_ item: GunsmithItem) {
        guard GunsmithCatalog.isUnlocked(item, unlockedCosmetics: unlockedCosmetics, level: level) else {
            SoundEngine.shared.playUiDenied()
            showToast("يتطلب المستوى \(item.requiredLevel)")
            return
        }
        customization.set(item.id, for: item.slot)
        ammoInMag = selectedBlaster.magazineSize
        SoundEngine.shared.playUiConfirm()
        save()
    }

    @discardableResult
    func addXp(_ amount: Int) -> Bool {
        var remaining = xp + max(0, amount)
        var lv = level
        var leveledUp = false
        while remaining >= (150 + (lv - 1) * 100) {
            remaining -= (150 + (lv - 1) * 100)
            lv += 1
            leveledUp = true
        }
        xp = remaining
        level = lv
        save()
        return leveledUp
    }

    func claimDailyBox() {
        guard dailyLoginAvailable else { return }
        dailyLoginAvailable = false
        defaults.set(Date().timeIntervalSince1970, forKey: "lp_last_daily")
        pendingLootBoxes.append(.rare)
        lBucks += 100
        save()
        SoundEngine.shared.playUiConfirm()
        showToast("حصلت على صندوق يومي نادر + 100 عملة!")
    }

    func openNextBox(preferredRarity: LootRarity? = nil) {
        guard let idx = preferredRarity.flatMap({ r in pendingLootBoxes.firstIndex(of: r) }) ?? (pendingLootBoxes.isEmpty ? nil : 0) else { return }
        let rarity = pendingLootBoxes.remove(at: idx)
        let locked = LightWarsCatalog.blasters.filter { !unlockedBlasterIds.contains($0.id) && $0.rarity == rarity }
        let fallbackLocked = LightWarsCatalog.blasters.filter { !unlockedBlasterIds.contains($0.id) }
        let picked = locked.randomElement() ?? (rarity == .legendary || rarity == .epic ? fallbackLocked.randomElement() : nil)

        var xpBonus = 80
        var bucks = 60
        switch rarity {
        case .common: xpBonus = 80; bucks = 60
        case .rare: xpBonus = 150; bucks = 120
        case .epic: xpBonus = 260; bucks = 240
        case .legendary: xpBonus = 450; bucks = 500
        }

        var unlockedId: String? = nil
        var titleAr = "حزمة موارد \(rarity.labelAr)"
        var subtitleAr = "+\(xpBonus) خبرة • +\(bucks) L-Bucks"
        if let w = picked {
            unlockedBlasterIds.insert(w.id)
            unlockedId = w.id
            titleAr = "سلاح جديد: \(w.nameAr)!"
            subtitleAr = "فئة \(w.category.labelAr) • +\(xpBonus) خبرة"
        }
        lBucks += bucks
        _ = addXp(xpBonus)
        lastLootReward = LootBoxReward(rarity: rarity, titleAr: titleAr, subtitleAr: subtitleAr, xpBonus: xpBonus, lBucksBonus: bucks, unlockedBlasterId: unlockedId)
        SoundEngine.shared.playCrateOpen()
        save()
    }

    func claimSeasonTier(_ tier: SeasonPassTier) {
        guard level >= tier.requiredLevel, !claimedSeasonTiers.contains(tier.tier) else { return }
        claimedSeasonTiers.insert(tier.tier)
        if let box = tier.lootRarity { pendingLootBoxes.append(box) }
        if tier.xpBonus > 0 { _ = addXp(tier.xpBonus) }
        if let cid = tier.cosmeticId { unlockedCosmetics.insert(cid) }
        if let bid = tier.blasterId { unlockedBlasterIds.insert(bid) }
        flashCharges += tier.flashAdd
        cooldownCharges += tier.cooldownAdd
        save()
        SoundEngine.shared.playUiConfirm()
        showToast("تم استلام مكافأة المستوى \(tier.tier)!")
    }

    func addFriend(code: String, name: String) {
        let clean = code.uppercased().filter { $0.isLetter || $0.isNumber }.trimmingCharacters(in: .whitespacesAndNewlines)
        guard clean.count >= 4, clean != myFriendCode else {
            SoundEngine.shared.playUiDenied()
            showToast("أدخل كود صديق صحيح")
            return
        }
        guard !friends.contains(where: { $0.friendCode == clean }) else {
            SoundEngine.shared.playUiDenied()
            showToast("الصديق مضاف مسبقاً")
            return
        }
        let nm = sanitizePlayerName(name)
        friends.append(FriendItem(displayName: nm == "مقاتل" ? "لاعب \(clean.prefix(3))" : nm, friendCode: clean, level: 1, wins: 0))
        save()
        SoundEngine.shared.playUiConfirm()
        showToast("تمت إضافة الصديق!")
    }

    func removeFriend(_ friend: FriendItem) {
        friends.removeAll { $0.friendCode == friend.friendCode }
        save()
        SoundEngine.shared.playUiClick()
    }

    func syncLocalLeaderboard() {
        leaderboard = [
            LeaderboardEntry(id: playerId, name: playerName, level: level, xp: xp + (level - 1) * 150, wins: totalWins, eliminations: totalEliminations, isLocal: true)
        ] + friends.enumerated().map { idx, f in
            LeaderboardEntry(id: "f_\(idx)_\(f.friendCode)", name: f.displayName, level: f.level, xp: f.level * 140, wins: f.wins, eliminations: f.wins * 4)
        }
        leaderboard.sort { $0.xp > $1.xp }
        for i in leaderboard.indices {
            leaderboard[i].rank = i + 1
        }
    }

    func pushKillFeed(_ text: String, color: Color = Color(hex: 0xF5B700)) {
        killFeed.insert(KillFeedEntry(text: text, color: color), at: 0)
        if killFeed.count > 4 { killFeed.removeLast() }
    }

    func showToast(_ msg: String) {
        toastMessage = msg
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.4) { [weak self] in
            if self?.toastMessage == msg { self?.toastMessage = nil }
        }
    }

    func resetProgress() {
        let domain = Bundle.main.bundleIdentifier ?? "com.aistudio.lightwarslan.xktpqr"
        defaults.removePersistentDomain(forName: domain)
        xp = 0; level = 1; totalWins = 0; totalEliminations = 0; lBucks = 250
        selectedBlasterId = "viper"
        unlockedBlasterIds = LightWarsCatalog.starterIds
        customization = BlasterCustomization()
        unlockedCosmetics = GunsmithCatalog.defaultUnlockedIds
        claimedSeasonTiers = []
        pendingLootBoxes = [.common]
        dailyLoginAvailable = true
        friends = []
        save()
        SoundEngine.shared.playUiConfirm()
        showToast("تمت إعادة ضبط التقدم بنجاح")
    }
}

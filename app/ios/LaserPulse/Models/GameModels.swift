import Foundation
import SwiftUI
import UIKit

enum GameScreen: Equatable {
    case home
    case soloBattle
    case loadout
    case gunsmith
    case lanLobby
    case settings
}

enum GameMode: String, CaseIterable, Identifiable {
    case teams2v2 = "TEAMS_2V2"
    case freeForAll = "FREE_FOR_ALL"
    case teams3v3 = "TEAMS"

    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .teams2v2: return "فريق ضد فريق (2 ضد 2)"
        case .freeForAll: return "الطور الحر (حتى 8 لاعبين)"
        case .teams3v3: return "طور الفرق (3 ضد 3)"
        }
    }

    var maxPlayers: Int {
        switch self {
        case .teams2v2: return 4
        case .freeForAll: return 8
        case .teams3v3: return 6
        }
    }

    var isTeamMode: Bool {
        self != .freeForAll
    }
}

enum LootRarity: String, CaseIterable {
    case common = "COMMON"
    case rare = "RARE"
    case epic = "EPIC"
    case legendary = "LEGENDARY"

    var labelAr: String {
        switch self {
        case .common: return "عادي"
        case .rare: return "نادر"
        case .epic: return "ملحمي"
        case .legendary: return "أسطوري"
        }
    }

    var colorHex: UInt32 {
        switch self {
        case .common: return 0x9BB0D4
        case .rare: return 0x00D4FF
        case .epic: return 0xA855F7
        case .legendary: return 0xFFC83D
        }
    }

    var color: Color { Color(hex: colorHex) }
}

enum WeaponCategory: String, CaseIterable, Identifiable {
    case pistol = "PISTOL"
    case smg = "SMG"
    case rifle = "RIFLE"
    case shotgun = "SHOTGUN"
    case heavy = "HEAVY"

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

enum FireMode: String {
    case semi = "SEMI"
    case burst = "BURST"
    case auto = "AUTO"
    case shotgun = "SHOTGUN"
    case rocket = "ROCKET"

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

struct BlasterItem: Identifiable, Equatable {
    let id: String
    let nameAr: String
    let category: WeaponCategory
    let rarity: LootRarity
    var damage: Int
    var rpm: Int
    var magazineSize: Int
    var reloadSeconds: Double
    let fireMode: FireMode
    var heatPerShot: Float
    var coolRatePerSec: Float
    var beamColorHex: UInt32
    let pelletCount: Int
    var spreadRad: Float
    var recoilKick: Float
    let featureAr: String

    var fireInterval: TimeInterval {
        max(0.055, 60.0 / Double(max(1, rpm)))
    }
}

enum AttachmentSlot: String, CaseIterable, Identifiable {
    case optic = "OPTIC"
    case emitter = "EMITTER"
    case grip = "GRIP"
    case laser = "LASER"
    case cell = "CELL"
    case finish = "FINISH"
    case beam = "BEAM"
    case charm = "CHARM"
    case tagCard = "TAG_CARD"

    var id: String { rawValue }

    var labelAr: String {
        switch self {
        case .optic: return "المنظار"
        case .emitter: return "المشعّ / الكاتم"
        case .grip: return "المقبض"
        case .laser: return "وحدة الليزر"
        case .cell: return "خلية الطاقة"
        case .finish: return "التشطيب"
        case .beam: return "لون الشعاع"
        case .charm: return "التعليقة"
        case .tagCard: return "بطاقة التعريف"
        }
    }
}

struct GunsmithItem: Identifiable, Equatable {
    let id: String
    let slot: AttachmentSlot
    let nameAr: String
    let descAr: String
    let rarity: LootRarity
    var damageDelta: Int = 0
    var damagePercent: Float = 0
    var rpmDelta: Int = 0
    var magBonus: Int = 0
    var reloadMult: Double = 1.0
    var heatMult: Float = 1.0
    var coolBonus: Float = 0
    var spreadMult: Float = 1.0
    var recoilMult: Float = 1.0
    var colorHex: UInt32 = 0x1F2733
    var accentHex: UInt32 = 0xD99300
}

struct BlasterCustomization: Codable, Equatable {
    var opticId: String = "optic_iron"
    var emitterId: String = "emit_std"
    var gripId: String = "grip_std"
    var laserId: String = "laser_tac"
    var cellId: String = "cell_std"
    var finishId: String = "finish_ceramic"
    var beamId: String = "beam_alpha"
    var charmId: String = "charm_shield"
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

enum DroneClass: String, CaseIterable {
    case scout = "SCOUT"
    case assault = "ASSAULT"
    case striker = "STRIKER"
    case bulwark = "BULWARK"
    case hunter = "HUNTER"

    var labelAr: String {
        switch self {
        case .scout: return "كشّاف"
        case .assault: return "هجومي"
        case .striker: return "قنّاص"
        case .bulwark: return "مدرّع"
        case .hunter: return "صيّاد"
        }
    }

    var baseHp: Int {
        switch self {
        case .scout: return 70
        case .assault: return 110
        case .striker: return 95
        case .bulwark: return 145
        case .hunter: return 125
        }
    }

    var baseShieldHp: Int {
        self == .bulwark ? 95 : 0
    }

    var speedFactor: Float {
        switch self {
        case .scout: return 1.38
        case .assault: return 1.0
        case .striker: return 0.86
        case .bulwark: return 0.72
        case .hunter: return 1.24
        }
    }

    var fireDamage: Int {
        switch self {
        case .scout: return 8
        case .assault: return 12
        case .striker: return 20
        case .bulwark: return 14
        case .hunter: return 16
        }
    }

    var scoreValue: Int {
        switch self {
        case .scout: return 80
        case .assault: return 100
        case .striker: return 130
        case .bulwark: return 150
        case .hunter: return 165
        }
    }

    var lBucksDrop: Int {
        switch self {
        case .scout: return 10
        case .assault: return 14
        case .striker: return 18
        case .bulwark: return 22
        case .hunter: return 25
        }
    }

    var accentHex: UInt32 {
        switch self {
        case .scout: return 0x00E5FF
        case .assault: return 0xFF7A00
        case .striker: return 0xFF2A4F
        case .bulwark: return 0x22C574
        case .hunter: return 0xA855F7
        }
    }
}

struct BossSpec: Identifiable {
    let index: Int
    let waveTrigger: Int
    let nameAr: String
    let titleAr: String
    let hpBase: Int
    let shieldBase: Int
    let accentHex: UInt32
    let eyeHex: UInt32
    let lBucksReward: Int

    var id: Int { index }
}

enum SoloBossCatalog {
    static let standardMaxWave = 50
    static let overchargeMaxWave = 100

    static let bosses: [BossSpec] = [
        BossSpec(index: 1, waveTrigger: 5, nameAr: "الحارس الحديدي", titleAr: "درون حراسة ثقيل", hpBase: 480, shieldBase: 120, accentHex: 0xFF7A00, eyeHex: 0xFF2A4F, lBucksReward: 60),
        BossSpec(index: 2, waveTrigger: 10, nameAr: "سيل النار", titleAr: "قاذف دفعات متتابعة", hpBase: 620, shieldBase: 160, accentHex: 0xFF3B30, eyeHex: 0xFFD166, lBucksReward: 75),
        BossSpec(index: 3, waveTrigger: 15, nameAr: "المفجّر", titleAr: "مقاتلة قنابل بلازما", hpBase: 760, shieldBase: 180, accentHex: 0xF59E0B, eyeHex: 0xFF4D00, lBucksReward: 90),
        BossSpec(index: 4, waveTrigger: 20, nameAr: "درع العاصفة", titleAr: "زعيم مدرّع بحاجز طاقي", hpBase: 880, shieldBase: 260, accentHex: 0x10B981, eyeHex: 0x00F5D4, lBucksReward: 110),
        BossSpec(index: 5, waveTrigger: 25, nameAr: "شبح الرادار", titleAr: "صيّاد خفي سريع المراوغة", hpBase: 980, shieldBase: 220, accentHex: 0x06B6D4, eyeHex: 0x38BDF8, lBucksReward: 125),
        BossSpec(index: 6, waveTrigger: 30, nameAr: "صاعقة الجو", titleAr: "قنّاص عالي الجهد", hpBase: 1120, shieldBase: 240, accentHex: 0x3B82F6, eyeHex: 0xFFFFFF, lBucksReward: 140),
        BossSpec(index: 7, waveTrigger: 35, nameAr: "المخلب القرمزي", titleAr: "مهاجم مزدوج الفوهات", hpBase: 1280, shieldBase: 280, accentHex: 0xE11D48, eyeHex: 0xFFB703, lBucksReward: 160),
        BossSpec(index: 8, waveTrigger: 40, nameAr: "النسر الكاسر", titleAr: "منصة قصف جوي", hpBase: 1460, shieldBase: 320, accentHex: 0x8B5CF6, eyeHex: 0xFF2A6D, lBucksReward: 185),
        BossSpec(index: 9, waveTrigger: 45, nameAr: "القلعة الطائرة", titleAr: "طراد دروع متقدم", hpBase: 1680, shieldBase: 420, accentHex: 0x14B8A6, eyeHex: 0xFF9F1C, lBucksReward: 210),
        BossSpec(index: 10, waveTrigger: 50, nameAr: "القائد الأعلى", titleAr: "زعيم الموجة الخمسين", hpBase: 1950, shieldBase: 500, accentHex: 0xFFB800, eyeHex: 0xFF2A4F, lBucksReward: 260),
        BossSpec(index: 11, waveTrigger: 55, nameAr: "سيد الشحن الفائق", titleAr: "الزعيم الحادي عشر الأسطوري", hpBase: 2300, shieldBase: 620, accentHex: 0xD946EF, eyeHex: 0xFFFFFF, lBucksReward: 350)
    ]

    static func isBossWave(_ wave: Int) -> Bool {
        wave >= 5 && wave % 5 == 0
    }

    static func boss(forWave wave: Int) -> BossSpec {
        if wave <= 50 {
            let idx = min(max((wave / 5) - 1, 0), 9)
            return bosses[idx]
        }
        return bosses[10]
    }
}

enum RoomDropType: String {
    case patch = "PATCH"
    case lBucks = "L-Bucks"

    var colorHex: UInt32 {
        self == .patch ? 0x22C574 : 0xFFC83D
    }
}

enum BossCorePerk: String, CaseIterable, Identifiable {
    case firepower = "FIREPOWER"
    case visorShield = "VISOR_SHIELD"
    case rapidCool = "RAPID_COOL"
    case companionDrone = "COMPANION_DRONE"

    var id: String { rawValue }

    var titleAr: String {
        switch self {
        case .firepower: return "قوة نيران +20%"
        case .visorShield: return "درع الواجهة +40"
        case .rapidCool: return "تبريد وتلقيم أسرع"
        case .companionDrone: return "درون حليف"
        }
    }

    var descAr: String {
        switch self {
        case .firepower: return "يرفع ضرر كل طلقة في الجولة"
        case .visorShield: return "يزيد سعة الدرع ويسرّع شحنه"
        case .rapidCool: return "يخفض التلقيم والحرارة 25%"
        case .companionDrone: return "يطلق النار معك داخل الغرفة"
        }
    }

    var colorHex: UInt32 {
        switch self {
        case .firepower: return 0xFF6B00
        case .visorShield: return 0x00E5FF
        case .rapidCool: return 0x22C574
        case .companionDrone: return 0xFFC83D
        }
    }
}

struct RadarBlip: Identifiable {
    let id: String
    let relativeYaw: Float
    let colorHex: UInt32
    let isBoss: Bool
    let isDrop: Bool
}

enum PowerUpType: String, CaseIterable, Identifiable {
    case flashBang = "FLASH_BANG"
    case cooldown = "COOLDOWN"

    var id: String { rawValue }

    var labelAr: String {
        self == .flashBang ? "صاعقة" : "مبرد"
    }

    var colorHex: UInt32 {
        self == .flashBang ? 0xFFFFFF : 0x00E5FF
    }
}

enum LightWarsCatalog {
    static let blasters: [BlasterItem] = [
        BlasterItem(id: "viper", nameAr: "فايبر", category: .pistol, rarity: .common, damage: 25, rpm: 306, magazineSize: 17, reloadSeconds: 1.35, fireMode: .semi, heatPerShot: 0.06, coolRatePerSec: 0.34, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.008, recoilKick: 0.55, featureAr: "سلاح بداية متوازن بـ17 طلقة"),
        BlasterItem(id: "onyx", nameAr: "أونيكس", category: .pistol, rarity: .common, damage: 43, rpm: 170, magazineSize: 8, reloadSeconds: 1.45, fireMode: .semi, heatPerShot: 0.11, coolRatePerSec: 0.30, beamColorHex: 0xFFB703, pelletCount: 1, spreadRad: 0.006, recoilKick: 0.85, featureAr: "مسدس بضرر عالٍ للطلقات الدقيقة"),
        BlasterItem(id: "piranha", nameAr: "بيرانا", category: .pistol, rarity: .common, damage: 9, rpm: 870, magazineSize: 30, reloadSeconds: 1.60, fireMode: .auto, heatPerShot: 0.036, coolRatePerSec: 0.36, beamColorHex: 0xFFC857, pelletCount: 1, spreadRad: 0.022, recoilKick: 0.35, featureAr: "مسدس آلي سريع جداً"),
        BlasterItem(id: "volt", nameAr: "فولت", category: .pistol, rarity: .epic, damage: 58, rpm: 144, magazineSize: 6, reloadSeconds: 1.75, fireMode: .semi, heatPerShot: 0.15, coolRatePerSec: 0.28, beamColorHex: 0xFF9F1C, pelletCount: 1, spreadRad: 0.005, recoilKick: 1.0, featureAr: "ريفولفر ثقيل بـ6 طلقات قاتلة"),
        BlasterItem(id: "condor", nameAr: "كوندور", category: .pistol, rarity: .legendary, damage: 57, rpm: 131, magazineSize: 7, reloadSeconds: 1.80, fireMode: .semi, heatPerShot: 0.145, coolRatePerSec: 0.28, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.005, recoilKick: 1.1, featureAr: "ماغنوم أسطوري بقوة هائلة"),
        BlasterItem(id: "hornet", nameAr: "هورنت", category: .smg, rarity: .common, damage: 11, rpm: 698, magazineSize: 30, reloadSeconds: 1.70, fireMode: .auto, heatPerShot: 0.042, coolRatePerSec: 0.34, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.018, recoilKick: 0.38, featureAr: "رشاش خفيف سريع الحركة"),
        BlasterItem(id: "mongoose", nameAr: "مانغوس", category: .smg, rarity: .rare, damage: 12, rpm: 625, magazineSize: 30, reloadSeconds: 1.65, fireMode: .auto, heatPerShot: 0.045, coolRatePerSec: 0.35, beamColorHex: 0xFFCA3A, pelletCount: 1, spreadRad: 0.014, recoilKick: 0.42, featureAr: "رشاش تكتيكي بثبات ممتاز"),
        BlasterItem(id: "locust", nameAr: "لوكست", category: .smg, rarity: .rare, damage: 10, rpm: 750, magazineSize: 40, reloadSeconds: 1.85, fireMode: .auto, heatPerShot: 0.036, coolRatePerSec: 0.35, beamColorHex: 0xFFC857, pelletCount: 1, spreadRad: 0.020, recoilKick: 0.34, featureAr: "مخزن ضخم 40 طلقة"),
        BlasterItem(id: "mantis", nameAr: "مانتيس", category: .smg, rarity: .epic, damage: 9, rpm: 896, magazineSize: 32, reloadSeconds: 1.55, fireMode: .auto, heatPerShot: 0.034, coolRatePerSec: 0.38, beamColorHex: 0xFFE066, pelletCount: 1, spreadRad: 0.017, recoilKick: 0.32, featureAr: "أعلى سرعة في فئة الرشاشات"),
        BlasterItem(id: "gepard", nameAr: "غيبارد", category: .rifle, rarity: .common, damage: 13, rpm: 588, magazineSize: 30, reloadSeconds: 1.90, fireMode: .auto, heatPerShot: 0.050, coolRatePerSec: 0.30, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.012, recoilKick: 0.52, featureAr: "بندقية هجومية متوازنة"),
        BlasterItem(id: "stingray", nameAr: "ستينغراي", category: .rifle, rarity: .rare, damage: 14, rpm: 545, magazineSize: 30, reloadSeconds: 1.85, fireMode: .auto, heatPerShot: 0.052, coolRatePerSec: 0.31, beamColorHex: 0xFFC857, pelletCount: 1, spreadRad: 0.011, recoilKick: 0.50, featureAr: "دقة عالية وارتداد منخفض"),
        BlasterItem(id: "rattler", nameAr: "راتلر", category: .rifle, rarity: .rare, damage: 19, rpm: 480, magazineSize: 21, reloadSeconds: 1.80, fireMode: .burst, heatPerShot: 0.048, coolRatePerSec: 0.33, beamColorHex: 0xFFB703, pelletCount: 1, spreadRad: 0.008, recoilKick: 0.56, featureAr: "دفعات ثلاثية دقيقة"),
        BlasterItem(id: "kodiak", nameAr: "كودياك", category: .rifle, rarity: .rare, damage: 17, rpm: 451, magazineSize: 24, reloadSeconds: 1.95, fireMode: .auto, heatPerShot: 0.060, coolRatePerSec: 0.29, beamColorHex: 0xFFCA3A, pelletCount: 1, spreadRad: 0.010, recoilKick: 0.62, featureAr: "بندقية قتالية متينة"),
        BlasterItem(id: "osprey", nameAr: "أوسبري", category: .rifle, rarity: .epic, damage: 15, rpm: 522, magazineSize: 27, reloadSeconds: 1.85, fireMode: .auto, heatPerShot: 0.049, coolRatePerSec: 0.32, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.008, recoilKick: 0.44, featureAr: "بندقية كاتمة بثبات عالٍ"),
        BlasterItem(id: "bison", nameAr: "بايسون", category: .rifle, rarity: .epic, damage: 21, rpm: 368, magazineSize: 20, reloadSeconds: 2.00, fireMode: .auto, heatPerShot: 0.072, coolRatePerSec: 0.28, beamColorHex: 0xFF9F1C, pelletCount: 1, spreadRad: 0.009, recoilKick: 0.72, featureAr: "بندقية معركة ثقيلة"),
        BlasterItem(id: "caracal", nameAr: "كاراكال", category: .rifle, rarity: .legendary, damage: 18, rpm: 448, magazineSize: 23, reloadSeconds: 1.70, fireMode: .auto, heatPerShot: 0.052, coolRatePerSec: 0.33, beamColorHex: 0xFFE066, pelletCount: 1, spreadRad: 0.007, recoilKick: 0.46, featureAr: "بندقية نخبوية سرية"),
        BlasterItem(id: "longbow", nameAr: "لونغبو", category: .rifle, rarity: .epic, damage: 52, rpm: 150, magazineSize: 8, reloadSeconds: 2.10, fireMode: .semi, heatPerShot: 0.145, coolRatePerSec: 0.25, beamColorHex: 0xFFB703, pelletCount: 1, spreadRad: 0.003, recoilKick: 0.95, featureAr: "قناص تكتيكي دقيق"),
        BlasterItem(id: "kestrel", nameAr: "كيستريل", category: .rifle, rarity: .legendary, damage: 93, rpm: 80, magazineSize: 4, reloadSeconds: 2.35, fireMode: .semi, heatPerShot: 0.22, coolRatePerSec: 0.23, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.001, recoilKick: 1.25, featureAr: "قناصة أسطورية بضرر 93"),
        BlasterItem(id: "squall", nameAr: "سكوال", category: .shotgun, rarity: .rare, damage: 56, rpm: 143, magazineSize: 5, reloadSeconds: 2.10, fireMode: .shotgun, heatPerShot: 0.16, coolRatePerSec: 0.26, beamColorHex: 0xFF9F1C, pelletCount: 5, spreadRad: 0.055, recoilKick: 1.15, featureAr: "شوتقن 5 طلقات سريعة"),
        BlasterItem(id: "breaker", nameAr: "بريكر", category: .shotgun, rarity: .epic, damage: 77, rpm: 98, magazineSize: 4, reloadSeconds: 2.20, fireMode: .shotgun, heatPerShot: 0.20, coolRatePerSec: 0.25, beamColorHex: 0xFF8800, pelletCount: 6, spreadRad: 0.062, recoilKick: 1.25, featureAr: "شوتقن بمب أكشن"),
        BlasterItem(id: "warthog", nameAr: "وارثوغ", category: .shotgun, rarity: .epic, damage: 95, rpm: 168, magazineSize: 2, reloadSeconds: 1.75, fireMode: .shotgun, heatPerShot: 0.26, coolRatePerSec: 0.26, beamColorHex: 0xFF6B00, pelletCount: 7, spreadRad: 0.068, recoilKick: 1.40, featureAr: "شوتقن مزدوج السبطانة"),
        BlasterItem(id: "mammoth", nameAr: "ماموث", category: .heavy, rarity: .epic, damage: 16, rpm: 896, magazineSize: 46, reloadSeconds: 2.80, fireMode: .auto, heatPerShot: 0.025, coolRatePerSec: 0.28, beamColorHex: 0xFFD166, pelletCount: 1, spreadRad: 0.022, recoilKick: 0.45, featureAr: "رشاش ثقيل 46 طلقة"),
        BlasterItem(id: "havoc", nameAr: "هافوك", category: .heavy, rarity: .legendary, damage: 188, rpm: 22, magazineSize: 1, reloadSeconds: 2.60, fireMode: .rocket, heatPerShot: 0.42, coolRatePerSec: 0.22, beamColorHex: 0xFF4D00, pelletCount: 1, spreadRad: 0.002, recoilKick: 1.55, featureAr: "قاذف صواريخ أسطوري")
    ]

    static let starterIds: Set<String> = ["viper", "onyx"]

    static func blaster(byId id: String) -> BlasterItem {
        blasters.first { $0.id == id } ?? blasters[0]
    }
}

enum GunsmithCatalog {
    static let items: [GunsmithItem] = [
        // Optics
        GunsmithItem(id: "optic_iron", slot: .optic, nameAr: "نيشان قياسي", descAr: "رؤية مفتوحة متوازنة", rarity: .common),
        GunsmithItem(id: "optic_reddot", slot: .optic, nameAr: "نقطة حمراء", descAr: "دقة أوضح وسريعة", rarity: .common, spreadMult: 0.88, colorHex: 0xD31F3C),
        GunsmithItem(id: "optic_holo", slot: .optic, nameAr: "هولوغرافي", descAr: "إطار واسع مع ثبات", rarity: .rare, spreadMult: 0.80, recoilMult: 0.94, colorHex: 0x0088FF),
        GunsmithItem(id: "optic_scout", slot: .optic, nameAr: "قناص خفيف", descAr: "دقة بعيدة و+2 ضرر", rarity: .epic, damageDelta: 2, spreadMult: 0.72, colorHex: 0x6D28D9),
        GunsmithItem(id: "optic_thermal", slot: .optic, nameAr: "حراري تكتيكي", descAr: "رصد حاد و+3 ضرر", rarity: .legendary, damageDelta: 3, spreadMult: 0.65, recoilMult: 0.90, colorHex: 0xD99300),
        // Emitters
        GunsmithItem(id: "emit_std", slot: .emitter, nameAr: "فوهة قياسية", descAr: "أداء المصنع الأصلي", rarity: .common),
        GunsmithItem(id: "emit_focus", slot: .emitter, nameAr: "مكثف الطاقة", descAr: "+6% ضرر وحرارة أقل", rarity: .common, damagePercent: 0.06, heatMult: 0.95),
        GunsmithItem(id: "emit_suppress", slot: .emitter, nameAr: "مثبّت صوتي", descAr: "ارتداد وحرارة أقل", rarity: .rare, heatMult: 0.86, recoilMult: 0.84, colorHex: 0x0E9AA7),
        GunsmithItem(id: "emit_plasma", slot: .emitter, nameAr: "مضخّم بلازما", descAr: "+12% ضرر لكل طلقة", rarity: .epic, damagePercent: 0.12, heatMult: 0.96, colorHex: 0x7B3FE4),
        GunsmithItem(id: "emit_apex", slot: .emitter, nameAr: "فوهة أبيكس", descAr: "+16% ضرر وسرعة إطلاق", rarity: .legendary, damagePercent: 0.16, rpmDelta: 22, heatMult: 0.90, colorHex: 0xD99300),
        // Grips
        GunsmithItem(id: "grip_std", slot: .grip, nameAr: "مقبض قياسي", descAr: "تحكم أساسي", rarity: .common),
        GunsmithItem(id: "grip_rubber", slot: .grip, nameAr: "مقبض مطاطي", descAr: "ثبات أفضل", rarity: .common, recoilMult: 0.88, colorHex: 0x242934),
        GunsmithItem(id: "grip_angled", slot: .grip, nameAr: "مقبض مائل", descAr: "تلقيم أسرع 14%", rarity: .rare, reloadMult: 0.86, recoilMult: 0.90, colorHex: 0x0088FF),
        GunsmithItem(id: "grip_carbon", slot: .grip, nameAr: "مقبض كربوني", descAr: "تلقيم أسرع 22%", rarity: .epic, reloadMult: 0.78, recoilMult: 0.80, colorHex: 0xD31F3C),
        // Lasers
        GunsmithItem(id: "laser_off", slot: .laser, nameAr: "بدون ليزر", descAr: "بدون مؤشر", rarity: .common),
        GunsmithItem(id: "laser_tac", slot: .laser, nameAr: "ليزر تكتيكي", descAr: "دقة أعلى", rarity: .rare, spreadMult: 0.90, colorHex: 0x16A35B),
        GunsmithItem(id: "laser_lock", slot: .laser, nameAr: "قفل سريع", descAr: "سرعة وثبات للدفعات", rarity: .epic, rpmDelta: 18, spreadMult: 0.82, colorHex: 0xD31F3C),
        GunsmithItem(id: "laser_dual", slot: .laser, nameAr: "ليزر مزدوج", descAr: "شعاع مزدوج فائق الدقة", rarity: .legendary, spreadMult: 0.74, recoilMult: 0.88, colorHex: 0xD99300),
        // Energy Cells
        GunsmithItem(id: "cell_std", slot: .cell, nameAr: "خلية قياسية", descAr: "سعة قياسية", rarity: .common),
        GunsmithItem(id: "cell_ext", slot: .cell, nameAr: "خلية موسّعة", descAr: "+4 طلقات", rarity: .common, magBonus: 4, colorHex: 0x0088FF),
        GunsmithItem(id: "cell_cryo", slot: .cell, nameAr: "خلية مبردة", descAr: "تبريد فائق", rarity: .rare, heatMult: 0.82, coolBonus: 0.10, colorHex: 0x0E9AA7),
        GunsmithItem(id: "cell_overdrive", slot: .cell, nameAr: "أوفردرايف", descAr: "+6 طلقات وتبريد فائق", rarity: .legendary, magBonus: 6, heatMult: 0.85, coolBonus: 0.14, colorHex: 0xD99300),
        // Finishes
        GunsmithItem(id: "finish_factory", slot: .finish, nameAr: "المصنع", descAr: "رمادي صناعي", rarity: .common, colorHex: 0xE8E4DC, accentHex: 0x14171D),
        GunsmithItem(id: "finish_ceramic", slot: .finish, nameAr: "أبيض سيراميكي", descAr: "مستوحى من The Finals", rarity: .common, colorHex: 0xFAF8F4, accentHex: 0xD31F3C),
        GunsmithItem(id: "finish_carbon", slot: .finish, nameAr: "كربون ليلي", descAr: "مطفي داكن", rarity: .rare, colorHex: 0x1D222B, accentHex: 0x9BA5B6),
        GunsmithItem(id: "finish_titanium", slot: .finish, nameAr: "تيتانيوم ألفا", descAr: "أزرق معدني", rarity: .rare, colorHex: 0x0B2545, accentHex: 0x29A0FF),
        GunsmithItem(id: "finish_crimson", slot: .finish, nameAr: "قرمزي البث", descAr: "إصدار البطولة", rarity: .epic, colorHex: 0x4A0E17, accentHex: 0xFF3B52),
        GunsmithItem(id: "finish_gold", slot: .finish, nameAr: "ذهبي ملكي", descAr: "أسطوري الموسم 1", rarity: .legendary, colorHex: 0x2B2110, accentHex: 0xF5B700),
        // Beams
        GunsmithItem(id: "beam_gold", slot: .beam, nameAr: "ذهبي", descAr: "شعاع قياسي", rarity: .common, colorHex: 0xFFD166),
        GunsmithItem(id: "beam_alpha", slot: .beam, nameAr: "أزرق ألفا", descAr: "أزرق ساطع", rarity: .common, colorHex: 0x00D4FF),
        GunsmithItem(id: "beam_crimson", slot: .beam, nameAr: "قرمزي برافو", descAr: "أحمر حاد", rarity: .rare, colorHex: 0xFF3B52),
        GunsmithItem(id: "beam_emerald", slot: .beam, nameAr: "زمردي", descAr: "أخضر طاقي", rarity: .rare, colorHex: 0x22C574),
        GunsmithItem(id: "beam_plasma", slot: .beam, nameAr: "بنفسجي", descAr: "بلازما مكثفة", rarity: .epic, colorHex: 0xA855F7),
        GunsmithItem(id: "beam_hyper", slot: .beam, nameAr: "أبيض ليزري", descAr: "نقي فائق الوضوح", rarity: .legendary, colorHex: 0xFFFFFF),
        // Charms
        GunsmithItem(id: "charm_none", slot: .charm, nameAr: "بدون تعليقة", descAr: "مظهر نظيف", rarity: .common),
        GunsmithItem(id: "charm_shield", slot: .charm, nameAr: "درع ألفا", descAr: "تعليقة تكتيكية", rarity: .common, colorHex: 0x0088FF),
        GunsmithItem(id: "charm_bolt", slot: .charm, nameAr: "صاعقة", descAr: "شارة السرعة", rarity: .rare, colorHex: 0xF5B700),
        GunsmithItem(id: "charm_star", slot: .charm, nameAr: "نجمة القناص", descAr: "دقة عالية", rarity: .epic, colorHex: 0xD31F3C),
        GunsmithItem(id: "charm_crown", slot: .charm, nameAr: "تاج البطل", descAr: "لمتصدري المواجهات", rarity: .legendary, colorHex: 0xF5B700),
        // Tag Cards
        GunsmithItem(id: "card_broadcast", slot: .tagCard, nameAr: "بث الصناعي", descAr: "هوية الموسم 1", rarity: .common, colorHex: 0x14171D, accentHex: 0xD31F3C),
        GunsmithItem(id: "card_alpha", slot: .tagCard, nameAr: "فرقة ألفا", descAr: "شارة زرقاء", rarity: .common, colorHex: 0x0B2545, accentHex: 0x29A0FF)
    ]

    static func items(for slot: AttachmentSlot) -> [GunsmithItem] {
        items.filter { $0.slot == slot }
    }

    static func item(byId id: String) -> GunsmithItem? {
        items.first { $0.id == id }
    }

    static func applyCustomization(base: BlasterItem, custom: BlasterCustomization) -> BlasterItem {
        let mods: [GunsmithItem] = [
            item(byId: custom.opticId),
            item(byId: custom.emitterId),
            item(byId: custom.gripId),
            item(byId: custom.laserId),
            item(byId: custom.cellId)
        ].compactMap { $0 }

        var result = base
        let flatDmg = mods.reduce(0) { $0 + $1.damageDelta }
        let pctDmg = mods.reduce(Float(0)) { $0 + $1.damagePercent }
        result.damage = max(base.damage, Int((Float(base.damage + flatDmg) * (1.0 + pctDmg)).rounded()))
        result.rpm = min(1200, max(base.rpm, base.rpm + mods.reduce(0) { $0 + $1.rpmDelta }))
        if base.fireMode != .rocket {
            result.magazineSize = max(1, base.magazineSize + mods.reduce(0) { $0 + $1.magBonus })
        }
        let reloadMult = max(0.65, min(1.0, mods.reduce(1.0) { $0 * $1.reloadMult }))
        result.reloadSeconds = max(0.65, base.reloadSeconds * reloadMult)
        let heatMult = max(Float(0.55), min(Float(1.0), mods.reduce(Float(1.0)) { $0 * $1.heatMult }))
        result.heatPerShot = max(0.015, base.heatPerShot * heatMult)
        result.coolRatePerSec = max(base.coolRatePerSec, base.coolRatePerSec + mods.reduce(Float(0)) { $0 + $1.coolBonus })
        let spreadMult = max(Float(0.45), min(Float(1.0), mods.reduce(Float(1.0)) { $0 * $1.spreadMult }))
        result.spreadRad = max(0.001, base.spreadRad * spreadMult)
        let recoilMult = max(Float(0.55), min(Float(1.0), mods.reduce(Float(1.0)) { $0 * $1.recoilMult }))
        result.recoilKick = max(0.18, base.recoilKick * recoilMult)
        if let beam = item(byId: custom.beamId), beam.id != "beam_gold" {
            result.beamColorHex = beam.colorHex
        }
        return result
    }
}

final class GameStore: ObservableObject {
    static let developerCreditAr = "بشار فواز الهذلي"
    static let brandNameAr = "نبض الليزر"

    @Published var screen: GameScreen = .home
    @Published var playerName: String {
        didSet { UserDefaults.standard.set(playerName, forKey: "lp_player_name") }
    }
    @Published var selectedBlasterId: String {
        didSet { UserDefaults.standard.set(selectedBlasterId, forKey: "lp_blaster_id") }
    }
    @Published var customization: BlasterCustomization {
        didSet {
            if let data = try? JSONEncoder().encode(customization) {
                UserDefaults.standard.set(data, forKey: "lp_customization")
            }
        }
    }
    @Published var lBucks: Int {
        didSet { UserDefaults.standard.set(lBucks, forKey: "lp_lbucks") }
    }
    @Published var totalEliminations: Int {
        didSet { UserDefaults.standard.set(totalEliminations, forKey: "lp_elims") }
    }
    @Published var unlockedBlasterIds: Set<String>
    @Published var soundEnabled: Bool = true
    @Published var hapticsEnabled: Bool = true

    var equippedBlaster: BlasterItem {
        GunsmithCatalog.applyCustomization(
            base: LightWarsCatalog.blaster(byId: selectedBlasterId),
            custom: customization
        )
    }

    init() {
        self.playerName = UserDefaults.standard.string(forKey: "lp_player_name") ?? "مقاتل-iOS"
        self.selectedBlasterId = UserDefaults.standard.string(forKey: "lp_blaster_id") ?? "viper"
        if let data = UserDefaults.standard.data(forKey: "lp_customization"),
           let decoded = try? JSONDecoder().decode(BlasterCustomization.self, from: data) {
            self.customization = decoded
        } else {
            self.customization = BlasterCustomization()
        }
        self.lBucks = UserDefaults.standard.integer(forKey: "lp_lbucks")
        self.totalEliminations = UserDefaults.standard.integer(forKey: "lp_elims")
        // فتح الأسلحة الرئيسية للتجربة المستقلة مع بقاء خيار "أسلحتي"
        self.unlockedBlasterIds = Set(LightWarsCatalog.blasters.map { $0.id })
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

extension UIColor {
    convenience init(hex: UInt32, alpha: CGFloat = 1.0) {
        let r = CGFloat((hex >> 16) & 0xFF) / 255.0
        let g = CGFloat((hex >> 8) & 0xFF) / 255.0
        let b = CGFloat(hex & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b, alpha: alpha)
    }
}

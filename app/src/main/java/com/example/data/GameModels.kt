package com.example.data

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class GameScreen {
    HOME,
    SOLO_BATTLE,
    HOST_LOBBY,
    JOIN_LOBBY,
    LAN_BATTLE,
    MATCH_RESULT,
    LOADOUT,
    GUNSMITH,
    SEASON_PASS,
    LOOT_BOXES,
    LEADERBOARD,
    FRIENDS,
    SETTINGS
}

enum class GameMode(val labelAr: String, val maxPlayers: Int) {
    SOLO("لعب فردي", 1),
    TEAMS_2V2("فريق ضد فريق (2 ضد 2)", 4),
    FREE_FOR_ALL("الطور الحر (حتى 8 لاعبين)", 8),
    TEAMS("طور الفرق (3 ضد 3)", 6);

    val isTeamMode: Boolean get() = this == TEAMS || this == TEAMS_2V2
}

enum class Team(val labelAr: String, val colorHex: Long) {
    ALPHA("ألفا", 0xFF00F0FF),
    BRAVO("برافو", 0xFFFF2A6D),
    NONE("مستقل", 0xFFFFB800);

    val color: Color get() = Color(colorHex)
}

enum class LootRarity(val labelAr: String, val colorHex: Long, val weight: Int) {
    COMMON("عادي", 0xFF9BB0D4, 48),
    RARE("نادر", 0xFF00F0FF, 30),
    EPIC("ملحمي", 0xFF9D4EDD, 15),
    LEGENDARY("أسطوري", 0xFFFFB800, 7);

    val color: Color get() = Color(colorHex)
}

enum class WeaponCategory(val labelAr: String) {
    PISTOL("مسدسات"),
    SMG("رشاشات خفيفة"),
    RIFLE("بنادق وقناصات"),
    SHOTGUN("شوتقن"),
    HEAVY("أسلحة ثقيلة")
}

enum class FireMode(val labelAr: String) {
    SEMI("نصف آلي"),
    BURST("دفعات ثلاثية"),
    AUTO("آلي كامل"),
    SHOTGUN("شوتقن"),
    ROCKET("صواريخ")
}

enum class WeaponVisualType {
    VIPER_PISTOL,
    ONYX_PISTOL,
    VOLT_REVOLVER,
    CONDOR_MAGNUM,
    PIRANHA_AUTO_PISTOL,
    HORNET_SMG,
    LOCUST_SMG,
    MANTIS_SMG,
    MONGOOSE_SMG,
    GEPARD_RIFLE,
    STINGRAY_RIFLE,
    RATTLER_BURST,
    KODIAK_RIFLE,
    OSPREY_SUPPRESSED,
    BISON_BATTLE,
    LONGBOW_DMR,
    KESTREL_SNIPER,
    CARACAL_CLASSIFIED,
    BREAKER_PUMP,
    SQUALL_AUTO_SHOTGUN,
    WARTHOG_DOUBLE,
    MAMMOTH_LMG,
    HAVOC_ROCKET
}

enum class PowerUpType(
    val labelAr: String,
    val shortLabelAr: String,
    val descAr: String,
    val defaultCharges: Int,
    val colorHex: Long,
    val cooldownMs: Long
) {
    FLASH_BANG(
        "قنبلة صاعقة",
        "صاعقة",
        "تعمي شاشات الخصوم وتشل الدرونات مؤقتاً",
        2,
        0xFFFFFFFF,
        6500
    ),
    COOLDOWN(
        "مبرد السلاح",
        "مبرد",
        "يبرد السلاح ويعيد تعبئة المخزن فوراً",
        2,
        0xFF00F0FF,
        4500
    );

    val color: Color get() = Color(colorHex)
}

enum class BlasterSoundType {
    PISTOL,
    SMG,
    RIFLE,
    SHOTGUN,
    SNIPER,
    HEAVY,
    ROCKET
}

data class BlasterLoadoutItem(
    val id: String,
    val nameAr: String,
    val category: WeaponCategory,
    val rarity: LootRarity,
    val damage: Int,
    val rpm: Int,
    val magazineSize: Int,
    val reloadMs: Long,
    val fireMode: FireMode,
    val visualType: WeaponVisualType,
    val heatPerShot: Float,
    val coolRatePerSec: Float,
    val soundType: BlasterSoundType,
    val bulletColorHex: Long,
    val pelletCount: Int = 1,
    val spreadNorm: Float = 0.008f,
    val recoilKickAmount: Float = 0.7f,
    val featureAr: String = ""
) {
    val fireRateMs: Long get() = (60_000L / rpm.coerceAtLeast(1)).coerceAtLeast(55L)
    val beamColorHex: Long get() = bulletColorHex
    val beamColor: Color get() = Color(bulletColorHex)
}

data class PlayerState(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "مقاتل",
    val rank: Int = 1,
    val team: Team = Team.NONE,
    val hp: Int = 500,
    val maxHp: Int = 500,
    val score: Int = 0,
    val eliminations: Int = 0,
    val deaths: Int = 0,
    val isHost: Boolean = false,
    val isEliminated: Boolean = false,
    val respawnRemainingSec: Int = 0,
    val isFlashed: Boolean = false,
    val flashUntilMs: Long = 0L,
    val blasterId: String = "viper",
    val laserColorHex: Long = 0xFFFFD166,
    val lastHitTimeMs: Long = 0L,
    val slotNumber: Int = 1,
    val outfitSigCompact: String = "",
    val poseX: Float = 0f,
    val poseY: Float = 0f,
    val poseZ: Float = 0f,
    val headingDeg: Float = 0f,
    val trackingModeName: String = ""
)

data class LeaderboardEntry(
    val id: String,
    val name: String,
    val rank: Int,
    val level: Int,
    val xp: Int,
    val wins: Int,
    val eliminations: Int,
    val isLocal: Boolean = false
)

data class FriendItem(
    val friendUid: String,
    val displayName: String,
    val friendCode: String,
    val level: Int,
    val wins: Int
)

data class DiscoveredRoom(
    val hostName: String,
    val hostIp: String,
    val port: Int,
    val roomCode: String,
    val mode: GameMode,
    val playerCount: Int,
    val maxPlayers: Int,
    val isStarted: Boolean,
    val lastSeenMs: Long
)

data class MatchConfig(
    val mode: GameMode = GameMode.TEAMS,
    val durationSec: Int = 180,
    val maxHp: Int = 500,
    val friendlyFire: Boolean = false,
    val respawnSec: Int = 4
) {
    val maxPlayers: Int get() = mode.maxPlayers
}

data class KillFeedEntry(
    val id: Long,
    val text: String,
    val colorHex: Long,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * مقذوف رصاص حقيقي (أو قذيفة صاروخية لـ Havoc) يتحرك من فوهة السلاح نحو نقطة التصويب.
 */
data class BulletProjectile(
    val id: Long,
    val startXNorm: Float,
    val startYNorm: Float,
    val targetXNorm: Float,
    val targetYNorm: Float,
    val progress: Float = 0f,
    val speedPerSec: Float = 4.6f,
    val isRocket: Boolean = false,
    val isPellet: Boolean = false,
    val isEnemy: Boolean = false,
    val enemyDamage: Int = 0,
    val colorHex: Long = 0xFFFFD166,
    val sizeDp: Float = 4.5f,
    val didHit: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * أثر ارتطام الرصاصة أو انفجار الصاروخ في نقطة الإصابة.
 */
data class ImpactEffect(
    val id: Long,
    val xNorm: Float,
    val yNorm: Float,
    val isExplosion: Boolean = false,
    val isHitTarget: Boolean = false,
    val colorHex: Long = 0xFFFFD166,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class FloatingHitText(
    val id: Long,
    val text: String,
    val xNorm: Float,
    val yNorm: Float,
    val colorHex: Long,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * فئات الدرونات الخمس المستوحاة من Light Wars AR داخل الغرفة ثلاثية الأبعاد بزاوية 360°.
 */
enum class DroneClass(
    val labelAr: String,
    val baseHp: Int,
    val baseShieldHp: Int,
    val speedFactor: Float,
    val fireDamage: Int,
    val fireRateMs: Long,
    val scoreValue: Int,
    val lBucksDrop: Int,
    val accentColorHex: Long
) {
    SCOUT("كشّاف", 70, 0, 1.38f, 8, 2500L, 80, 10, 0xFF00E5FF),
    ASSAULT("هجومي", 110, 0, 1.0f, 12, 2100L, 100, 14, 0xFFFF7A00),
    STRIKER("قنّاص", 95, 0, 0.86f, 20, 3100L, 130, 18, 0xFFFF2A4F),
    BULWARK("مدرّع", 145, 95, 0.72f, 14, 2400L, 150, 22, 0xFF22C574),
    HUNTER("صيّاد", 125, 0, 1.24f, 16, 1950L, 165, 25, 0xFFA855F7)
}

data class BossSpec(
    val index: Int,
    val waveTrigger: Int,
    val nameAr: String,
    val titleAr: String,
    val hpBase: Int,
    val shieldBase: Int,
    val accentColorHex: Long,
    val eyeColorHex: Long,
    val lBucksReward: Int
)

/**
 * كتالوج الزعماء الـ 11 المستوحى من Light Wars AR (يبدأ أول زعيم في الموجة 5).
 */
object SoloBossCatalog {
    const val STANDARD_MAX_WAVE = 50
    const val OVERCHARGE_MAX_WAVE = 100

    val bosses: List<BossSpec> = listOf(
        BossSpec(1, 5, "الحارس الحديدي", "درون حراسة ثقيل", 480, 120, 0xFFFF7A00, 0xFFFF2A4F, 60),
        BossSpec(2, 10, "سيل النار", "قاذف دفعات متتابعة", 620, 160, 0xFFFF3B30, 0xFFFFD166, 75),
        BossSpec(3, 15, "المفجّر", "مقاتلة قنابل بلازما", 760, 180, 0xFFF59E0B, 0xFFFF4D00, 90),
        BossSpec(4, 20, "درع العاصفة", "زعيم مدرّع بحاجز طاقي", 880, 260, 0xFF10B981, 0xFF00F5D4, 110),
        BossSpec(5, 25, "شبح الرادار", "صيّاد خفي سريع المراوغة", 980, 220, 0xFF06B6D4, 0xFF38BDF8, 125),
        BossSpec(6, 30, "صاعقة الجو", "قنّاص عالي الجهد", 1120, 240, 0xFF3B82F6, 0xFFFFFFFF, 140),
        BossSpec(7, 35, "المخلب القرمزي", "مهاجم مزدوج الفوهات", 1280, 280, 0xFFE11D48, 0xFFFFB703, 160),
        BossSpec(8, 40, "النسر الكاسر", "منصة قصف جوي", 1460, 320, 0xFF8B5CF6, 0xFFFF2A6D, 185),
        BossSpec(9, 45, "القلعة الطائرة", "طراد دروع متقدم", 1680, 420, 0xFF14B8A6, 0xFFFF9F1C, 210),
        BossSpec(10, 50, "القائد الأعلى", "زعيم الموجة الخمسين", 1950, 500, 0xFFFFB800, 0xFFFF2A4F, 260),
        BossSpec(11, 55, "سيد الشحن الفائق", "الزعيم الحادي عشر الأسطوري", 2300, 620, 0xFFD946EF, 0xFFFFFFFF, 350)
    )

    fun isBossWave(wave: Int): Boolean = wave >= 5 && wave % 5 == 0

    fun bossForWave(wave: Int): BossSpec {
        if (wave <= 50) {
            val idx = ((wave / 5) - 1).coerceIn(0, 9)
            return bosses[idx]
        }
        return bosses[10]
    }
}

enum class RoomDropType(val labelAr: String, val colorHex: Long) {
    PATCH("PATCH", 0xFF22C574),
    L_BUCKS("L-Bucks", 0xFFFFC83D)
}

/**
 * إسقاط ثلاثي الأبعاد حقيقي في الغرفة (PATCH للعلاج أو عملة L-Bucks) قابل للتصويب أو اللمس.
 */
data class RoomDrop(
    val id: Long,
    val type: RoomDropType,
    val amount: Int,
    val worldX: Float, // زاوية 360° (-π..+π)
    val worldY: Float,
    val zDepth: Float,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = System.currentTimeMillis() + 14_000L,
    val screenXNorm: Float = 0.5f,
    val screenYNorm: Float = 0.5f,
    val screenScale: Float = 1f,
    val inView: Boolean = false
)

/**
 * مزايا نواة الزعيم (Boss-Core Perks) بعد هزيمة أي زعيم في الموجات 5، 10، 15...
 */
enum class BossCorePerk(
    val titleAr: String,
    val descAr: String,
    val colorHex: Long
) {
    FIREPOWER("قوة نيران +20%", "يزيد ضرر كل طلقة في هذه الجولة", 0xFFFF6B00),
    VISOR_SHIELD("درع الواجهة +40", "يرفع سعة الدرع ويسرّع إعادة شحنه", 0xFF00E5FF),
    RAPID_COOL("تبريد وتلقيم أسرع", "يخفض وقت التلقيم وحرارة السلاح 25%", 0xFF22C574),
    COMPANION_DRONE("درون حليف", "يطلق النار معك تلقائياً داخل الغرفة", 0xFFFFC83D)
}

/**
 * درون ثلاثي الأبعاد داخل فضاء الغرفة الكامل 360° (World Space) مع إسقاط منظوري حسب العمق وزاوية دوران الكاميرا.
 */
data class DroneTarget(
    val id: Long,
    val worldX: Float, // زاوية سمت 360° بالراديان (-π .. +π)
    val worldY: Float, // -0.40 .. +0.30 (أعلى/أسفل الغرفة)
    val zDepth: Float, // 0.30 (بعيد) .. 1.05 (قريب جداً)
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val bankAngle: Float = 0f,
    val pitchAngle: Float = 0f,
    val hp: Int,
    val maxHp: Int,
    val isBoss: Boolean = false,
    val hitFlashUntilMs: Long = 0L,
    val stunnedUntilMs: Long = 0L,
    val attackingUntilMs: Long = 0L,
    val dodgingUntilMs: Long = 0L,
    val hitWallFlashUntilMs: Long = 0L,
    val aimedHoldMs: Long = 0L,
    val phase: Float = 0f,
    val screenXNorm: Float = 0.5f,
    val screenYNorm: Float = 0.42f,
    val floorScreenXNorm: Float = 0.5f,
    val floorScreenYNorm: Float = 0.85f,
    val altitudeRatio: Float = 0.5f,
    val screenScale: Float = 1f,
    val inView: Boolean = true,
    val droneClass: DroneClass = DroneClass.ASSAULT,
    val bossIndex: Int = 0,
    val bossNameAr: String = "",
    val shieldHp: Int = 0,
    val maxShieldHp: Int = 0
)

/**
 * حطام درون مدمر يسقط بالجاذبية ويدور ثلاثي الأبعاد حتى يصطدم بأرضية الغرفة وينفجر.
 */
data class DroneWreck(
    val id: Long,
    val worldX: Float,
    val worldY: Float,
    val zDepth: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val rotationDeg: Float = 0f,
    val spinSpeedDeg: Float = 260f,
    val isBoss: Boolean = false,
    val screenXNorm: Float = 0.5f,
    val screenYNorm: Float = 0.45f,
    val floorScreenXNorm: Float = 0.5f,
    val floorScreenYNorm: Float = 0.85f,
    val screenScale: Float = 1f,
    val inView: Boolean = true
)

/**
 * موقع لاعب خصم افتراضي في فضاء الغرفة للشبكة المحلية (مع كشف اللون المباشر من الكاميرا).
 */
data class LanRoomMarker(
    val playerId: String,
    val worldX: Float,
    val worldY: Float,
    val zDepth: Float,
    val screenXNorm: Float = 0.5f,
    val screenYNorm: Float = 0.45f,
    val screenScale: Float = 1f,
    val inView: Boolean = true
)

/**
 * حالة التصويب الحقيقية عبر الكاميرا في الغرفة (للتصويب على أشخاص حقيقيين وكشف الحواجز).
 */
enum class ReticleTargetStatus {
    NO_TARGET,      // لا يوجد شخص تحت النقطة المركزية
    BLOCKED_COVER,  // حاجز مادي (جدار/كنبة/طاولة/وسادة/يد) يحجب الشخص عند نقطة التصويب
    BODY_LOCKED,    // النقطة المركزية مصوبة مباشرة على جسد خصم حقيقي مكشوف
    HEAD_LOCKED     // النقطة المركزية مصوبة مباشرة على رأس خصم حقيقي (ضرر 1.35x)
}

data class PersonSightResult(
    val status: ReticleTargetStatus = ReticleTargetStatus.NO_TARGET,
    val boxLeftNorm: Float = 0f,
    val boxTopNorm: Float = 0f,
    val boxRightNorm: Float = 0f,
    val boxBottomNorm: Float = 0f,
    val hasBox: Boolean = false,
    val isHeadshot: Boolean = false,
    val visibilityScore: Float = 0f,
    val detectedTeamColor: Team? = null,
    val liveOutfitSigCompact: String = "",
    val matchedSlotNumber: Int = 0
)

data class LootBoxReward(
    val rarity: LootRarity,
    val titleAr: String,
    val subtitleAr: String,
    val xpBonus: Int = 0,
    val flashBangBonus: Int = 0,
    val cooldownBonus: Int = 0,
    val unlockedBlasterId: String? = null
)

data class MatchResultSummary(
    val mode: GameMode,
    val victory: Boolean,
    val winningLabelAr: String,
    val players: List<PlayerState>,
    val localPlayerId: String,
    val xpEarned: Int,
    val lootBoxEarnedRarity: LootRarity?,
    val soloWaveReached: Int = 0,
    val soloScore: Int = 0,
    val leveledUp: Boolean = false
)

/**
 * قاعدة بيانات أسلحة Light Wars AR الرسمية الكاملة (الموسم الأول — 23 سلاحاً)
 * بأرقام الضرر، معدل الإطلاق (RPM)، سعة المخزن، نمط الإطلاق، والتفاصيل الفعلية.
 * أسلحة البداية المجانية: فايبر وأونيكس.
 */
object LightWarsCatalog {
    val blasters = listOf(
        // === المسدسات (5) ===
        BlasterLoadoutItem(
            id = "viper", nameAr = "فايبر", category = WeaponCategory.PISTOL, rarity = LootRarity.COMMON,
            damage = 25, rpm = 306, magazineSize = 17, reloadMs = 1350, fireMode = FireMode.SEMI,
            visualType = WeaponVisualType.VIPER_PISTOL, heatPerShot = 0.06f, coolRatePerSec = 0.34f,
            soundType = BlasterSoundType.PISTOL, bulletColorHex = 0xFFFFD166, recoilKickAmount = 0.55f,
            featureAr = "سلاح بداية متوازن بمخزن 17 طلقة"
        ),
        BlasterLoadoutItem(
            id = "onyx", nameAr = "أونيكس", category = WeaponCategory.PISTOL, rarity = LootRarity.COMMON,
            damage = 43, rpm = 170, magazineSize = 8, reloadMs = 1450, fireMode = FireMode.SEMI,
            visualType = WeaponVisualType.ONYX_PISTOL, heatPerShot = 0.11f, coolRatePerSec = 0.30f,
            soundType = BlasterSoundType.PISTOL, bulletColorHex = 0xFFFFB703, recoilKickAmount = 0.85f,
            featureAr = "سلاح بداية بضرر عالٍ للطلقات الدقيقة"
        ),
        BlasterLoadoutItem(
            id = "piranha", nameAr = "بيرانا", category = WeaponCategory.PISTOL, rarity = LootRarity.COMMON,
            damage = 9, rpm = 870, magazineSize = 30, reloadMs = 1600, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.PIRANHA_AUTO_PISTOL, heatPerShot = 0.036f, coolRatePerSec = 0.36f,
            soundType = BlasterSoundType.SMG, bulletColorHex = 0xFFFFC857, spreadNorm = 0.022f, recoilKickAmount = 0.35f,
            featureAr = "مسدس آلي سريع جداً للمسافات القريبة"
        ),
        BlasterLoadoutItem(
            id = "volt", nameAr = "فولت", category = WeaponCategory.PISTOL, rarity = LootRarity.EPIC,
            damage = 58, rpm = 144, magazineSize = 6, reloadMs = 1750, fireMode = FireMode.SEMI,
            visualType = WeaponVisualType.VOLT_REVOLVER, heatPerShot = 0.15f, coolRatePerSec = 0.28f,
            soundType = BlasterSoundType.SNIPER, bulletColorHex = 0xFFFF9F1C, recoilKickAmount = 1.0f,
            featureAr = "مسدس ثقيل بـ 6 طلقات قاتلة"
        ),
        BlasterLoadoutItem(
            id = "condor", nameAr = "كوندور", category = WeaponCategory.PISTOL, rarity = LootRarity.LEGENDARY,
            damage = 57, rpm = 131, magazineSize = 7, reloadMs = 1800, fireMode = FireMode.SEMI,
            visualType = WeaponVisualType.CONDOR_MAGNUM, heatPerShot = 0.145f, coolRatePerSec = 0.28f,
            soundType = BlasterSoundType.HEAVY, bulletColorHex = 0xFFFFD166, recoilKickAmount = 1.1f,
            featureAr = "ماغنوم أسطوري بقوة ارتداد وضربة هائلة"
        ),

        // === الرشاشات الخفيفة (4) ===
        BlasterLoadoutItem(
            id = "hornet", nameAr = "هورنت", category = WeaponCategory.SMG, rarity = LootRarity.COMMON,
            damage = 11, rpm = 698, magazineSize = 30, reloadMs = 1700, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.HORNET_SMG, heatPerShot = 0.042f, coolRatePerSec = 0.34f,
            soundType = BlasterSoundType.SMG, bulletColorHex = 0xFFFFD166, spreadNorm = 0.018f, recoilKickAmount = 0.38f,
            featureAr = "رشاش خفيف سريع الحركة والتوجيه"
        ),
        BlasterLoadoutItem(
            id = "mongoose", nameAr = "مانغوس", category = WeaponCategory.SMG, rarity = LootRarity.RARE,
            damage = 12, rpm = 625, magazineSize = 30, reloadMs = 1650, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.MONGOOSE_SMG, heatPerShot = 0.045f, coolRatePerSec = 0.35f,
            soundType = BlasterSoundType.SMG, bulletColorHex = 0xFFFFCA3A, spreadNorm = 0.014f, recoilKickAmount = 0.42f,
            featureAr = "رشاش تكتيكي بثبات ممتاز"
        ),
        BlasterLoadoutItem(
            id = "locust", nameAr = "لوكست", category = WeaponCategory.SMG, rarity = LootRarity.RARE,
            damage = 10, rpm = 750, magazineSize = 40, reloadMs = 1850, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.LOCUST_SMG, heatPerShot = 0.036f, coolRatePerSec = 0.35f,
            soundType = BlasterSoundType.SMG, bulletColorHex = 0xFFFFC857, spreadNorm = 0.020f, recoilKickAmount = 0.34f,
            featureAr = "مخزن ضخم 40 طلقة لإمطار الدرونات"
        ),
        BlasterLoadoutItem(
            id = "mantis", nameAr = "مانتيس", category = WeaponCategory.SMG, rarity = LootRarity.EPIC,
            damage = 9, rpm = 896, magazineSize = 32, reloadMs = 1550, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.MANTIS_SMG, heatPerShot = 0.034f, coolRatePerSec = 0.38f,
            soundType = BlasterSoundType.SMG, bulletColorHex = 0xFFFFE066, spreadNorm = 0.017f, recoilKickAmount = 0.32f,
            featureAr = "أعلى سرعة إطلاق في فئة الرشاشات"
        ),

        // === البنادق والقناصات (9) ===
        BlasterLoadoutItem(
            id = "gepard", nameAr = "غيبارد", category = WeaponCategory.RIFLE, rarity = LootRarity.COMMON,
            damage = 13, rpm = 588, magazineSize = 30, reloadMs = 1900, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.GEPARD_RIFLE, heatPerShot = 0.050f, coolRatePerSec = 0.30f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFFD166, spreadNorm = 0.012f, recoilKickAmount = 0.52f,
            featureAr = "بندقية هجومية متوازنة لجميع المسافات"
        ),
        BlasterLoadoutItem(
            id = "stingray", nameAr = "ستينغراي", category = WeaponCategory.RIFLE, rarity = LootRarity.RARE,
            damage = 14, rpm = 545, magazineSize = 30, reloadMs = 1850, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.STINGRAY_RIFLE, heatPerShot = 0.052f, coolRatePerSec = 0.31f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFFC857, spreadNorm = 0.011f, recoilKickAmount = 0.50f,
            featureAr = "بندقية حديثة بدقة عالية وارتداد منخفض"
        ),
        BlasterLoadoutItem(
            id = "rattler", nameAr = "راتلر", category = WeaponCategory.RIFLE, rarity = LootRarity.RARE,
            damage = 19, rpm = 480, magazineSize = 21, reloadMs = 1800, fireMode = FireMode.BURST,
            visualType = WeaponVisualType.RATTLER_BURST, heatPerShot = 0.048f, coolRatePerSec = 0.33f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFFB703, spreadNorm = 0.008f, recoilKickAmount = 0.56f,
            featureAr = "بندقية دفعات ثلاثية (3 طلقات بالضغطة)"
        ),
        BlasterLoadoutItem(
            id = "kodiak", nameAr = "كودياك", category = WeaponCategory.RIFLE, rarity = LootRarity.RARE,
            damage = 17, rpm = 451, magazineSize = 24, reloadMs = 1950, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.KODIAK_RIFLE, heatPerShot = 0.060f, coolRatePerSec = 0.29f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFFCA3A, spreadNorm = 0.010f, recoilKickAmount = 0.62f,
            featureAr = "بندقية قتالية متينة بضرر مركز"
        ),
        BlasterLoadoutItem(
            id = "osprey", nameAr = "أوسبري", category = WeaponCategory.RIFLE, rarity = LootRarity.EPIC,
            damage = 15, rpm = 522, magazineSize = 27, reloadMs = 1850, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.OSPREY_SUPPRESSED, heatPerShot = 0.049f, coolRatePerSec = 0.32f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFFD166, spreadNorm = 0.008f, recoilKickAmount = 0.44f,
            featureAr = "بندقية كاتمة بدقة عالية وثبات"
        ),
        BlasterLoadoutItem(
            id = "bison", nameAr = "بايسون", category = WeaponCategory.RIFLE, rarity = LootRarity.EPIC,
            damage = 21, rpm = 368, magazineSize = 20, reloadMs = 2000, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.BISON_BATTLE, heatPerShot = 0.072f, coolRatePerSec = 0.28f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFF9F1C, spreadNorm = 0.009f, recoilKickAmount = 0.72f,
            featureAr = "بندقية معركة ثقيلة العيار"
        ),
        BlasterLoadoutItem(
            id = "caracal", nameAr = "كاراكال", category = WeaponCategory.RIFLE, rarity = LootRarity.LEGENDARY,
            damage = 18, rpm = 448, magazineSize = 23, reloadMs = 1700, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.CARACAL_CLASSIFIED, heatPerShot = 0.052f, coolRatePerSec = 0.33f,
            soundType = BlasterSoundType.RIFLE, bulletColorHex = 0xFFFFE066, spreadNorm = 0.007f, recoilKickAmount = 0.46f,
            featureAr = "بندقية نخبوية سرية فائقة التوازن"
        ),
        BlasterLoadoutItem(
            id = "longbow", nameAr = "لونغبو", category = WeaponCategory.RIFLE, rarity = LootRarity.EPIC,
            damage = 52, rpm = 150, magazineSize = 8, reloadMs = 2100, fireMode = FireMode.SEMI,
            visualType = WeaponVisualType.LONGBOW_DMR, heatPerShot = 0.145f, coolRatePerSec = 0.25f,
            soundType = BlasterSoundType.SNIPER, bulletColorHex = 0xFFFFB703, spreadNorm = 0.003f, recoilKickAmount = 0.95f,
            featureAr = "بندقية قناص تكتيكي بدقة إصابة عالية"
        ),
        BlasterLoadoutItem(
            id = "kestrel", nameAr = "كيستريل", category = WeaponCategory.RIFLE, rarity = LootRarity.LEGENDARY,
            damage = 93, rpm = 80, magazineSize = 4, reloadMs = 2350, fireMode = FireMode.SEMI,
            visualType = WeaponVisualType.KESTREL_SNIPER, heatPerShot = 0.22f, coolRatePerSec = 0.23f,
            soundType = BlasterSoundType.SNIPER, bulletColorHex = 0xFFFFD166, spreadNorm = 0.001f, recoilKickAmount = 1.25f,
            featureAr = "قناصة أسطورية بضرر مدمر 93 للطلقة"
        ),

        // === الشوتقن (3) ===
        BlasterLoadoutItem(
            id = "squall", nameAr = "سكوال", category = WeaponCategory.SHOTGUN, rarity = LootRarity.RARE,
            damage = 56, rpm = 143, magazineSize = 5, reloadMs = 2100, fireMode = FireMode.SHOTGUN,
            visualType = WeaponVisualType.SQUALL_AUTO_SHOTGUN, heatPerShot = 0.16f, coolRatePerSec = 0.26f,
            soundType = BlasterSoundType.SHOTGUN, bulletColorHex = 0xFFFF9F1C, pelletCount = 5, spreadNorm = 0.055f, recoilKickAmount = 1.15f,
            featureAr = "شوتقن 5 طلقات سريعة للغرف الضيقة"
        ),
        BlasterLoadoutItem(
            id = "breaker", nameAr = "بريكر", category = WeaponCategory.SHOTGUN, rarity = LootRarity.EPIC,
            damage = 77, rpm = 98, magazineSize = 4, reloadMs = 2200, fireMode = FireMode.SHOTGUN,
            visualType = WeaponVisualType.BREAKER_PUMP, heatPerShot = 0.20f, coolRatePerSec = 0.25f,
            soundType = BlasterSoundType.SHOTGUN, bulletColorHex = 0xFFFF8800, pelletCount = 6, spreadNorm = 0.062f, recoilKickAmount = 1.25f,
            featureAr = "شوتقن بمب أكشن بقوة اقتحام عالية"
        ),
        BlasterLoadoutItem(
            id = "warthog", nameAr = "وارثوغ", category = WeaponCategory.SHOTGUN, rarity = LootRarity.EPIC,
            damage = 95, rpm = 168, magazineSize = 2, reloadMs = 1750, fireMode = FireMode.SHOTGUN,
            visualType = WeaponVisualType.WARTHOG_DOUBLE, heatPerShot = 0.26f, coolRatePerSec = 0.26f,
            soundType = BlasterSoundType.SHOTGUN, bulletColorHex = 0xFFFF6B00, pelletCount = 7, spreadNorm = 0.068f, recoilKickAmount = 1.4f,
            featureAr = "شوتقن مزدوج السبطانة بضرر 95"
        ),

        // === الأسلحة الثقيلة (2) ===
        BlasterLoadoutItem(
            id = "mammoth", nameAr = "ماموث", category = WeaponCategory.HEAVY, rarity = LootRarity.EPIC,
            damage = 16, rpm = 896, magazineSize = 46, reloadMs = 2800, fireMode = FireMode.AUTO,
            visualType = WeaponVisualType.MAMMOTH_LMG, heatPerShot = 0.025f, coolRatePerSec = 0.28f,
            soundType = BlasterSoundType.HEAVY, bulletColorHex = 0xFFFFD166, spreadNorm = 0.022f, recoilKickAmount = 0.45f,
            featureAr = "رشاش ثقيل 46 طلقة بمعدل 896 طلقة/دقيقة"
        ),
        BlasterLoadoutItem(
            id = "havoc", nameAr = "هافوك", category = WeaponCategory.HEAVY, rarity = LootRarity.LEGENDARY,
            damage = 188, rpm = 22, magazineSize = 1, reloadMs = 2600, fireMode = FireMode.ROCKET,
            visualType = WeaponVisualType.HAVOC_ROCKET, heatPerShot = 0.42f, coolRatePerSec = 0.22f,
            soundType = BlasterSoundType.ROCKET, bulletColorHex = 0xFFFF4D00, pelletCount = 1, spreadNorm = 0.002f, recoilKickAmount = 1.55f,
            featureAr = "قاذف صواريخ أسطوري بضرر 188 وانفجار"
        )
    )

    val validBlasterIds = blasters.map { it.id }.toSet()
    val starterBlasterIds = setOf("viper", "onyx")

    fun blasterById(id: String): BlasterLoadoutItem = blasters.find { it.id == id } ?: blasters.first()

    fun rollRarity(): LootRarity {
        val total = LootRarity.entries.sumOf { it.weight }
        var pick = (0 until total).random()
        for (r in LootRarity.entries) {
            if (pick < r.weight) return r
            pick -= r.weight
        }
        return LootRarity.COMMON
    }
}

data class GameUiState(
    val screen: GameScreen = GameScreen.HOME,
    val playerId: String = "",
    val playerName: String = "مقاتل",
    val xp: Int = 0,
    val level: Int = 1,
    val rank: Int = 1,
    val totalWins: Int = 0,
    val totalEliminations: Int = 0,
    val selectedBlasterId: String = "viper",
    val unlockedBlasterIds: Set<String> = LightWarsCatalog.starterBlasterIds,
    val customization: BlasterCustomization = BlasterCustomization(),
    val unlockedCosmetics: Set<String> = GunsmithCatalog.defaultUnlockedIds,
    val claimedSeasonTiers: Set<Int> = emptySet(),
    val equipFlashBang: Boolean = true,
    val equipCooldownDevice: Boolean = true,
    val extraFlashBangCharges: Int = 0,
    val extraCooldownCharges: Int = 0,
    val pendingLootBoxes: List<LootRarity> = listOf(LootRarity.COMMON),
    val dailyLoginAvailable: Boolean = true,
    val leaderboard: List<LeaderboardEntry> = emptyList(),

    // الحساب والسحابة والأصدقاء والمتصدرين (اللعب يبقى 100% محلياً عبر الشبكة المحلية!)
    val hasCompletedAuthChoice: Boolean = false,
    val isGoogleSignedIn: Boolean = false,
    val authLoading: Boolean = false,
    val authEmail: String? = null,
    val authPhotoUrl: String? = null,
    val authErrorMessage: String? = null,
    val myFriendCode: String = "",
    val globalLeaderboard: List<LeaderboardEntry> = emptyList(),
    val globalLeaderboardLoading: Boolean = false,
    val globalLeaderboardError: String? = null,
    val friends: List<FriendItem> = emptyList(),
    val friendsLoading: Boolean = false,

    // الإعدادات والأداء للأجهزة الضعيفة
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val cameraEnabled: Boolean = true,
    val gyroAimEnabled: Boolean = true,
    val darkModeEnabled: Boolean = false,
    val lowPowerMode: Boolean = false,
    val isLowEndDevice: Boolean = false,
    val pulseTestActive: Boolean = false,

    // حالة السلاح والرصاص والمخزن والواجهة
    val ammoInMag: Int = 17,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val heat: Float = 0f,
    val isOverheated: Boolean = false,
    val recoilKick: Float = 0f,
    val muzzleFlashAlpha: Float = 0f,
    val powerUpCharges: Map<PowerUpType, Int> = PowerUpType.entries.associateWith { it.defaultCharges },
    val powerUpCooldownUntil: Map<PowerUpType, Long> = emptyMap(),
    val activeBullets: List<BulletProjectile> = emptyList(),
    val activeImpacts: List<ImpactEffect> = emptyList(),
    val floatingTexts: List<FloatingHitText> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val cameraColorDetectedTeam: Team? = null,
    val damageFlashAlpha: Float = 0f,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerIsKill: Boolean = false,
    val countdownValue: Int = 0,

    // توجيه كاميرا الغرفة ثلاثية الأبعاد (من مستشعر الدوران الأفقي الحقيقي أو السحب)
    val roomYaw: Float = 0f,
    val roomPitch: Float = 0f,
    val aimedDroneId: Long? = null,
    val aimedLanEnemyId: String? = null,
    val aimedLanSlotNumber: Int = 0,
    val personSight: PersonSightResult = PersonSightResult(),
    val trackingModeName: String = "CREATIVE_SPECTRUM_IFF",
    val trackingModeBadgeAr: String = "ابتكار: بصمة الطيف",
    val hasRearFlash: Boolean = false,
    val hitConfirmChannelAr: String = "وميض شاشة + نبضة صوتية",
    val hitBeaconAlpha: Float = 0f,
    val outfitCaptured: Boolean = false,
    val latestLiveOutfitSig: String = "",

    // الطور الفردي (درونات ثلاثية الأبعاد داخل الغرفة الكاملة 360°)
    val soloWave: Int = 1,
    val soloScore: Int = 0,
    val soloHp: Int = 200,
    val soloMaxHp: Int = 200,
    val soloTimeRemainingSec: Int = 180,
    val soloDrones: List<DroneTarget> = emptyList(),
    val activeWrecks: List<DroneWreck> = emptyList(),
    val soloBossActive: Boolean = false,
    val lBucks: Int = 0,
    val visorShield: Int = 100,
    val visorShieldMax: Int = 100,
    val soloDrops: List<RoomDrop> = emptyList(),
    val pendingBossCoreChoices: List<BossCorePerk> = emptyList(),
    val activeBossCorePerks: List<BossCorePerk> = emptyList(),
    val soloOverchargeWave: Boolean = false,
    val helperDroneActive: Boolean = false,
    val helperDroneWorldX: Float = -0.36f,
    val helperDroneWorldY: Float = -0.10f,
    val helperDroneScreenX: Float = 0.22f,
    val helperDroneScreenY: Float = 0.36f,
    val helperDroneInView: Boolean = false,
    val lastHitTakenMs: Long = 0L,

    // الشبكة المحلية
    val isHosting: Boolean = false,
    val isConnectedToHost: Boolean = false,
    val connectionStatusMessage: String? = null,
    val hostIp: String = "",
    val roomCode: String = "",
    val discoveredRooms: List<DiscoveredRoom> = emptyList(),
    val matchConfig: MatchConfig = MatchConfig(),
    val lanPlayers: List<PlayerState> = emptyList(),
    val lanRoomMarkers: List<LanRoomMarker> = emptyList(),
    val lanTimeRemainingSec: Int = 180,
    val lanStatusBanner: String? = null,

    // فتح الصندوق
    val lastLootReward: LootBoxReward? = null,
    val isOpeningLootBox: Boolean = false,
    val openingBoxRarity: LootRarity = LootRarity.COMMON,

    // نتيجة الجولة والإشعارات
    val lastMatchResult: MatchResultSummary? = null,
    val toastMessage: String? = null
) {
    val baseSelectedBlaster: BlasterLoadoutItem get() = LightWarsCatalog.blasterById(selectedBlasterId)
    val selectedBlaster: BlasterLoadoutItem
        get() = GunsmithCatalog.applyCustomization(baseSelectedBlaster, customization)
    val activeFinish: GunsmithItem? get() = GunsmithCatalog.itemById(customization.finishId)
    val activeBeam: GunsmithItem? get() = GunsmithCatalog.itemById(customization.beamId)
    val activeCharm: GunsmithItem? get() = GunsmithCatalog.itemById(customization.charmId)
    val activeTagCard: GunsmithItem? get() = GunsmithCatalog.itemById(customization.tagCardId)
    val claimableSeasonRewards: Int get() = SeasonPassCatalog.claimableCount(level, claimedSeasonTiers)
    val localLanPlayer: PlayerState? get() = lanPlayers.find { it.id == playerId }
    val alphaScore: Int get() = lanPlayers.filter { it.team == Team.ALPHA }.sumOf { it.eliminations }
    val bravoScore: Int get() = lanPlayers.filter { it.team == Team.BRAVO }.sumOf { it.eliminations }
    val xpForNextLevel: Int get() = 150 + (level - 1) * 100
    val xpProgress: Float get() = (xp.toFloat() / xpForNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f)
}

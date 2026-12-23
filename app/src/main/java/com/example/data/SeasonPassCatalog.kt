package com.example.data

enum class SeasonRewardType {
    LOOT_BOX,
    XP_BOOST,
    GADGET_CHARGE,
    COSMETIC_ITEM,
    BLASTER_UNLOCK
}

data class SeasonPassTier(
    val tier: Int,
    val requiredLevel: Int,
    val titleAr: String,
    val subtitleAr: String,
    val rarity: LootRarity,
    val rewardType: SeasonRewardType,
    val lootRarity: LootRarity? = null,
    val xpBonus: Int = 0,
    val flashChargesAdd: Int = 0,
    val cooldownChargesAdd: Int = 0,
    val cosmeticItemId: String? = null,
    val blasterId: String? = null
)

/**
 * تذكرة الموسم الأول المستوحاة من Shaka Pass في Light Wars AR:
 * 12 مستوى من المكافآت الحقيقية (صناديق، شحنات، أسلحة، إكسسوارات، تشطيبات، وبطاقات تعريف).
 */
object SeasonPassCatalog {
    const val SEASON_TITLE_AR = "تذكرة الموسم الأول"
    const val SEASON_SUBTITLE_AR = "الموسم الافتتاحي • 12 مستوى مكافآت مجانية"

    val tiers: List<SeasonPassTier> = listOf(
        SeasonPassTier(
            tier = 1,
            requiredLevel = 1,
            titleAr = "صندوق إمداد ترحيبي",
            subtitleAr = "صندوق عادي جاهز للاستلام الفوري",
            rarity = LootRarity.COMMON,
            rewardType = SeasonRewardType.LOOT_BOX,
            lootRarity = LootRarity.COMMON
        ),
        SeasonPassTier(
            tier = 2,
            requiredLevel = 2,
            titleAr = "نقطة حمراء + ليزر",
            subtitleAr = "منظار نقطة حمراء لزيادة الدقة",
            rarity = LootRarity.COMMON,
            rewardType = SeasonRewardType.COSMETIC_ITEM,
            cosmeticItemId = "optic_reddot"
        ),
        SeasonPassTier(
            tier = 3,
            requiredLevel = 3,
            titleAr = "سلاح: هورنت SMG",
            subtitleAr = "فتح رشاش هورنت الخفيف في الترسانة",
            rarity = LootRarity.RARE,
            rewardType = SeasonRewardType.BLASTER_UNLOCK,
            blasterId = "hornet"
        ),
        SeasonPassTier(
            tier = 4,
            requiredLevel = 4,
            titleAr = "حزمة شحنات تكتيكية",
            subtitleAr = "+1 قنبلة صاعقة و +1 مبرد سلاح",
            rarity = LootRarity.RARE,
            rewardType = SeasonRewardType.GADGET_CHARGE,
            flashChargesAdd = 1,
            cooldownChargesAdd = 1
        ),
        SeasonPassTier(
            tier = 5,
            requiredLevel = 5,
            titleAr = "صندوق نادر",
            subtitleAr = "فرصة عالية لفتح أسلحة نادرة وملحمية",
            rarity = LootRarity.RARE,
            rewardType = SeasonRewardType.LOOT_BOX,
            lootRarity = LootRarity.RARE
        ),
        SeasonPassTier(
            tier = 6,
            requiredLevel = 6,
            titleAr = "طلاء: قرمزي البث",
            subtitleAr = "تشطيب حصري للموسم الأول",
            rarity = LootRarity.EPIC,
            rewardType = SeasonRewardType.COSMETIC_ITEM,
            cosmeticItemId = "finish_crimson"
        ),
        SeasonPassTier(
            tier = 7,
            requiredLevel = 7,
            titleAr = "دفعة خبرة +250",
            subtitleAr = "تسرّع تقدمك نحو المستويات الأسطورية",
            rarity = LootRarity.RARE,
            rewardType = SeasonRewardType.XP_BOOST,
            xpBonus = 250
        ),
        SeasonPassTier(
            tier = 8,
            requiredLevel = 8,
            titleAr = "تعليقة: تاج البطل",
            subtitleAr = "تعليقة أسطورية لسلاحك في البطولة",
            rarity = LootRarity.LEGENDARY,
            rewardType = SeasonRewardType.COSMETIC_ITEM,
            cosmeticItemId = "charm_crown"
        ),
        SeasonPassTier(
            tier = 9,
            requiredLevel = 9,
            titleAr = "صندوق ملحمي",
            subtitleAr = "يضمن مكافأة من فئة ملحمي أو أعلى",
            rarity = LootRarity.EPIC,
            rewardType = SeasonRewardType.LOOT_BOX,
            lootRarity = LootRarity.EPIC
        ),
        SeasonPassTier(
            tier = 10,
            requiredLevel = 10,
            titleAr = "طلاء: ذهبي ملكي",
            subtitleAr = "أفخم تشطيب معدني للموسم الأول",
            rarity = LootRarity.LEGENDARY,
            rewardType = SeasonRewardType.COSMETIC_ITEM,
            cosmeticItemId = "finish_gold"
        ),
        SeasonPassTier(
            tier = 11,
            requiredLevel = 11,
            titleAr = "سلاح: ستينغراي",
            subtitleAr = "بندقية حديثة بدقة وثبات استثنائي",
            rarity = LootRarity.EPIC,
            rewardType = SeasonRewardType.BLASTER_UNLOCK,
            blasterId = "stingray"
        ),
        SeasonPassTier(
            tier = 12,
            requiredLevel = 12,
            titleAr = "صندوق أسطوري + بطاقة البطل",
            subtitleAr = "أعلى جائزة في الموسم الأول بالكامل",
            rarity = LootRarity.LEGENDARY,
            rewardType = SeasonRewardType.LOOT_BOX,
            lootRarity = LootRarity.LEGENDARY,
            cosmeticItemId = "card_champion"
        )
    )

    fun claimableCount(level: Int, claimedTiers: Set<Int>): Int {
        return tiers.count { level >= it.requiredLevel && it.tier !in claimedTiers }
    }
}

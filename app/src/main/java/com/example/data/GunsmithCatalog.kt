package com.example.data

import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * خانات تعديل السلاح والزينة المستوحاة مباشرة من Light Wars AR:
 * مناظير، فوهات مشعّة، مقابض، ليزر، خلايا طاقة، تشطيبات، أشعة طاقة، تعليقات، وبطاقات تعريف.
 */
enum class AttachmentSlot(val labelAr: String, val shortAr: String) {
    OPTIC("المناظير", "منظار"),
    EMITTER("المشعّات والفوهات", "مشعّ"),
    GRIP("المقابض", "مقبض"),
    LASER("وحدة الليزر", "ليزر"),
    CELL("خلايا الطاقة", "خلية"),
    FINISH("التشطيبات والألوان", "طلاء"),
    BEAM("شعاع الطاقة", "شعاع"),
    CHARM("التعليقات", "تعليقة"),
    TAG_CARD("بطاقة التعريف", "بطاقة")
}

data class GunsmithItem(
    val id: String,
    val slot: AttachmentSlot,
    val nameAr: String,
    val descAr: String,
    val rarity: LootRarity = LootRarity.COMMON,
    val defaultUnlocked: Boolean = false,
    val requiredLevel: Int = 1,
    val damageDelta: Int = 0,
    val damagePercent: Float = 0f,
    val rpmDelta: Int = 0,
    val magBonus: Int = 0,
    val reloadMultiplier: Float = 1f,
    val heatMultiplier: Float = 1f,
    val coolBonus: Float = 0f,
    val spreadMultiplier: Float = 1f,
    val recoilMultiplier: Float = 1f,
    val colorHex: Long = 0xFF14171D,
    val accentHex: Long = 0xFFD99300
) {
    val color: Color get() = Color(colorHex)
    val accent: Color get() = Color(accentHex)

    val statSummaryAr: String
        get() {
            val parts = mutableListOf<String>()
            if (damageDelta > 0) parts += "+$damageDelta ضرر"
            if (damagePercent > 0f) parts += "+${(damagePercent * 100).roundToInt()}% ضرر"
            if (rpmDelta > 0) parts += "+$rpmDelta سرعة"
            if (magBonus > 0) parts += "+$magBonus طلقة"
            if (reloadMultiplier < 0.99f) parts += "-${((1f - reloadMultiplier) * 100).roundToInt()}% تلقيم"
            if (heatMultiplier < 0.99f) parts += "-${((1f - heatMultiplier) * 100).roundToInt()}% حرارة"
            if (coolBonus > 0f) parts += "+${(coolBonus * 100).roundToInt()}% تبريد"
            if (spreadMultiplier < 0.99f) parts += "+${((1f - spreadMultiplier) * 100).roundToInt()}% دقة"
            if (recoilMultiplier < 0.99f) parts += "-${((1f - recoilMultiplier) * 100).roundToInt()}% ارتداد"
            return if (parts.isNotEmpty()) parts.joinToString(" • ") else descAr
        }
}

data class BlasterCustomization(
    val opticId: String = "optic_iron",
    val emitterId: String = "emit_std",
    val gripId: String = "grip_std",
    val laserId: String = "laser_off",
    val cellId: String = "cell_std",
    val finishId: String = "finish_factory",
    val beamId: String = "beam_gold",
    val charmId: String = "charm_none",
    val tagCardId: String = "card_broadcast"
) {
    fun idForSlot(slot: AttachmentSlot): String = when (slot) {
        AttachmentSlot.OPTIC -> opticId
        AttachmentSlot.EMITTER -> emitterId
        AttachmentSlot.GRIP -> gripId
        AttachmentSlot.LASER -> laserId
        AttachmentSlot.CELL -> cellId
        AttachmentSlot.FINISH -> finishId
        AttachmentSlot.BEAM -> beamId
        AttachmentSlot.CHARM -> charmId
        AttachmentSlot.TAG_CARD -> tagCardId
    }

    fun withSlot(slot: AttachmentSlot, itemId: String): BlasterCustomization = when (slot) {
        AttachmentSlot.OPTIC -> copy(opticId = itemId)
        AttachmentSlot.EMITTER -> copy(emitterId = itemId)
        AttachmentSlot.GRIP -> copy(gripId = itemId)
        AttachmentSlot.LASER -> copy(laserId = itemId)
        AttachmentSlot.CELL -> copy(cellId = itemId)
        AttachmentSlot.FINISH -> copy(finishId = itemId)
        AttachmentSlot.BEAM -> copy(beamId = itemId)
        AttachmentSlot.CHARM -> copy(charmId = itemId)
        AttachmentSlot.TAG_CARD -> copy(tagCardId = itemId)
    }

    fun toJson(): String = JSONObject().apply {
        put("optic", opticId)
        put("emitter", emitterId)
        put("grip", gripId)
        put("laser", laserId)
        put("cell", cellId)
        put("finish", finishId)
        put("beam", beamId)
        put("charm", charmId)
        put("card", tagCardId)
    }.toString()

    companion object {
        fun fromJson(raw: String?): BlasterCustomization {
            if (raw.isNullOrBlank()) return BlasterCustomization()
            return try {
                val o = JSONObject(raw)
                BlasterCustomization(
                    opticId = o.optString("optic", "optic_iron"),
                    emitterId = o.optString("emitter", "emit_std"),
                    gripId = o.optString("grip", "grip_std"),
                    laserId = o.optString("laser", "laser_off"),
                    cellId = o.optString("cell", "cell_std"),
                    finishId = o.optString("finish", "finish_factory"),
                    beamId = o.optString("beam", "beam_gold"),
                    charmId = o.optString("charm", "charm_none"),
                    tagCardId = o.optString("card", "card_broadcast")
                )
            } catch (_: Exception) {
                BlasterCustomization()
            }
        }
    }
}

object GunsmithCatalog {
    val items: List<GunsmithItem> = listOf(
        // === المناظير (5) ===
        GunsmithItem("optic_iron", AttachmentSlot.OPTIC, "نيشان قياسي", "رؤية مفتوحة متوازنة وسريعة", LootRarity.COMMON, defaultUnlocked = true),
        GunsmithItem("optic_reddot", AttachmentSlot.OPTIC, "نقطة حمراء", "تحديد أوضح وتقليل التشتت", LootRarity.COMMON, requiredLevel = 2, spreadMultiplier = 0.88f, colorHex = 0xFFD31F3C),
        GunsmithItem("optic_holo", AttachmentSlot.OPTIC, "منظار هولوغرافي", "إطار واسع مع دقة ممتازة", LootRarity.RARE, requiredLevel = 3, spreadMultiplier = 0.80f, recoilMultiplier = 0.94f, colorHex = 0xFF0088FF),
        GunsmithItem("optic_scout", AttachmentSlot.OPTIC, "منظار قناص خفيف", "دقة بعيدة للمواجهات المفتوحة", LootRarity.EPIC, requiredLevel = 5, spreadMultiplier = 0.72f, damageDelta = 2, colorHex = 0xFF6D28D9),
        GunsmithItem("optic_thermal", AttachmentSlot.OPTIC, "حراري تكتيكي", "رصد حاد وثبات أقصى عند الإطلاق", LootRarity.LEGENDARY, requiredLevel = 8, spreadMultiplier = 0.65f, recoilMultiplier = 0.90f, damageDelta = 3, colorHex = 0xFFD99300),

        // === المشعّات والفوهات (5) ===
        GunsmithItem("emit_std", AttachmentSlot.EMITTER, "فوهة قياسية", "أداء المصنع الأصلي", LootRarity.COMMON, defaultUnlocked = true),
        GunsmithItem("emit_focus", AttachmentSlot.EMITTER, "مكثف الطاقة", "يرفع تركيز الشعاع ويزيد الضرر", LootRarity.COMMON, requiredLevel = 2, damagePercent = 0.06f, heatMultiplier = 0.95f),
        GunsmithItem("emit_suppress", AttachmentSlot.EMITTER, "مثبّت صوتي", "يقلل الارتداد ويحافظ على الحرارة", LootRarity.RARE, requiredLevel = 4, recoilMultiplier = 0.84f, heatMultiplier = 0.86f, colorHex = 0xFF0E9AA7),
        GunsmithItem("emit_plasma", AttachmentSlot.EMITTER, "مضخّم البلازما", "زيادة ملحوظة في ضرر كل طلقة", LootRarity.EPIC, requiredLevel = 6, damagePercent = 0.12f, heatMultiplier = 0.96f, colorHex = 0xFF7B3FE4),
        GunsmithItem("emit_apex", AttachmentSlot.EMITTER, "فوهة أبيكس", "توازن أسطوري بين الضرر والسرعة", LootRarity.LEGENDARY, requiredLevel = 10, damagePercent = 0.16f, rpmDelta = 22, heatMultiplier = 0.90f, colorHex = 0xFFD99300),

        // === المقابض (4) ===
        GunsmithItem("grip_std", AttachmentSlot.GRIP, "مقبض قياسي", "تحكم أساسي مريح", LootRarity.COMMON, defaultUnlocked = true),
        GunsmithItem("grip_rubber", AttachmentSlot.GRIP, "مقبض مطاطي", "قبضة ثابتة تقلل الارتداد", LootRarity.COMMON, defaultUnlocked = true, recoilMultiplier = 0.88f, colorHex = 0xFF242934),
        GunsmithItem("grip_angled", AttachmentSlot.GRIP, "مقبض أمامي مائل", "تبديل وتلقيم أسرع للغرف الضيقة", LootRarity.RARE, requiredLevel = 3, reloadMultiplier = 0.86f, recoilMultiplier = 0.90f, colorHex = 0xFF0088FF),
        GunsmithItem("grip_carbon", AttachmentSlot.GRIP, "مقبض كربوني رياضي", "أقصى سرعة تلقيم وثبات", LootRarity.EPIC, requiredLevel = 7, reloadMultiplier = 0.78f, recoilMultiplier = 0.80f, colorHex = 0xFFD31F3C),

        // === وحدة الليزر (4) ===
        GunsmithItem("laser_off", AttachmentSlot.LASER, "بدون ليزر", "وضع اقتصادي بدون مؤشر", LootRarity.COMMON, defaultUnlocked = true),
        GunsmithItem("laser_tac", AttachmentSlot.LASER, "ليزر تكتيكي", "يحسّن دقة الإطلاق السريع", LootRarity.RARE, requiredLevel = 2, spreadMultiplier = 0.90f, colorHex = 0xFF16A35B),
        GunsmithItem("laser_lock", AttachmentSlot.LASER, "مؤشر قفل سريع", "يزيد ثبات الدفعات المتتالية", LootRarity.EPIC, requiredLevel = 5, spreadMultiplier = 0.82f, rpmDelta = 18, colorHex = 0xFFD31F3C),
        GunsmithItem("laser_dual", AttachmentSlot.LASER, "ليزر مزدوج النطاق", "دقة فائقة وتقليل ملحوظ للارتداد", LootRarity.LEGENDARY, requiredLevel = 9, spreadMultiplier = 0.74f, recoilMultiplier = 0.88f, colorHex = 0xFFD99300),

        // === خلايا الطاقة (4) ===
        GunsmithItem("cell_std", AttachmentSlot.CELL, "خلية قياسية", "سعة وتبريد قياسيان", LootRarity.COMMON, defaultUnlocked = true),
        GunsmithItem("cell_ext", AttachmentSlot.CELL, "خلية موسّعة", "مخزن أكبر لقتال أطول", LootRarity.COMMON, requiredLevel = 2, magBonus = 4, colorHex = 0xFF0088FF),
        GunsmithItem("cell_cryo", AttachmentSlot.CELL, "خلية مبردة فائقاً", "تبريد أسرع ومقاومة عالية للسخونة", LootRarity.RARE, requiredLevel = 4, coolBonus = 0.10f, heatMultiplier = 0.82f, colorHex = 0xFF0E9AA7),
        GunsmithItem("cell_overdrive", AttachmentSlot.CELL, "خلية أوفردرايف", "سعة إضافية + تبريد فوري محسّن", LootRarity.LEGENDARY, requiredLevel = 8, magBonus = 6, coolBonus = 0.14f, heatMultiplier = 0.85f, colorHex = 0xFFD99300),

        // === التشطيبات والألوان (6) ===
        GunsmithItem("finish_factory", AttachmentSlot.FINISH, "تشطيب المصنع", "المظهر الرسمي الأصلي للسلاح", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFFE8E4DC, accentHex = 0xFF14171D),
        GunsmithItem("finish_ceramic", AttachmentSlot.FINISH, "أبيض سيراميكي", "طلاء لامع مستوحى من The Finals", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFFFAF8F4, accentHex = 0xFFD31F3C),
        GunsmithItem("finish_carbon", AttachmentSlot.FINISH, "كربون ليلي", "ألياف كربون داكنة مطفية", LootRarity.RARE, requiredLevel = 3, colorHex = 0xFF1D222B, accentHex = 0xFF9BA5B6),
        GunsmithItem("finish_titanium", AttachmentSlot.FINISH, "تيتانيوم ألفا", "أزرق معدني حاد وتباين عالٍ", LootRarity.RARE, requiredLevel = 4, colorHex = 0xFF0B2545, accentHex = 0xFF29A0FF),
        GunsmithItem("finish_crimson", AttachmentSlot.FINISH, "قرمزي البث", "إصدار البطولة باللون الأحمر القاني", LootRarity.EPIC, requiredLevel = 6, colorHex = 0xFF4A0E17, accentHex = 0xFFFF3B52),
        GunsmithItem("finish_gold", AttachmentSlot.FINISH, "ذهبي ملكي", "إصدار الموسم الأول الأسطوري", LootRarity.LEGENDARY, requiredLevel = 10, colorHex = 0xFF2B2110, accentHex = 0xFFF5B700),

        // === أشعة الطاقة المخصصة (6) ===
        GunsmithItem("beam_gold", AttachmentSlot.BEAM, "ذهبي قياسي", "شعاع الليزر الافتراضي", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFFFFD166, accentHex = 0xFFD99300),
        GunsmithItem("beam_alpha", AttachmentSlot.BEAM, "أزرق ألفا", "طلقات زرقاء ساطعة", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFF00D4FF, accentHex = 0xFF0088FF),
        GunsmithItem("beam_crimson", AttachmentSlot.BEAM, "قرمزي برافو", "شعاع أحمر تنافسي حاد", LootRarity.RARE, requiredLevel = 3, colorHex = 0xFFFF3B52, accentHex = 0xFFD31F3C),
        GunsmithItem("beam_emerald", AttachmentSlot.BEAM, "زمردي طاقي", "شعاع أخضر فائق الوضوح", LootRarity.RARE, requiredLevel = 4, colorHex = 0xFF22C574, accentHex = 0xFF16A35B),
        GunsmithItem("beam_plasma", AttachmentSlot.BEAM, "بنفسجي بلازمي", "طاقة بنفسجية مكثفة", LootRarity.EPIC, requiredLevel = 6, colorHex = 0xFFA855F7, accentHex = 0xFF6D28D9),
        GunsmithItem("beam_hyper", AttachmentSlot.BEAM, "أبيض ليزري", "شعاع بلازما أبيض نقي", LootRarity.LEGENDARY, requiredLevel = 9, colorHex = 0xFFFFFFFF, accentHex = 0xFF00D4FF),

        // === التعليقات (6) ===
        GunsmithItem("charm_none", AttachmentSlot.CHARM, "بدون تعليقة", "مظهر نظيف للسلاح", LootRarity.COMMON, defaultUnlocked = true),
        GunsmithItem("charm_shield", AttachmentSlot.CHARM, "درع ألفا", "تعليقة الفرسان التكتيكية", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFF0088FF),
        GunsmithItem("charm_bolt", AttachmentSlot.CHARM, "صاعقة البرق", "شارة السرعة والإطلاق الفوري", LootRarity.RARE, requiredLevel = 3, colorHex = 0xFFF5B700),
        GunsmithItem("charm_star", AttachmentSlot.CHARM, "نجمة القناص", "لأصحاب الإصابات الدقيقة", LootRarity.EPIC, requiredLevel = 5, colorHex = 0xFFD31F3C),
        GunsmithItem("charm_crown", AttachmentSlot.CHARM, "تاج البطل", "تُمنح لمتصدري المواجهات", LootRarity.LEGENDARY, requiredLevel = 8, colorHex = 0xFFF5B700),
        GunsmithItem("charm_core", AttachmentSlot.CHARM, "نواة البلازما", "تعليقة الموسم الأول النادرة", LootRarity.LEGENDARY, requiredLevel = 11, colorHex = 0xFFA855F7),

        // === بطاقات التعريف (6) ===
        GunsmithItem("card_broadcast", AttachmentSlot.TAG_CARD, "بث الصناعي", "هوية الموسم الأول الأساسية", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFF14171D, accentHex = 0xFFD31F3C),
        GunsmithItem("card_alpha", AttachmentSlot.TAG_CARD, "فرقة ألفا", "شعار أزرق تكتيكي للغرف المحلية", LootRarity.COMMON, defaultUnlocked = true, colorHex = 0xFF0B2545, accentHex = 0xFF29A0FF),
        GunsmithItem("card_volt", AttachmentSlot.TAG_CARD, "تيار فولت", "تصميم ذهبي فائق الوضوح", LootRarity.RARE, requiredLevel = 3, colorHex = 0xFF2B2110, accentHex = 0xFFF5B700),
        GunsmithItem("card_emerald", AttachmentSlot.TAG_CARD, "درع الزمرد", "شارة الصمود والدفاع", LootRarity.RARE, requiredLevel = 4, colorHex = 0xFF0D2B1F, accentHex = 0xFF22C574),
        GunsmithItem("card_phantom", AttachmentSlot.TAG_CARD, "طيف البنفسج", "بطاقة ملحمية نادرة", LootRarity.EPIC, requiredLevel = 7, colorHex = 0xFF26123B, accentHex = 0xFFA78BFA),
        GunsmithItem("card_champion", AttachmentSlot.TAG_CARD, "بطل الموسم 1", "بطاقة النخبة الأسطورية", LootRarity.LEGENDARY, requiredLevel = 12, colorHex = 0xFF3E0B14, accentHex = 0xFFF5B700)
    )

    val defaultUnlockedIds: Set<String> = items.filter { it.defaultUnlocked }.map { it.id }.toSet()

    fun itemsForSlot(slot: AttachmentSlot): List<GunsmithItem> = items.filter { it.slot == slot }

    fun itemById(id: String): GunsmithItem? = items.find { it.id == id }

    fun isUnlocked(item: GunsmithItem, unlockedCosmetics: Set<String>, level: Int): Boolean {
        return item.defaultUnlocked || item.id in unlockedCosmetics || level >= item.requiredLevel
    }

    /**
     * يحسب مواصفات السلاح الفعلية بعد تركيب جميع القطع المختارة!
     * تُستخدم هذه النتيجة مباشرة في المعركة الفردية ومعارك الشبكة المحلية.
     */
    fun applyCustomization(base: BlasterLoadoutItem, custom: BlasterCustomization): BlasterLoadoutItem {
        val activeMods = listOfNotNull(
            itemById(custom.opticId),
            itemById(custom.emitterId),
            itemById(custom.gripId),
            itemById(custom.laserId),
            itemById(custom.cellId)
        )
        val beam = itemById(custom.beamId)

        val flatDmg = activeMods.sumOf { it.damageDelta }
        val pctDmg = activeMods.fold(0f) { acc, i -> acc + i.damagePercent }
        val finalDamage = ((base.damage + flatDmg) * (1f + pctDmg)).roundToInt().coerceAtLeast(base.damage)

        val finalRpm = (base.rpm + activeMods.sumOf { it.rpmDelta }).coerceIn(base.rpm, 1200)
        val magBonus = if (base.fireMode == FireMode.ROCKET) 0 else activeMods.sumOf { it.magBonus }
        val finalMag = (base.magazineSize + magBonus).coerceAtLeast(1)

        val reloadMult = activeMods.fold(1f) { acc, i -> acc * i.reloadMultiplier }.coerceIn(0.65f, 1.0f)
        val finalReload = (base.reloadMs * reloadMult).toLong().coerceAtLeast(650L)

        val heatMult = activeMods.fold(1f) { acc, i -> acc * i.heatMultiplier }.coerceIn(0.55f, 1.0f)
        val finalHeat = (base.heatPerShot * heatMult).coerceAtLeast(0.015f)

        val finalCool = (base.coolRatePerSec + activeMods.fold(0f) { acc, i -> acc + i.coolBonus }).coerceAtLeast(base.coolRatePerSec)

        val spreadMult = activeMods.fold(1f) { acc, i -> acc * i.spreadMultiplier }.coerceIn(0.45f, 1.0f)
        val finalSpread = (base.spreadNorm * spreadMult).coerceAtLeast(0.001f)

        val recoilMult = activeMods.fold(1f) { acc, i -> acc * i.recoilMultiplier }.coerceIn(0.55f, 1.0f)
        val finalRecoil = (base.recoilKickAmount * recoilMult).coerceAtLeast(0.18f)

        val finalColor = if (beam != null && beam.id != "beam_gold") beam.colorHex else base.bulletColorHex

        return base.copy(
            damage = finalDamage,
            rpm = finalRpm,
            magazineSize = finalMag,
            reloadMs = finalReload,
            heatPerShot = finalHeat,
            coolRatePerSec = finalCool,
            spreadNorm = finalSpread,
            recoilKickAmount = finalRecoil,
            bulletColorHex = finalColor
        )
    }
}

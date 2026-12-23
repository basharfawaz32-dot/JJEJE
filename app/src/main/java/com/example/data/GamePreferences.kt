package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("light_wars_exact_prefs", Context.MODE_PRIVATE)

    var playerId: String
        get() {
            val existing = prefs.getString("player_id", null)
            if (existing != null) return existing
            val created = UUID.randomUUID().toString().take(8)
            prefs.edit().putString("player_id", created).apply()
            return created
        }
        set(value) = prefs.edit().putString("player_id", value).apply()

    var playerName: String
        get() = prefs.getString("player_name", "مقاتل-${playerId.take(3).uppercase()}") ?: "مقاتل"
        set(value) {
            val cleaned = value.replace(Regex("[\\n\\r\\t<>]"), "").trim().ifEmpty { "مقاتل" }.take(16)
            prefs.edit().putString("player_name", cleaned).apply()
        }

    var xp: Int
        get() = prefs.getInt("xp", 0)
        set(value) = prefs.edit().putInt("xp", value.coerceAtLeast(0)).apply()

    var level: Int
        get() = prefs.getInt("level", 1)
        set(value) = prefs.edit().putInt("level", value.coerceAtLeast(1)).apply()

    var totalWins: Int
        get() = prefs.getInt("total_wins", 0)
        set(value) = prefs.edit().putInt("total_wins", value.coerceAtLeast(0)).apply()

    var totalEliminations: Int
        get() = prefs.getInt("total_eliminations", 0)
        set(value) = prefs.edit().putInt("total_eliminations", value.coerceAtLeast(0)).apply()

    var lBucks: Int
        get() = prefs.getInt("l_bucks", 0)
        set(value) = prefs.edit().putInt("l_bucks", value.coerceAtLeast(0)).apply()

    var selectedBlasterId: String
        get() {
            val saved = prefs.getString("selected_blaster", "viper") ?: "viper"
            return if (saved in LightWarsCatalog.validBlasterIds) saved else {
                prefs.edit().putString("selected_blaster", "viper").apply()
                "viper"
            }
        }
        set(value) = prefs.edit().putString("selected_blaster", value).apply()

    var unlockedBlasters: Set<String>
        get() {
            val raw = prefs.getStringSet("unlocked_blasters", LightWarsCatalog.starterBlasterIds)
                ?: LightWarsCatalog.starterBlasterIds
            val cleaned = raw.filter { it in LightWarsCatalog.validBlasterIds }.toSet() +
                LightWarsCatalog.starterBlasterIds
            if (cleaned != raw) prefs.edit().putStringSet("unlocked_blasters", cleaned).apply()
            return cleaned
        }
        set(value) = prefs.edit().putStringSet("unlocked_blasters", value).apply()

    var equipFlashBang: Boolean
        get() = prefs.getBoolean("equip_flash_bang", true)
        set(value) = prefs.edit().putBoolean("equip_flash_bang", value).apply()

    var equipCooldownDevice: Boolean
        get() = prefs.getBoolean("equip_cooldown", true)
        set(value) = prefs.edit().putBoolean("equip_cooldown", value).apply()

    var extraFlashBangCharges: Int
        get() = prefs.getInt("extra_flash_charges", 0)
        set(value) = prefs.edit().putInt("extra_flash_charges", value.coerceIn(0, 5)).apply()

    var extraCooldownCharges: Int
        get() = prefs.getInt("extra_cooldown_charges", 0)
        set(value) = prefs.edit().putInt("extra_cooldown_charges", value.coerceIn(0, 5)).apply()

    var pendingLootBoxes: List<LootRarity>
        get() {
            val raw = prefs.getString("pending_loot_boxes", "COMMON") ?: ""
            if (raw.isBlank()) return emptyList()
            return raw.split(",").mapNotNull { token -> LootRarity.entries.find { it.name == token } }
        }
        set(value) = prefs.edit().putString("pending_loot_boxes", value.joinToString(",") { it.name }).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics_enabled", true)
        set(value) = prefs.edit().putBoolean("haptics_enabled", value).apply()

    var cameraEnabled: Boolean
        get() = prefs.getBoolean("camera_enabled", true)
        set(value) = prefs.edit().putBoolean("camera_enabled", value).apply()

    var gyroAimEnabled: Boolean
        get() = prefs.getBoolean("gyro_enabled", true)
        set(value) = prefs.edit().putBoolean("gyro_enabled", value).apply()

    var darkModeEnabled: Boolean
        get() = prefs.getBoolean("dark_mode_enabled", true)
        set(value) = prefs.edit().putBoolean("dark_mode_enabled", value).apply()

    var hasCompletedAuthChoice: Boolean
        get() = prefs.getBoolean("has_completed_auth_choice", false)
        set(value) = prefs.edit().putBoolean("has_completed_auth_choice", value).apply()

    var friendCode: String
        get() {
            val saved = prefs.getString("friend_code", null)
            if (!saved.isNullOrBlank() && saved.length == 6) return saved
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val generated = buildString { repeat(6) { append(alphabet.random()) } }
            prefs.edit().putString("friend_code", generated).apply()
            return generated
        }
        set(value) = prefs.edit().putString("friend_code", value.uppercase().take(6)).apply()

    var lowPowerMode: Boolean
        get() = prefs.getBoolean("low_power_mode", false)
        set(value) = prefs.edit().putBoolean("low_power_mode", value).apply()

    fun hasLowPowerModeOverride(): Boolean = prefs.contains("low_power_mode")

    var blasterCustomization: BlasterCustomization
        get() = BlasterCustomization.fromJson(prefs.getString("blaster_customization_json", null))
        set(value) = prefs.edit().putString("blaster_customization_json", value.toJson()).apply()

    var unlockedCosmetics: Set<String>
        get() {
            val raw = prefs.getStringSet("unlocked_cosmetics", GunsmithCatalog.defaultUnlockedIds)
                ?: GunsmithCatalog.defaultUnlockedIds
            return raw + GunsmithCatalog.defaultUnlockedIds
        }
        set(value) = prefs.edit().putStringSet("unlocked_cosmetics", value).apply()

    var claimedSeasonTiers: Set<Int>
        get() {
            val raw = prefs.getString("claimed_season_tiers", "") ?: ""
            if (raw.isBlank()) return emptySet()
            return raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()
        }
        set(value) = prefs.edit().putString("claimed_season_tiers", value.sorted().joinToString(",")).apply()

    var lastDailyClaimMs: Long
        get() = prefs.getLong("last_daily_claim", 0L)
        set(value) = prefs.edit().putLong("last_daily_claim", value).apply()

    fun isDailyLoginAvailable(): Boolean {
        val elapsed = System.currentTimeMillis() - lastDailyClaimMs
        return elapsed >= 20L * 60L * 60L * 1000L
    }

    /**
     * Local LAN Leaderboard: records real friends you've played against on local Wi-Fi/Hotspot!
     */
    fun getLeaderboardEntries(): List<LeaderboardEntry> {
        val raw = prefs.getString("lan_leaderboard", "[]") ?: "[]"
        val others = mutableListOf<LeaderboardEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                if (id == playerId) continue
                others.add(
                    LeaderboardEntry(
                        id = id,
                        name = o.optString("name", "PLAYER"),
                        rank = 1,
                        level = o.optInt("level", 1),
                        xp = o.optInt("xp", 0),
                        wins = o.optInt("wins", 0),
                        eliminations = o.optInt("elims", 0),
                        isLocal = false
                    )
                )
            }
        } catch (_: Exception) {
        }
        val self = LeaderboardEntry(
            id = playerId,
            name = playerName,
            rank = 1,
            level = level,
            xp = xp,
            wins = totalWins,
            eliminations = totalEliminations,
            isLocal = true
        )
        return (others + self)
            .sortedWith(compareByDescending<LeaderboardEntry> { it.wins }.thenByDescending { it.eliminations }.thenByDescending { it.level })
            .mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
    }

    fun recordLanOpponent(id: String, name: String, winsAdd: Int, elimsAdd: Int) {
        if (id == playerId || id.isBlank()) return
        val current = getLeaderboardEntries().filter { !it.isLocal }.associateBy { it.id }.toMutableMap()
        val existing = current[id]
        current[id] = LeaderboardEntry(
            id = id,
            name = name,
            rank = 1,
            level = existing?.level ?: 1,
            xp = (existing?.xp ?: 0) + elimsAdd * 15,
            wins = (existing?.wins ?: 0) + winsAdd,
            eliminations = (existing?.eliminations ?: 0) + elimsAdd,
            isLocal = false
        )
        val arr = JSONArray()
        current.values.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("name", e.name)
                put("level", e.level)
                put("xp", e.xp)
                put("wins", e.wins)
                put("elims", e.eliminations)
            })
        }
        prefs.edit().putString("lan_leaderboard", arr.toString()).apply()
    }

    fun resetStats() {
        xp = 0
        level = 1
        totalWins = 0
        totalEliminations = 0
        prefs.edit().putString("lan_leaderboard", "[]").apply()
    }
}

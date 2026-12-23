package com.example.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId
    @get:PropertyName("docId")
    val docId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val friendCode: String = "",
    val level: Long = 1L,
    val xp: Long = 0L,
    val wins: Long = 0L,
    val eliminations: Long = 0L,
    val unlockedBlastersCount: Long = 2L,
    val tagCardId: String = "card_default",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudLeaderboardEntry(
    @DocumentId
    val docId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val level: Long = 1L,
    val xp: Long = 0L,
    val wins: Long = 0L,
    val eliminations: Long = 0L,
    val tagCardId: String = "card_default",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFriendRecord(
    @DocumentId
    val docId: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val friendCode: String = "",
    val level: Long = 1L,
    val wins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFriendCodeRecord(
    @DocumentId
    val docId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val level: Long = 1L,
    val wins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun mapDocToLeaderboardEntry(data: Map<String, Any?>, id: String): CloudLeaderboardEntry {
    return CloudLeaderboardEntry(
        docId = id,
        userId = (data["userId"] as? String).orEmpty().ifBlank { id },
        displayName = (data["displayName"] as? String).orEmpty().ifBlank { "لاعب" },
        level = (data["level"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 1L,
        xp = (data["xp"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        wins = (data["wins"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        eliminations = (data["eliminations"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        tagCardId = (data["tagCardId"] as? String).orEmpty().ifBlank { "card_default" },
        createdAt = data["createdAt"] as? Timestamp,
        updatedAt = data["updatedAt"] as? Timestamp
    )
}

fun mapDocToFriendRecord(data: Map<String, Any?>, id: String): CloudFriendRecord {
    return CloudFriendRecord(
        docId = id,
        friendUid = (data["friendUid"] as? String).orEmpty().ifBlank { id },
        displayName = (data["displayName"] as? String).orEmpty().ifBlank { "صديق" },
        friendCode = (data["friendCode"] as? String).orEmpty(),
        level = (data["level"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 1L,
        wins = (data["wins"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        createdAt = data["createdAt"] as? Timestamp
    )
}

fun mapDocToUserProfile(data: Map<String, Any?>, id: String): CloudUserProfile {
    return CloudUserProfile(
        docId = id,
        userId = (data["userId"] as? String).orEmpty().ifBlank { id },
        displayName = (data["displayName"] as? String).orEmpty().ifBlank { "لاعب" },
        friendCode = (data["friendCode"] as? String).orEmpty(),
        level = (data["level"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 1L,
        xp = (data["xp"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        wins = (data["wins"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        eliminations = (data["eliminations"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
        unlockedBlastersCount = (data["unlockedBlastersCount"] as? Number)?.toLong()?.coerceAtLeast(1L) ?: 2L,
        tagCardId = (data["tagCardId"] as? String).orEmpty().ifBlank { "card_default" },
        photoUrl = data["photoUrl"] as? String,
        createdAt = data["createdAt"] as? Timestamp,
        updatedAt = data["updatedAt"] as? Timestamp
    )
}

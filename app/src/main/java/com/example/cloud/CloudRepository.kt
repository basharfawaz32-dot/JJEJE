package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.LeaderboardEntry
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * مستودع السحابة الحقيقي لـ «نبض الليزر» عبر Firebase Firestore:
 * - قائمة المتصدرين العالمية (`public_leaderboard`): متاحة للقراءة للضيوف والمستخدمين المسجلين، خالية من أي بيانات شخصية.
 * - ملف اللاعب والأصدقاء (`users/{uid}`, `users/{uid}/friends/{friendUid}`, `friend_codes/{code}`): تتطلب تسجيل دخول قوقل فقط.
 * - ملاحظة حاسمة: اللعب يبقى 100% محلياً عبر Wi-Fi / Hotspot ولا يتم ربط المباريات بالإنترنت إطلاقاً.
 */
class CloudRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private fun currentUidOrNull(): String? = auth.currentUser?.uid

    private fun sanitizeDisplayName(raw: String, fallback: String): String {
        val cleaned = raw.replace(Regex("[\\n\\r\\t<>]"), "").trim()
        return cleaned.ifEmpty { fallback }.take(24)
    }

    private fun sanitizeHttpsUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.startsWith("https://") && trimmed.length <= 500) trimmed else null
    }

    fun observeGlobalLeaderboard(localUserId: String?, limitCount: Long = 50L): Flow<List<LeaderboardEntry>> =
        callbackFlow {
            val path = "public_leaderboard"
            val registration = db.collection(path)
                .orderBy("wins", Query.Direction.DESCENDING)
                .orderBy("eliminations", Query.Direction.DESCENDING)
                .limit(limitCount)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path, auth)
                        close(error)
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents.orEmpty()
                    val mapped = docs.mapNotNull { doc ->
                        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                        val entry = mapDocToLeaderboardEntry(data, doc.id)
                        LeaderboardEntry(
                            id = entry.userId,
                            name = entry.displayName,
                            rank = 1,
                            level = entry.level.toInt(),
                            xp = entry.xp.toInt(),
                            wins = entry.wins.toInt(),
                            eliminations = entry.eliminations.toInt(),
                            isLocal = !localUserId.isNullOrBlank() && entry.userId == localUserId
                        )
                    }.sortedWith(
                        compareByDescending<LeaderboardEntry> { it.wins }
                            .thenByDescending { it.eliminations }
                            .thenByDescending { it.level }
                            .thenByDescending { it.xp }
                    ).mapIndexed { index, e -> e.copy(rank = index + 1) }

                    trySend(mapped)
                }
            awaitClose { registration.remove() }
        }

    suspend fun fetchGlobalLeaderboardOnce(localUserId: String?, limitCount: Long = 50L): Result<List<LeaderboardEntry>> {
        val path = "public_leaderboard"
        return try {
            val snap = db.collection(path)
                .orderBy("wins", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get()
                .await()
            val mapped = snap.documents.mapNotNull { doc ->
                val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                val entry = mapDocToLeaderboardEntry(data, doc.id)
                LeaderboardEntry(
                    id = entry.userId,
                    name = entry.displayName,
                    rank = 1,
                    level = entry.level.toInt(),
                    xp = entry.xp.toInt(),
                    wins = entry.wins.toInt(),
                    eliminations = entry.eliminations.toInt(),
                    isLocal = !localUserId.isNullOrBlank() && entry.userId == localUserId
                )
            }.sortedWith(
                compareByDescending<LeaderboardEntry> { it.wins }
                    .thenByDescending { it.eliminations }
                    .thenByDescending { it.level }
                    .thenByDescending { it.xp }
            ).mapIndexed { index, e -> e.copy(rank = index + 1) }
            Result.success(mapped)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.LIST, path, auth))
        }
    }

    suspend fun loadMyCloudProfile(): Result<CloudUserProfile?> {
        val uid = currentUidOrNull() ?: return Result.success(null)
        val path = "users/$uid"
        return try {
            val doc = db.document(path).get().await()
            if (!doc.exists()) return Result.success(null)
            val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return Result.success(null)
            Result.success(mapDocToUserProfile(data, doc.id))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.GET, path, auth))
        }
    }

    suspend fun syncMyProfileAndLeaderboard(
        displayName: String,
        friendCode: String,
        level: Int,
        xp: Int,
        wins: Int,
        eliminations: Int,
        unlockedBlastersCount: Int,
        tagCardId: String,
        photoUrl: String?
    ): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب قوقل أولاً."))
        val safeName = sanitizeDisplayName(displayName, "لاعب")
        val safeCode = friendCode.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
        val safeCard = tagCardId.trim().ifEmpty { "card_default" }.take(40)
        val safeLevel = level.coerceIn(1, 9999)
        val safeXp = xp.coerceIn(0, 100_000_000)
        val safeWins = wins.coerceIn(0, 1_000_000)
        val safeElims = eliminations.coerceIn(0, 10_000_000)
        val safeBlasters = unlockedBlastersCount.coerceIn(1, 200)
        val safePhotoUrl = sanitizeHttpsUrl(photoUrl)

        val profilePath = "users/$uid"
        val boardPath = "public_leaderboard/$uid"
        val codePath = "friend_codes/$safeCode"

        return try {
            val profileRef = db.document(profilePath)
            val boardRef = db.document(boardPath)
            val existingProfile = profileRef.get().await()
            val existingBoard = boardRef.get().await()
            val codeRef = if (safeCode.length == 6) db.document(codePath) else null
            val existingCode = codeRef?.get()?.await()

            val batch = db.batch()
            if (!existingProfile.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "friendCode" to safeCode,
                    "level" to safeLevel,
                    "xp" to safeXp,
                    "wins" to safeWins,
                    "eliminations" to safeElims,
                    "unlockedBlastersCount" to safeBlasters,
                    "tagCardId" to safeCard,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhotoUrl != null) payload["photoUrl"] = safePhotoUrl
                batch.set(profileRef, payload)
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "level" to safeLevel,
                    "xp" to safeXp,
                    "wins" to safeWins,
                    "eliminations" to safeElims,
                    "unlockedBlastersCount" to safeBlasters,
                    "tagCardId" to safeCard,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhotoUrl != null) updates["photoUrl"] = safePhotoUrl
                batch.update(profileRef, updates)
            }

            // 2) Public non-PII leaderboard entry
            if (!existingBoard.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "level" to safeLevel,
                    "xp" to safeXp,
                    "wins" to safeWins,
                    "eliminations" to safeElims,
                    "tagCardId" to safeCard,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(boardRef, payload)
            } else {
                val updates = mapOf<String, Any>(
                    "displayName" to safeName,
                    "level" to safeLevel,
                    "xp" to safeXp,
                    "wins" to safeWins,
                    "eliminations" to safeElims,
                    "tagCardId" to safeCard,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(boardRef, updates)
            }

            // 3) Single-document friend code lookup record
            if (codeRef != null && existingCode != null) {
                if (!existingCode.exists()) {
                    batch.set(
                        codeRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "level" to safeLevel,
                            "wins" to safeWins,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (existingCode.getString("userId") == uid) {
                    batch.update(
                        codeRef,
                        mapOf(
                            "displayName" to safeName,
                            "level" to safeLevel,
                            "wins" to safeWins
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, profilePath, auth))
        }
    }

    fun observeFriends(): Flow<List<CloudFriendRecord>> = callbackFlow {
        val uid = currentUidOrNull()
        if (uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$uid/friends"
        val registration = db.collection(path)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path, auth)
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                    mapDocToFriendRecord(data, doc.id)
                }.sortedByDescending { it.wins }
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun lookupAndAddFriendByCode(rawCode: String): Result<String> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب قوقل لإضافة الأصدقاء."))
        val code = rawCode.trim().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
        if (code.length != 6) {
            return Result.failure(IllegalArgumentException("أدخل كود صديق صحيح مكوّن من 6 أحرف/أرقام."))
        }
        val codePath = "friend_codes/$code"
        return try {
            val snap = db.document(codePath).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("لم يُعثر على لاعب بهذا الكود."))
            }
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("بيانات الكود غير متوفرة."))
            val friendUid = (data["userId"] as? String).orEmpty()
            if (friendUid.isBlank()) {
                return Result.failure(IllegalArgumentException("الكود غير صالح."))
            }
            if (friendUid == uid) {
                return Result.failure(IllegalArgumentException("لا يمكنك إضافة نفسك كصديق."))
            }
            val friendName = sanitizeDisplayName((data["displayName"] as? String).orEmpty(), "صديق")
            val friendLevel = ((data["level"] as? Number)?.toInt() ?: 1).coerceIn(1, 9999)
            val friendWins = ((data["wins"] as? Number)?.toInt() ?: 0).coerceIn(0, 1_000_000)

            val friendPath = "users/$uid/friends/$friendUid"
            val friendRef = db.document(friendPath)
            val existingFriend = friendRef.get().await()
            if (!existingFriend.exists()) {
                friendRef.set(
                    mapOf(
                        "friendUid" to friendUid,
                        "displayName" to friendName,
                        "friendCode" to code,
                        "level" to friendLevel,
                        "wins" to friendWins,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                friendRef.update(
                    mapOf(
                        "displayName" to friendName,
                        "friendCode" to code,
                        "level" to friendLevel,
                        "wins" to friendWins
                    )
                ).await()
            }
            Result.success(friendName)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, codePath, auth))
        }
    }

    suspend fun addFriendFromLeaderboard(entry: LeaderboardEntry): Result<String> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب قوقل لإضافة الأصدقاء."))
        if (entry.id.isBlank() || entry.id == uid) {
            return Result.failure(IllegalArgumentException("لا يمكنك إضافة نفسك كصديق."))
        }
        val friendPath = "users/$uid/friends/${entry.id}"
        return try {
            val friendRef = db.document(friendPath)
            val existing = friendRef.get().await()
            val safeFriendName = sanitizeDisplayName(entry.name, "صديق")
            if (!existing.exists()) {
                friendRef.set(
                    mapOf(
                        "friendUid" to entry.id,
                        "displayName" to safeFriendName,
                        "friendCode" to "PUBLIC",
                        "level" to entry.level.coerceIn(1, 9999),
                        "wins" to entry.wins.coerceIn(0, 1_000_000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                friendRef.update(
                    mapOf(
                        "displayName" to safeFriendName,
                        "level" to entry.level.coerceIn(1, 9999),
                        "wins" to entry.wins.coerceIn(0, 1_000_000)
                    )
                ).await()
            }
            Result.success(safeFriendName)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.WRITE, friendPath, auth))
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val uid = currentUidOrNull() ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول بحساب قوقل أولاً."))
        if (friendUid.isBlank()) return Result.failure(IllegalArgumentException("معرّف غير صالح."))
        val path = "users/$uid/friends/$friendUid"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(handleFirestoreError(e, OperationType.DELETE, path, auth))
        }
    }
}

package com.smartclass.ai.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.Offering
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Stores per-user bookmarks under
 *     users/{uid}/bookmarks/{offeringId}     { createdAt: Long }
 *
 * The doc ID *is* the offering ID — that makes toggle / lookup O(1) and
 * avoids needing a composite index.
 */
class BookmarkRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val tag = "BookmarkRepo"

    /** Live Set of offering IDs the user has bookmarked. */
    fun observeBookmarkIds(uid: String): Flow<Set<String>> = callbackFlow {
        if (uid.isBlank()) { trySend(emptySet()); awaitClose { }; return@callbackFlow }
        val reg = firestore.collection("users").document(uid).collection("bookmarks")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observeBookmarkIds failed: ${error.message}")
                    trySend(emptySet())
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.map { it.id }?.toSet() ?: emptySet())
            }
        awaitClose { reg.remove() }
    }

    suspend fun add(uid: String, offeringId: String): Result<Unit> = try {
        firestore.collection("users").document(uid)
            .collection("bookmarks").document(offeringId)
            .set(mapOf("createdAt" to System.currentTimeMillis()))
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun remove(uid: String, offeringId: String): Result<Unit> = try {
        firestore.collection("users").document(uid)
            .collection("bookmarks").document(offeringId)
            .delete()
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Fetches the actual Offering documents for a set of IDs, in parallel.
     * Used by the Saved Offerings screen (not on the hot Discover path).
     */
    suspend fun fetchOfferings(offeringIds: Collection<String>): List<Offering> {
        if (offeringIds.isEmpty()) return emptyList()
        return coroutineScope {
            offeringIds.map { id ->
                async {
                    runCatching {
                        firestore.collection("offerings").document(id).get().await()
                            .toObject(Offering::class.java)
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }
    }
}

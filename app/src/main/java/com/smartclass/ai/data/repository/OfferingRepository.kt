package com.smartclass.ai.data.repository

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.Offering
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Reads/writes for the /offerings collection.
 *
 * The Flow-returning methods install Firestore snapshot listeners and
 * automatically unregister them when the consuming coroutine is cancelled.
 * If the listener errors (permission denied, network), an empty list is
 * emitted instead of throwing — callers should treat empty as "loading or
 * unavailable" if they want to differentiate.
 */
class OfferingRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val collection = firestore.collection("offerings")
    private val tag = "OfferingRepo"

    // ── Writes ─────────────────────────────────────────────────────────

    suspend fun createOffering(offering: Offering): Result<String> = try {
        val docRef = collection.document()
        val withId = offering.copy(id = docRef.id)
        docRef.set(withId).await()
        Result.success(docRef.id)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun updateOffering(offering: Offering): Result<Unit> = try {
        collection.document(offering.id).set(offering).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setStatus(offeringId: String, status: String): Result<Unit> = try {
        collection.document(offeringId).update("status", status).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteOffering(id: String): Result<Unit> = try {
        collection.document(id).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun incrementEnrolledCount(offeringId: String, by: Int = 1): Result<Unit> = try {
        collection.document(offeringId)
            .update("enrolledCount", FieldValue.increment(by.toLong()))
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Atomically link an offering to its backing classroom (set on first accept). */
    suspend fun setClassroomId(offeringId: String, classroomId: String): Result<Unit> = try {
        collection.document(offeringId).update("classroomId", classroomId).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Update only the cover image URL after a successful Storage upload. */
    suspend fun setCoverImageUrl(offeringId: String, url: String): Result<Unit> = try {
        collection.document(offeringId).update("coverImageUrl", url).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ── Reads ──────────────────────────────────────────────────────────

    suspend fun getOffering(id: String): Result<Offering> = try {
        val doc = collection.document(id).get().await()
        val offering = doc.toObject(Offering::class.java) ?: throw Exception("Offering not found")
        Result.success(offering)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * All open offerings, newest first — student Discover screen.
     * Sorts client-side to avoid Firestore composite-index requirement.
     */
    fun observeOpenOfferings(): Flow<List<Offering>> = callbackFlow {
        val reg = collection
            .whereEqualTo("status", "open")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observeOpenOfferings failed: ${error.message}")
                    trySend(emptyList()); return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Offering::class.java) } ?: emptyList()
                trySend(list.sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    /** Filtered Discover: by language ("en"/"ru"/"uz"/…). Sorts client-side. */
    fun observeOpenOfferingsByLanguage(language: String): Flow<List<Offering>> = callbackFlow {
        val reg = collection
            .whereEqualTo("status", "open")
            .whereEqualTo("language", language)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observeOpenOfferingsByLanguage failed: ${error.message}")
                    trySend(emptyList()); return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Offering::class.java) } ?: emptyList()
                trySend(list.sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    /**
     * All offerings created by a teacher — teacher's "My Offerings" screen.
     * Sorts client-side to avoid the composite index that
     * (whereEqualTo teacherId + orderBy createdAt) would otherwise require.
     */
    fun observeOfferingsByTeacher(teacherId: String): Flow<List<Offering>> = callbackFlow {
        val reg = collection
            .whereEqualTo("teacherId", teacherId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observeOfferingsByTeacher failed: ${error.message}")
                    trySend(emptyList()); return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(Offering::class.java) } ?: emptyList()
                trySend(list.sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }
}

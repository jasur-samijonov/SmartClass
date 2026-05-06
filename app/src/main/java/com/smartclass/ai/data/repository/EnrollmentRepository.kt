package com.smartclass.ai.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.EnrollmentRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Reads/writes for the /enrollmentRequests collection.
 *
 * Status transitions: pending → accepted | rejected.
 *
 * Both teacher and student listen to overlapping subsets of this collection:
 *   • teacher: observePendingForTeacher (badge), observeAllForTeacher (inbox)
 *   • student: observeForStudent (My Applications screen)
 *
 * All Flow methods install snapshot listeners that auto-unregister on
 * coroutine cancellation. Listener errors emit empty list rather than throw.
 */
class EnrollmentRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val collection = firestore.collection("enrollmentRequests")
    private val tag = "EnrollmentRepo"

    // ── Writes ─────────────────────────────────────────────────────────

    suspend fun createRequest(request: EnrollmentRequest): Result<String> = try {
        val docRef = collection.document()
        val withId = request.copy(id = docRef.id)
        docRef.set(withId).await()
        Result.success(docRef.id)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun setStatus(requestId: String, status: String): Result<Unit> = try {
        collection.document(requestId)
            .update(mapOf(
                "status"    to status,
                "decidedAt" to System.currentTimeMillis()
            ))
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteRequest(requestId: String): Result<Unit> = try {
        collection.document(requestId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ── Reads ──────────────────────────────────────────────────────────

    suspend fun getRequest(requestId: String): Result<EnrollmentRequest> = try {
        val doc = collection.document(requestId).get().await()
        val req = doc.toObject(EnrollmentRequest::class.java)
            ?: throw Exception("Request not found")
        Result.success(req)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Pending requests for one teacher — drives the badge counter. Sorts client-side. */
    fun observePendingForTeacher(teacherId: String): Flow<List<EnrollmentRequest>> = callbackFlow {
        val reg = collection
            .whereEqualTo("teacherId", teacherId)
            .whereEqualTo("status", "pending")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observePendingForTeacher failed: ${error.message}")
                    trySend(emptyList()); return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(EnrollmentRequest::class.java) } ?: emptyList()
                trySend(list.sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    /** All requests for one teacher (any status) — Applications inbox screen. Sorts client-side. */
    fun observeAllForTeacher(teacherId: String): Flow<List<EnrollmentRequest>> = callbackFlow {
        val reg = collection
            .whereEqualTo("teacherId", teacherId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observeAllForTeacher failed: ${error.message}")
                    trySend(emptyList()); return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(EnrollmentRequest::class.java) } ?: emptyList()
                trySend(list.sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    /** All requests by one student (any status) — student "My Applications" screen. Sorts client-side. */
    fun observeForStudent(studentId: String): Flow<List<EnrollmentRequest>> = callbackFlow {
        val reg = collection
            .whereEqualTo("studentId", studentId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(tag, "observeForStudent failed: ${error.message}")
                    trySend(emptyList()); return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { it.toObject(EnrollmentRequest::class.java) } ?: emptyList()
                trySend(list.sortedByDescending { it.createdAt })
            }
        awaitClose { reg.remove() }
    }

    /**
     * One-shot lookup: has this student already applied to this offering?
     * Used by OfferingDetailScreen to disable the Apply button & show status.
     * Returns null if the student has never applied.
     */
    suspend fun getStudentRequestForOffering(
        studentId: String, offeringId: String
    ): Result<EnrollmentRequest?> = try {
        val snap = collection
            .whereEqualTo("studentId", studentId)
            .whereEqualTo("offeringId", offeringId)
            .limit(1)
            .get()
            .await()
        Result.success(snap.documents.firstOrNull()?.toObject(EnrollmentRequest::class.java))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

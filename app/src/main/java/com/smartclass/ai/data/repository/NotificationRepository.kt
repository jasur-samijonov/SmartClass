package com.smartclass.ai.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.AppNotification
import com.smartclass.ai.data.model.Classroom
import kotlinx.coroutines.tasks.await

class NotificationRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    /**
     * Looks up the classroom's studentIds and writes an [AppNotification]
     * to each student's `users/{studentId}/notifications/` subcollection.
     */
    suspend fun notifyStudentsOfClassroom(
        classroomId: String,
        title: String,
        message: String,
        type: String
    ) {
        try {
            val classroomDoc = firestore.collection("classrooms").document(classroomId).get().await()
            val classroom = classroomDoc.toObject(Classroom::class.java) ?: return
            notifyStudents(classroom.studentIds.distinct(), classroomId, title, message, type)
        } catch (_: Exception) { /* best-effort — don't crash the teacher's action */ }
    }

    /**
     * Writes an [AppNotification] document to each of the given [studentIds].
     * Fire-and-forget per student; one failure does not block others.
     */
    suspend fun notifyStudents(
        studentIds: List<String>,
        classroomId: String,
        title: String,
        message: String,
        type: String
    ) {
        for (uid in studentIds) {
            try {
                val docRef = firestore
                    .collection("users").document(uid)
                    .collection("notifications").document()
                val notification = AppNotification(
                    id = docRef.id,
                    userId = uid,
                    title = title,
                    message = message,
                    type = type,
                    classroomId = classroomId,
                    isRead = false,
                    createdAt = System.currentTimeMillis()
                )
                docRef.set(notification).await()
            } catch (_: Exception) { /* skip this student on failure */ }
        }
    }

    /** Marks a single notification as read for the currently signed-in user. */
    suspend fun markAsRead(notificationId: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(Exception("Not logged in"))
            firestore
                .collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update("isRead", true)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

package com.smartclass.ai.data.repository

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.toObject   // Kotlin extension — uses Kotlin reflection, respects @PropertyName
import com.google.firebase.storage.FirebaseStorage
import com.smartclass.ai.data.model.Lesson
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class LessonRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

    suspend fun createLesson(lesson: Lesson): Result<String> {
        return try {
            val docRef = firestore.collection("classrooms")
                .document(lesson.classroomId)
                .collection("lessons").document()
            val newLesson = lesson.copy(
                id = docRef.id,
                teacherId = auth.currentUser?.uid ?: ""
            )
            docRef.set(newLesson).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getLessons(classroomId: String): Flow<List<Lesson>> = callbackFlow {
        val listener = firestore.collection("classrooms")
            .document(classroomId)
            .collection("lessons")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // Use toObject<Lesson>() (Kotlin extension) instead of toObject(Lesson::class.java).
                // The Kotlin variant uses Kotlin reflection which correctly handles @PropertyName
                // annotations and the `isLive` Boolean naming quirk.
                val lessons = snapshot?.documents?.mapNotNull {
                    it.toObject<Lesson>()
                } ?: emptyList()
                trySend(lessons)
            }
        awaitClose { listener.remove() }
    }

    suspend fun updateLessonLiveStatus(classroomId: String, lessonId: String, isLive: Boolean): Result<Unit> {
        return try {
            firestore.collection("classrooms")
                .document(classroomId)
                .collection("lessons")
                .document(lessonId)
                .update("isLive", isLive)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateRecordingUrl(classroomId: String, lessonId: String, url: String): Result<Unit> {
        return try {
            firestore.collection("classrooms")
                .document(classroomId)
                .collection("lessons")
                .document(lessonId)
                .update(mapOf(
                    "recordingUrl" to url,
                    "type" to "recorded"
                ))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadRecordingAndUpdate(classroomId: String, lessonId: String, videoUri: Uri): Result<Unit> {
        return try {
            val storageRef = storage.reference
                .child("lessons/$classroomId/$lessonId/recording.mp4")
            storageRef.putFile(videoUri).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            updateRecordingUrl(classroomId, lessonId, downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

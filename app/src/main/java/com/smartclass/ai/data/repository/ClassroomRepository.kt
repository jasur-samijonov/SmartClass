package com.smartclass.ai.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.messaging.FirebaseMessaging
import com.smartclass.ai.data.model.Announcement
import com.smartclass.ai.data.model.Classroom
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ClassroomRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    suspend fun createClassroom(classroom: Classroom): Result<String> {
        return try {
            val docRef = firestore.collection("classrooms").document()
            val classCode = generateClassCode()
            val newClassroom = classroom.copy(
                id = docRef.id,
                classCode = classCode,
                teacherId = auth.currentUser?.uid ?: ""
            )
            docRef.set(newClassroom).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinClassroom(classCode: String): Result<Classroom> {
        return try {
            val query = firestore.collection("classrooms")
                .whereEqualTo("classCode", classCode)
                .get().await()
            if (query.isEmpty) throw Exception("Classroom not found")
            val classroom = query.documents.first().toObject(Classroom::class.java)!!
            val uid = auth.currentUser?.uid ?: throw Exception("Not logged in")
            if (classroom.studentIds.contains(uid)) {
                throw Exception("You have already joined this classroom")
            }
            val updatedStudents = classroom.studentIds + uid
            firestore.collection("classrooms").document(classroom.id)
                .update("studentIds", updatedStudents).await()
            // Subscribe to FCM topic so the student receives push notifications for this classroom
            subscribeToClassroomTopic(classroom.id)
            Result.success(classroom.copy(studentIds = updatedStudents))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Subscribes this device to the FCM topic for [classroomId].
     * Safe to call repeatedly — FCM deduplicates subscriptions automatically.
     */
    fun subscribeToClassroomTopic(classroomId: String) {
        FirebaseMessaging.getInstance().subscribeToTopic("classroom_$classroomId")
    }

    fun getClassrooms(): Flow<List<Classroom>> = callbackFlow {
        val uid = auth.currentUser?.uid ?: ""
        val listener = firestore.collection("classrooms")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val classrooms = snapshot?.documents?.mapNotNull {
                    it.toObject(Classroom::class.java)
                }?.filter {
                    it.teacherId == uid || it.studentIds.contains(uid)
                } ?: emptyList()
                trySend(classrooms)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getClassroom(id: String): Result<Classroom> {
        return try {
            val doc = firestore.collection("classrooms").document(id).get().await()
            val classroom = doc.toObject(Classroom::class.java) ?: throw Exception("Not found")
            Result.success(classroom)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun postAnnouncement(announcement: Announcement): Result<String> {
        return try {
            val docRef = firestore.collection("classrooms")
                .document(announcement.classroomId)
                .collection("announcements").document()
            val newAnnouncement = announcement.copy(id = docRef.id)
            docRef.set(newAnnouncement).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getAnnouncements(classroomId: String): Flow<List<Announcement>> = callbackFlow {
        val listener = firestore.collection("classrooms")
            .document(classroomId)
            .collection("announcements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val announcements = snapshot?.documents?.mapNotNull {
                    it.toObject(Announcement::class.java)
                } ?: emptyList()
                trySend(announcements)
            }
        awaitClose { listener.remove() }
    }

    suspend fun addTopic(classroomId: String, topicName: String): Result<Unit> {
        return try {
            val docRef = firestore.collection("classrooms").document(classroomId)
            val doc = docRef.get().await()
            val currentTopics = doc.get("topics") as? List<*> ?: emptyList<String>()
            val updatedTopics = currentTopics.filterIsInstance<String>() + topicName
            docRef.update("topics", updatedTopics).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun generateClassCode(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..6).map { chars.random() }.joinToString("")
    }
}

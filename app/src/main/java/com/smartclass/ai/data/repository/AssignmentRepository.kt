package com.smartclass.ai.data.repository

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.Submission
import com.smartclass.ai.data.service.ai.AIService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AssignmentRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

    suspend fun uploadAttachment(classroomId: String, fileUri: Uri): Result<String> {
        return try {
            val fileName = "${UUID.randomUUID()}"
            val storageRef = storage.reference.child("assignments/$classroomId/$fileName")
            storageRef.putFile(fileUri).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createAssignment(assignment: Assignment): Result<String> {
        return try {
            val docRef = firestore.collection("classrooms")
                .document(assignment.classroomId)
                .collection("assignments").document()
            val newAssignment = assignment.copy(
                id = docRef.id,
                createdBy = auth.currentUser?.uid ?: ""
            )
            docRef.set(newAssignment).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getAssignments(classroomId: String): Flow<List<Assignment>> = callbackFlow {
        val listener = firestore.collection("classrooms")
            .document(classroomId)
            .collection("assignments")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val assignments = snapshot?.documents?.mapNotNull {
                    it.toObject(Assignment::class.java)
                } ?: emptyList()
                trySend(assignments)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getAssignment(classroomId: String, assignmentId: String): Result<Assignment> {
        return try {
            val doc = firestore.collection("classrooms")
                .document(classroomId)
                .collection("assignments")
                .document(assignmentId)
                .get().await()
            val assignment = doc.toObject(Assignment::class.java)
                ?: throw Exception("Assignment not found")
            Result.success(assignment)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitAssignment(submission: Submission, classroomId: String): Result<String> {
        return try {
            val docRef = firestore.collection("submissions").document()
            val newSubmission = submission.copy(
                id = docRef.id,
                studentId = auth.currentUser?.uid ?: ""
            )
            docRef.set(newSubmission).await()

            // Check if grammar check is enabled for this assignment
            val assignmentResult = getAssignment(classroomId, submission.assignmentId)
            assignmentResult.fold(
                onSuccess = { assignment ->
                    if (assignment.grammarCheckEnabled && newSubmission.content.isNotBlank()) {
                        // Run grammar check in the background
                        runGrammarCheck(docRef.id, newSubmission.content)
                    }
                },
                onFailure = { /* Assignment not found, skip grammar check */ }
            )

            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun runGrammarCheck(submissionId: String, content: String) {
        try {
            AIService.checkGrammar(content).fold(
                onSuccess = { grammarResult ->
                    // Store grammar results on the submission
                    firestore.collection("submissions")
                        .document(submissionId)
                        .update(
                            mapOf(
                                "grammarReport" to grammarResult,
                                "grammarChecked" to true,
                                "grammarVisibleToStudent" to false
                            )
                        ).await()
                },
                onFailure = { /* Grammar check failed silently, teacher can run manually */ }
            )
        } catch (e: Exception) {
            // Don't fail the submission if grammar check fails
        }
    }

    suspend fun toggleGrammarVisibility(submissionId: String, visible: Boolean): Result<Unit> {
        return try {
            firestore.collection("submissions")
                .document(submissionId)
                .update("grammarVisibleToStudent", visible)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Teacher grades a student's submission. Stores the grade, feedback, and
     * flips status to "graded" so it shows up correctly on the student's side.
     */
    suspend fun gradeSubmission(
        submissionId: String,
        grade: Int,
        feedback: String
    ): Result<Unit> {
        return try {
            firestore.collection("submissions")
                .document(submissionId)
                .update(
                    mapOf(
                        "grade" to grade,
                        "feedback" to feedback,
                        "status" to "graded"
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getClassroomTopics(classroomId: String): Result<List<String>> {
        return try {
            val doc = firestore.collection("classrooms").document(classroomId).get().await()
            val topics = doc.get("topics") as? List<*> ?: emptyList<String>()
            Result.success(topics.filterIsInstance<String>())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getSubmissions(assignmentId: String): Flow<List<Submission>> = callbackFlow {
        val listener = firestore.collection("submissions")
            .whereEqualTo("assignmentId", assignmentId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val submissions = snapshot?.documents?.mapNotNull {
                    it.toObject(Submission::class.java)
                } ?: emptyList()
                trySend(submissions)
            }
        awaitClose { listener.remove() }
    }
}

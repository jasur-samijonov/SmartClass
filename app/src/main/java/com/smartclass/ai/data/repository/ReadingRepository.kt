package com.smartclass.ai.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.smartclass.ai.data.model.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ReadingRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    val currentUserId: String?
        get() = auth.currentUser?.uid

    // ============================================================
    // READING TEXTS (teacher creates, students read)
    // ============================================================

    suspend fun createReadingText(readingText: ReadingText): Result<String> {
        return try {
            val docRef = firestore.collection("classrooms")
                .document(readingText.classroomId)
                .collection("readings").document()
            val newText = readingText.copy(
                id = docRef.id,
                assignedBy = auth.currentUser?.uid ?: ""
            )
            docRef.set(newText).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getReadingTexts(classroomId: String): Flow<List<ReadingText>> = callbackFlow {
        val listener = firestore.collection("classrooms")
            .document(classroomId)
            .collection("readings")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val texts = snapshot?.documents?.mapNotNull {
                    it.toObject(ReadingText::class.java)
                } ?: emptyList()
                trySend(texts)
            }
        awaitClose { listener.remove() }
    }

    // ============================================================
    // READING TRACES (student progress)
    // ============================================================

    suspend fun saveReadingTrace(trace: ReadingTrace): Result<String> {
        return try {
            val docRef = firestore.collection("readingTraces").document()
            val newTrace = trace.copy(
                id = docRef.id,
                userId = auth.currentUser?.uid ?: ""
            )
            docRef.set(newTrace).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getTracesForText(classroomId: String, readingTextId: String): Result<List<ReadingTrace>> {
        return try {
            val docs = firestore.collection("readingTraces")
                .whereEqualTo("classroomId", classroomId)
                .whereEqualTo("readingTextId", readingTextId)
                .get().await()
            val traces = docs.documents.mapNotNull { it.toObject(ReadingTrace::class.java) }
            Result.success(traces)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMyTraces(classroomId: String): Result<List<ReadingTrace>> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not logged in"))
            val docs = firestore.collection("readingTraces")
                .whereEqualTo("userId", uid)
                .whereEqualTo("classroomId", classroomId)
                .get().await()
            val traces = docs.documents.mapNotNull { it.toObject(ReadingTrace::class.java) }
            Result.success(traces)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getAllTracesForClassroom(classroomId: String): Result<List<ReadingTrace>> {
        return try {
            val docs = firestore.collection("readingTraces")
                .whereEqualTo("classroomId", classroomId)
                .get().await()
            val traces = docs.documents.mapNotNull { it.toObject(ReadingTrace::class.java) }
            Result.success(traces)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ============================================================
    // CLASSROOMS (for classroom picker)
    // ============================================================

    suspend fun getUserClassrooms(): Result<List<Classroom>> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not logged in"))
            val docs = firestore.collection("classrooms").get().await()
            val classrooms = docs.documents.mapNotNull {
                it.toObject(Classroom::class.java)
            }.filter {
                it.teacherId == uid || it.studentIds.contains(uid)
            }
            Result.success(classrooms)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUserRole(): Result<String> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not logged in"))
            val doc = firestore.collection("users").document(uid).get().await()
            val role = doc.getString("role") ?: "student"
            Result.success(role)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getStudentProfiles(studentIds: List<String>): Result<Map<String, String>> {
        return try {
            val names = mutableMapOf<String, String>()
            for (batch in studentIds.chunked(30)) {
                val docs = firestore.collection("users")
                    .whereIn("uid", batch)
                    .get().await()
                docs.documents.forEach { doc ->
                    val uid = doc.getString("uid") ?: doc.id
                    val name = doc.getString("name") ?: "Unknown"
                    names[uid] = name
                }
            }
            Result.success(names)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ============================================================
    // READING LEADERBOARD
    // ============================================================

    suspend fun buildReadingLeaderboard(classroomId: String): Result<List<LeaderboardEntry>> {
        return try {
            val traces = getAllTracesForClassroom(classroomId).getOrThrow()
            val completedTraces = traces.filter { it.status == "completed" }

            // Group by student
            val studentGroups = completedTraces.groupBy { it.userId }

            // Get student names
            val studentIds = studentGroups.keys.toList()
            val studentNames = if (studentIds.isNotEmpty()) {
                getStudentProfiles(studentIds).getOrDefault(emptyMap())
            } else emptyMap()

            // Score: number of completed readings + average block completion quality
            data class StudentReadingScore(
                val userId: String,
                val name: String,
                val completedReadings: Int,
                val avgBlocksCompleted: Float,  // percentage
                val totalTimeSpent: Int          // seconds
            )

            val scores = studentGroups.map { (studentId, studentTraces) ->
                val avgBlockPct = studentTraces.map { trace ->
                    val totalBlocks = trace.blockTraces.size
                    if (totalBlocks > 0) 100f else 0f
                }.average().toFloat()

                val totalTime = studentTraces.sumOf { trace ->
                    trace.blockTraces.sumOf { it.timeSpentSeconds }
                }

                StudentReadingScore(
                    userId = studentId,
                    name = studentNames[studentId] ?: "Unknown",
                    completedReadings = studentTraces.size,
                    avgBlocksCompleted = avgBlockPct,
                    totalTimeSpent = totalTime
                )
            }.sortedByDescending { it.completedReadings * 100 + it.avgBlocksCompleted }

            val entries = scores.mapIndexed { index, score ->
                // Trend: compare first half vs second half of their traces by time
                val studentTraces = studentGroups[score.userId] ?: emptyList()
                val trend = calculateReadingTrend(studentTraces)

                // Score as a percentage: completedReadings weighted + engagement
                val maxReadings = scores.maxOfOrNull { it.completedReadings } ?: 1
                val pct = if (maxReadings > 0) {
                    (score.completedReadings.toFloat() / maxReadings * 100f).coerceAtMost(100f)
                } else 0f

                LeaderboardEntry(
                    userId = score.userId,
                    userName = score.name,
                    score = pct,
                    rank = index + 1,
                    trend = trend
                )
            }

            Result.success(entries)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun calculateReadingTrend(traces: List<ReadingTrace>): String {
        if (traces.size < 2) return "stable"
        val sorted = traces.sortedBy { it.completedAt }
        val mid = sorted.size / 2
        val recentCount = sorted.subList(mid, sorted.size).size
        val earlyCount = sorted.subList(0, mid).size
        // Simple: more recent completions = trending up
        return when {
            recentCount > earlyCount -> "up"
            recentCount < earlyCount -> "down"
            else -> "stable"
        }
    }

    // ============================================================
    // READING CHALLENGES
    // ============================================================

    suspend fun createChallenge(challenge: ReadingChallenge): Result<String> {
        return try {
            val docRef = firestore.collection("readingChallenges").document()
            val newChallenge = challenge.copy(
                id = docRef.id,
                createdBy = auth.currentUser?.uid ?: ""
            )
            docRef.set(newChallenge).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getChallenges(classroomId: String): Flow<List<ReadingChallenge>> = callbackFlow {
        val listener = firestore.collection("readingChallenges")
            .whereEqualTo("classroomId", classroomId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val challenges = snapshot?.documents?.mapNotNull {
                    it.toObject(ReadingChallenge::class.java)
                }?.sortedByDescending { it.createdAt } ?: emptyList()
                trySend(challenges)
            }
        awaitClose { listener.remove() }
    }

    suspend fun joinChallenge(challengeId: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not logged in"))
            val docRef = firestore.collection("readingChallenges").document(challengeId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val current = snapshot.toObject(ReadingChallenge::class.java)
                if (current != null && !current.participants.contains(uid)) {
                    transaction.update(docRef, "participants", current.participants + uid)
                }
            }.await()

            // Create initial progress entry
            val userName = try {
                val userDoc = firestore.collection("users").document(uid).get().await()
                userDoc.getString("name") ?: "Unknown"
            } catch (e: Exception) { "Unknown" }

            val progressRef = firestore.collection("readingProgress").document()
            val progress = ReadingProgress(
                id = progressRef.id,
                userId = uid,
                userName = userName,
                challengeId = challengeId,
                classroomId = ""
            )
            progressRef.set(progress).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logDailyReading(challengeId: String, bookTitle: String, minutesRead: Int, reaction: String, note: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not logged in"))
            val today = System.currentTimeMillis()

            // Save reading entry
            val entryRef = firestore.collection("readingEntries").document()
            val entry = ReadingEntry(
                id = entryRef.id,
                userId = uid,
                bookTitle = bookTitle,
                minutesRead = minutesRead,
                reaction = reaction,
                note = note,
                date = today
            )
            entryRef.set(entry).await()

            // Update progress
            val progressDocs = firestore.collection("readingProgress")
                .whereEqualTo("userId", uid)
                .whereEqualTo("challengeId", challengeId)
                .get().await()

            val progressDoc = progressDocs.documents.firstOrNull()
            if (progressDoc != null) {
                val progress = progressDoc.toObject(ReadingProgress::class.java)
                if (progress != null) {
                    val dayMs = 24 * 60 * 60 * 1000L
                    val lastRead = progress.lastReadDate
                    val isConsecutive = (today - lastRead) < (dayMs * 1.5) // allow some slack
                    val newStreak = if (isConsecutive) progress.currentStreak + 1 else 1

                    progressDoc.reference.update(
                        mapOf(
                            "daysCompleted" to progress.daysCompleted + 1,
                            "currentStreak" to newStreak,
                            "longestStreak" to maxOf(progress.longestStreak, newStreak),
                            "totalMinutesRead" to progress.totalMinutesRead + minutesRead,
                            "lastReadDate" to today
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getChallengeProgress(challengeId: String): Result<List<ReadingProgress>> {
        return try {
            val docs = firestore.collection("readingProgress")
                .whereEqualTo("challengeId", challengeId)
                .get().await()
            val progress = docs.documents.mapNotNull { it.toObject(ReadingProgress::class.java) }
            Result.success(progress.sortedByDescending { it.currentStreak })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMyProgress(challengeId: String): Result<ReadingProgress?> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not logged in"))
            val docs = firestore.collection("readingProgress")
                .whereEqualTo("userId", uid)
                .whereEqualTo("challengeId", challengeId)
                .get().await()
            val progress = docs.documents.firstOrNull()?.toObject(ReadingProgress::class.java)
            Result.success(progress)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

package com.smartclass.ai.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Gathers comprehensive student analytics data across all modules:
 * - Assignment submissions & grades
 * - Grammar errors from grammar-checked submissions
 * - Reading traces (completion, streaks, heatmap data)
 * - Speaking exam results
 * - Challenge participation & progress
 *
 * Used by the AI Assistant to generate teacher-facing student reports.
 */
class StudentAnalyticsRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    /**
     * Check if current user is a teacher
     */
    suspend fun isTeacher(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            doc.getString("role") == "teacher"
        } catch (e: Exception) { false }
    }

    /**
     * Get all classrooms the teacher owns
     */
    suspend fun getTeacherClassrooms(): List<ClassroomInfo> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return try {
            val docs = firestore.collection("classrooms").get().await()
            docs.documents.mapNotNull { doc ->
                val teacherId = doc.getString("teacherId") ?: ""
                if (teacherId == uid) {
                    ClassroomInfo(
                        id = doc.id,
                        name = doc.getString("name") ?: "",
                        studentIds = (doc.get("studentIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                    )
                } else null
            }
        } catch (e: Exception) { emptyList() }
    }

    /**
     * Get all students across teacher's classrooms
     */
    suspend fun getStudentsList(): List<StudentInfo> {
        val classrooms = getTeacherClassrooms()
        val allStudentIds = classrooms.flatMap { it.studentIds }.distinct()
        if (allStudentIds.isEmpty()) return emptyList()

        return try {
            val students = mutableListOf<StudentInfo>()
            for (batch in allStudentIds.chunked(30)) {
                val docs = firestore.collection("users")
                    .whereIn("uid", batch)
                    .get().await()
                docs.documents.forEach { doc ->
                    students.add(StudentInfo(
                        uid = doc.getString("uid") ?: doc.id,
                        name = doc.getString("name") ?: "Unknown",
                        email = doc.getString("email") ?: ""
                    ))
                }
            }
            students
        } catch (e: Exception) { emptyList() }
    }

    /**
     * Gather comprehensive analytics for a specific student.
     * Returns a structured text summary that can be fed to AI.
     */
    suspend fun gatherStudentData(studentName: String): String {
        // Find the student by name
        val students = getStudentsList()
        val student = students.find {
            it.name.equals(studentName, ignoreCase = true) ||
            it.name.contains(studentName, ignoreCase = true)
        } ?: return "Student '$studentName' not found in your classrooms."

        val classrooms = getTeacherClassrooms()
        val studentClassrooms = classrooms.filter { it.studentIds.contains(student.uid) }

        val sb = StringBuilder()
        sb.appendLine("=== STUDENT REPORT DATA: ${student.name} ===")
        sb.appendLine("Email: ${student.email}")
        sb.appendLine("Enrolled in: ${studentClassrooms.joinToString(", ") { it.name }}")
        sb.appendLine()

        // 1. Assignment grades & grammar errors
        for (classroom in studentClassrooms) {
            sb.appendLine("--- Classroom: ${classroom.name} ---")

            // Get assignments
            try {
                val assignmentDocs = firestore.collection("classrooms")
                    .document(classroom.id)
                    .collection("assignments")
                    .get().await()

                val assignments = assignmentDocs.documents.mapNotNull { doc ->
                    val id = doc.id
                    val title = doc.getString("title") ?: ""
                    val maxPoints = doc.getLong("maxPoints")?.toInt() ?: 100
                    val grammarEnabled = doc.getBoolean("grammarCheckEnabled") ?: false
                    Triple(id, title, Pair(maxPoints, grammarEnabled))
                }

                // Get student's submissions
                val submissionDocs = firestore.collection("submissions")
                    .whereEqualTo("studentId", student.uid)
                    .get().await()

                val submissions = submissionDocs.documents.mapNotNull { doc ->
                    val assignmentId = doc.getString("assignmentId") ?: ""
                    val grade = doc.getLong("grade")?.toInt()
                    val grammarReport = doc.getString("grammarReport") ?: ""
                    val grammarChecked = doc.getBoolean("grammarChecked") ?: false
                    val status = doc.getString("status") ?: ""
                    SubmissionInfo(assignmentId, grade, grammarReport, grammarChecked, status)
                }

                sb.appendLine("  Assignments: ${assignments.size} total")

                var totalGrade = 0
                var gradedCount = 0
                val grammarErrors = mutableListOf<String>()

                for ((assignmentId, title, meta) in assignments) {
                    val (maxPoints, _) = meta
                    val submission = submissions.find { it.assignmentId == assignmentId }
                    if (submission != null) {
                        val gradeText = if (submission.grade != null) {
                            totalGrade += submission.grade
                            gradedCount++
                            "${submission.grade}/$maxPoints"
                        } else "submitted, not graded"
                        sb.appendLine("  - $title: $gradeText (${submission.status})")

                        // Collect grammar errors
                        if (submission.grammarChecked && submission.grammarReport.isNotEmpty()) {
                            grammarErrors.add("$title: ${submission.grammarReport.take(200)}")
                        }
                    } else {
                        sb.appendLine("  - $title: NOT SUBMITTED")
                    }
                }

                if (gradedCount > 0) {
                    val avg = totalGrade.toFloat() / gradedCount
                    sb.appendLine("  Average grade: %.1f".format(avg))
                }

                if (grammarErrors.isNotEmpty()) {
                    sb.appendLine("  Grammar issues found:")
                    grammarErrors.forEach { sb.appendLine("    $it") }
                }
            } catch (e: Exception) {
                sb.appendLine("  (Failed to load assignments: ${e.message})")
            }
        }

        // 2. Reading traces
        sb.appendLine()
        sb.appendLine("--- Reading Activity ---")
        try {
            val traceDocs = firestore.collection("readingTraces")
                .whereEqualTo("userId", student.uid)
                .get().await()

            val completedReadings = traceDocs.documents.count {
                it.getString("status") == "completed"
            }
            val totalBlocks = traceDocs.documents.sumOf { doc ->
                (doc.get("blockTraces") as? List<*>)?.size ?: 0
            }
            val totalTime = traceDocs.documents.sumOf { doc ->
                val blockTraces = doc.get("blockTraces") as? List<*> ?: emptyList<Any>()
                blockTraces.sumOf { bt ->
                    ((bt as? Map<*, *>)?.get("timeSpentSeconds") as? Long)?.toInt() ?: 0
                }
            }

            sb.appendLine("  Completed readings: $completedReadings")
            sb.appendLine("  Total blocks read: $totalBlocks")
            sb.appendLine("  Total reading time: ${totalTime / 60} minutes")

            // Check highlight quality
            var validHighlights = 0
            var totalHighlights = 0
            traceDocs.documents.forEach { doc ->
                val blockTraces = doc.get("blockTraces") as? List<*> ?: emptyList<Any>()
                blockTraces.forEach { bt ->
                    val map = bt as? Map<*, *>
                    if (map != null) {
                        totalHighlights++
                        if (map["highlightValid"] == true) validHighlights++
                    }
                }
            }
            if (totalHighlights > 0) {
                val quality = (validHighlights.toFloat() / totalHighlights * 100).toInt()
                sb.appendLine("  Highlight quality: $quality% genuine ($validHighlights/$totalHighlights)")
            }
        } catch (e: Exception) {
            sb.appendLine("  (Failed to load reading data: ${e.message})")
        }

        // 3. Reading challenge progress
        sb.appendLine()
        sb.appendLine("--- Challenge Progress ---")
        try {
            val progressDocs = firestore.collection("readingProgress")
                .whereEqualTo("userId", student.uid)
                .get().await()

            if (progressDocs.isEmpty) {
                sb.appendLine("  No challenge participation")
            } else {
                progressDocs.documents.forEach { doc ->
                    val days = doc.getLong("daysCompleted")?.toInt() ?: 0
                    val streak = doc.getLong("currentStreak")?.toInt() ?: 0
                    val longestStreak = doc.getLong("longestStreak")?.toInt() ?: 0
                    val totalMin = doc.getLong("totalMinutesRead")?.toInt() ?: 0
                    sb.appendLine("  Days completed: $days | Current streak: $streak | Longest: $longestStreak | Total: ${totalMin}min")
                }
            }
        } catch (e: Exception) {
            sb.appendLine("  (Failed to load challenge data)")
        }

        // 4. Speaking exam results (if any)
        sb.appendLine()
        sb.appendLine("--- Speaking Exams ---")
        try {
            val speakingDocs = firestore.collection("speakingResults")
                .whereEqualTo("userId", student.uid)
                .get().await()

            if (speakingDocs.isEmpty) {
                sb.appendLine("  No speaking exams taken")
            } else {
                speakingDocs.documents.forEach { doc ->
                    val topic = doc.getString("topic") ?: "Unknown"
                    val score = doc.getLong("score")?.toInt()
                    val feedback = doc.getString("feedback") ?: ""
                    sb.appendLine("  - $topic: ${score ?: "not scored"}")
                    if (feedback.isNotEmpty()) {
                        sb.appendLine("    Feedback: ${feedback.take(150)}")
                    }
                }
            }
        } catch (e: Exception) {
            sb.appendLine("  (No speaking data available)")
        }

        sb.appendLine()
        sb.appendLine("=== END OF DATA ===")
        return sb.toString()
    }

    /**
     * Gather overview of ALL students for a class summary
     */
    suspend fun gatherClassOverview(): String {
        val classrooms = getTeacherClassrooms()
        if (classrooms.isEmpty()) return "You don't have any classrooms yet."

        val students = getStudentsList()
        val sb = StringBuilder()
        sb.appendLine("=== CLASS OVERVIEW ===")

        for (classroom in classrooms) {
            sb.appendLine("\n--- ${classroom.name} (${classroom.studentIds.size} students) ---")

            // Get assignments
            try {
                val assignmentDocs = firestore.collection("classrooms")
                    .document(classroom.id)
                    .collection("assignments")
                    .get().await()
                sb.appendLine("  Total assignments: ${assignmentDocs.size()}")

                // Get all submissions for this class's assignments
                val assignmentIds = assignmentDocs.documents.map { it.id }
                var totalSubmissions = 0
                var totalGraded = 0

                for (assignmentId in assignmentIds) {
                    val subs = firestore.collection("submissions")
                        .whereEqualTo("assignmentId", assignmentId)
                        .get().await()
                    totalSubmissions += subs.size()
                    totalGraded += subs.documents.count { it.getLong("grade") != null }
                }

                val expectedSubmissions = assignmentDocs.size() * classroom.studentIds.size
                sb.appendLine("  Submission rate: $totalSubmissions/$expectedSubmissions")
                sb.appendLine("  Graded: $totalGraded")

            } catch (e: Exception) {
                sb.appendLine("  (Failed to load assignment data)")
            }

            // Reading activity
            try {
                val traceDocs = firestore.collection("readingTraces")
                    .whereEqualTo("classroomId", classroom.id)
                    .get().await()
                val activeReaders = traceDocs.documents.map { it.getString("userId") }.distinct().size
                sb.appendLine("  Active readers: $activeReaders/${classroom.studentIds.size}")
            } catch (e: Exception) { }
        }

        sb.appendLine("\nStudent list:")
        students.forEach { sb.appendLine("  - ${it.name}") }
        sb.appendLine("\n=== END OF OVERVIEW ===")
        return sb.toString()
    }

    // Data classes
    data class ClassroomInfo(val id: String, val name: String, val studentIds: List<String>)
    data class StudentInfo(val uid: String, val name: String, val email: String)
    data class SubmissionInfo(
        val assignmentId: String,
        val grade: Int?,
        val grammarReport: String,
        val grammarChecked: Boolean,
        val status: String
    )
}

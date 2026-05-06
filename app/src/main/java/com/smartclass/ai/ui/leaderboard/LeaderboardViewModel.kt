package com.smartclass.ai.ui.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.model.LeaderboardEntry
import com.smartclass.ai.data.model.Submission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class LeaderboardUiState(
    val isLoading: Boolean = true,
    val selectedCategory: Int = 0,
    val classrooms: List<Classroom> = emptyList(),
    val entries: Map<String, List<LeaderboardEntry>> = emptyMap(),
    val error: String? = null
)

class LeaderboardViewModel : ViewModel() {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _uiState = MutableStateFlow(LeaderboardUiState())
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    // Dynamic: "overall" + one per classroom
    var categories = listOf("overall")
        private set
    var categoryLabels = listOf("Overall")
        private set

    init {
        loadLeaderboard()
    }

    fun selectCategory(index: Int) {
        _uiState.value = _uiState.value.copy(selectedCategory = index)
    }

    private fun loadLeaderboard() {
        viewModelScope.launch {
            try {
                val uid = auth.currentUser?.uid ?: return@launch

                // 1. Fetch all classrooms user belongs to
                val classroomDocs = firestore.collection("classrooms").get().await()
                val allClassrooms = classroomDocs.documents.mapNotNull {
                    it.toObject(Classroom::class.java)
                }.filter {
                    it.teacherId == uid || it.studentIds.contains(uid)
                }

                // Build category lists: "overall" + each classroom
                val cats = mutableListOf("overall")
                val labels = mutableListOf("Overall")
                allClassrooms.forEach { classroom ->
                    cats.add(classroom.id)
                    labels.add(classroom.name)
                }
                categories = cats
                categoryLabels = labels

                // 2. Fetch all assignments from these classrooms
                val assignmentMap = mutableMapOf<String, Assignment>() // assignmentId -> Assignment
                val classroomAssignments = mutableMapOf<String, MutableList<String>>() // classroomId -> list of assignmentIds

                for (classroom in allClassrooms) {
                    val assignDocs = firestore.collection("classrooms")
                        .document(classroom.id)
                        .collection("assignments")
                        .get().await()
                    val assignments = assignDocs.documents.mapNotNull {
                        it.toObject(Assignment::class.java)
                    }
                    classroomAssignments[classroom.id] = assignments.map { it.id }.toMutableList()
                    assignments.forEach { assignmentMap[it.id] = it }
                }

                if (assignmentMap.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        classrooms = allClassrooms,
                        entries = emptyMap()
                    )
                    return@launch
                }

                // 3. Fetch all graded submissions for these assignments
                // Firestore whereIn has a limit of 30, so batch if needed
                val allSubmissions = mutableListOf<Submission>()
                val assignmentIds = assignmentMap.keys.toList()
                for (batch in assignmentIds.chunked(30)) {
                    val subDocs = firestore.collection("submissions")
                        .whereIn("assignmentId", batch)
                        .get().await()
                    allSubmissions.addAll(
                        subDocs.documents.mapNotNull { it.toObject(Submission::class.java) }
                    )
                }

                // Only consider graded submissions
                val gradedSubmissions = allSubmissions.filter { it.grade != null }

                // 4. Collect all student user profiles for name resolution
                val studentIds = gradedSubmissions.map { it.studentId }.distinct()
                val studentNames = mutableMapOf<String, String>()
                for (batch in studentIds.chunked(30)) {
                    val userDocs = firestore.collection("users")
                        .whereIn("uid", batch)
                        .get().await()
                    userDocs.documents.forEach { doc ->
                        val docUid = doc.getString("uid") ?: doc.id
                        val name = doc.getString("name") ?: "Unknown"
                        studentNames[docUid] = name
                    }
                }

                // 5. Build entries per category

                // Overall: all graded submissions across all classrooms
                val overallEntries = buildRankedEntries(gradedSubmissions, assignmentMap, studentNames)

                val entriesMap = mutableMapOf<String, List<LeaderboardEntry>>()
                entriesMap["overall"] = overallEntries

                // Per classroom
                for (classroom in allClassrooms) {
                    val classAssignIds = classroomAssignments[classroom.id] ?: emptyList()
                    val classSubs = gradedSubmissions.filter { it.assignmentId in classAssignIds }
                    entriesMap[classroom.id] = buildRankedEntries(classSubs, assignmentMap, studentNames)
                }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    classrooms = allClassrooms,
                    entries = entriesMap
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    private fun buildRankedEntries(
        submissions: List<Submission>,
        assignmentMap: Map<String, Assignment>,
        studentNames: Map<String, String>
    ): List<LeaderboardEntry> {
        // Group by student
        val studentGroups = submissions.groupBy { it.studentId }

        data class StudentScore(
            val userId: String,
            val name: String,
            val avgPercentage: Float,
            val totalSubmissions: Int
        )

        val scores = studentGroups.map { (studentId, subs) ->
            val percentages = subs.mapNotNull { sub ->
                val maxPoints = assignmentMap[sub.assignmentId]?.maxPoints ?: 100
                if (maxPoints > 0 && sub.grade != null) {
                    (sub.grade.toFloat() / maxPoints) * 100f
                } else null
            }
            val avg = if (percentages.isNotEmpty()) percentages.average().toFloat() else 0f
            StudentScore(
                userId = studentId,
                name = studentNames[studentId] ?: subs.firstOrNull()?.studentName ?: "Unknown",
                avgPercentage = avg,
                totalSubmissions = subs.size
            )
        }.sortedByDescending { it.avgPercentage }

        // Determine trend based on first half vs second half of submissions
        return scores.mapIndexed { index, score ->
            val subs = studentGroups[score.userId] ?: emptyList()
            val trend = calculateTrend(subs, assignmentMap)
            LeaderboardEntry(
                userId = score.userId,
                userName = score.name,
                score = score.avgPercentage,
                rank = index + 1,
                trend = trend
            )
        }
    }

    private fun calculateTrend(
        submissions: List<Submission>,
        assignmentMap: Map<String, Assignment>
    ): String {
        if (submissions.size < 2) return "stable"
        val sorted = submissions.sortedBy { it.submittedAt }
        val mid = sorted.size / 2
        val firstHalf = sorted.subList(0, mid)
        val secondHalf = sorted.subList(mid, sorted.size)

        fun avgPct(subs: List<Submission>): Float {
            val pcts = subs.mapNotNull { sub ->
                val max = assignmentMap[sub.assignmentId]?.maxPoints ?: 100
                if (max > 0 && sub.grade != null) (sub.grade.toFloat() / max) * 100f else null
            }
            return if (pcts.isNotEmpty()) pcts.average().toFloat() else 0f
        }

        val earlyAvg = avgPct(firstHalf)
        val recentAvg = avgPct(secondHalf)
        val diff = recentAvg - earlyAvg

        return when {
            diff > 3f -> "up"
            diff < -3f -> "down"
            else -> "stable"
        }
    }
}

package com.smartclass.ai.ui.assignment

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.Submission
import com.smartclass.ai.data.repository.AssignmentRepository
import com.smartclass.ai.data.repository.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AssignmentDetailUiState(
    val assignment: Assignment? = null,
    val isTeacher: Boolean = false,
    val isLoading: Boolean = true,

    // Student submission
    val submissionText: String = "",
    val submissionAttachments: List<Pair<Uri, String>> = emptyList(), // uri to filename
    val mySubmission: Submission? = null,
    val isSubmitting: Boolean = false,

    // Teacher: all submissions
    val submissions: List<Submission> = emptyList(),

    // Grading dialog
    val gradingSubmission: Submission? = null,
    val gradingGrade: String = "",
    val gradingFeedback: String = "",
    val gradingInProgress: Boolean = false,

    val error: String? = null
)

class AssignmentDetailViewModel : ViewModel() {
    private val repository = AssignmentRepository()
    private val notificationRepository = NotificationRepository()
    private val auth = FirebaseAuth.getInstance()

    private val _uiState = MutableStateFlow(AssignmentDetailUiState())
    val uiState: StateFlow<AssignmentDetailUiState> = _uiState.asStateFlow()

    fun loadAssignment(classroomId: String, assignmentId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            try {
                // Check user role
                val uid = auth.currentUser?.uid ?: ""
                val userDoc = FirebaseFirestore.getInstance()
                    .collection("users").document(uid).get().await()
                val role = userDoc.getString("role") ?: "student"
                val isTeacher = role == "teacher"

                // Load assignment
                repository.getAssignment(classroomId, assignmentId).fold(
                    onSuccess = { assignment ->
                        _uiState.value = _uiState.value.copy(
                            assignment = assignment,
                            isTeacher = isTeacher,
                            isLoading = false
                        )
                    },
                    onFailure = {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = it.message
                        )
                    }
                )

                // Load submissions
                viewModelScope.launch {
                    repository.getSubmissions(assignmentId).collect { submissions ->
                        if (isTeacher) {
                            _uiState.value = _uiState.value.copy(submissions = submissions)
                        } else {
                            // Find my submission
                            val mySubmission = submissions.find { it.studentId == uid }
                            _uiState.value = _uiState.value.copy(mySubmission = mySubmission)
                        }
                    }
                }

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    fun updateSubmissionText(text: String) {
        _uiState.value = _uiState.value.copy(submissionText = text)
    }

    fun addSubmissionAttachment(uri: Uri, fileName: String) {
        _uiState.value = _uiState.value.copy(
            submissionAttachments = _uiState.value.submissionAttachments + (uri to fileName)
        )
    }

    fun removeSubmissionAttachment(index: Int) {
        val updated = _uiState.value.submissionAttachments.toMutableList()
        updated.removeAt(index)
        _uiState.value = _uiState.value.copy(submissionAttachments = updated)
    }

    // ── Grading (teacher) ──────────────────────────────────────────────

    fun openGradingDialog(submission: Submission) {
        _uiState.value = _uiState.value.copy(
            gradingSubmission = submission,
            gradingGrade = submission.grade?.toString().orEmpty(),
            gradingFeedback = submission.feedback,
            error = null
        )
    }

    fun closeGradingDialog() {
        _uiState.value = _uiState.value.copy(
            gradingSubmission = null,
            gradingGrade = "",
            gradingFeedback = "",
            gradingInProgress = false
        )
    }

    fun updateGradingGrade(value: String) {
        // Only accept digits, up to 4 chars (enough for points up to 9999)
        val cleaned = value.filter { it.isDigit() }.take(4)
        _uiState.value = _uiState.value.copy(gradingGrade = cleaned)
    }

    fun updateGradingFeedback(value: String) {
        _uiState.value = _uiState.value.copy(gradingFeedback = value)
    }

    fun submitGrade(classroomId: String) {
        val state = _uiState.value
        val target = state.gradingSubmission ?: return
        val gradeInt = state.gradingGrade.toIntOrNull()
        val maxPoints = state.assignment?.maxPoints ?: 100

        if (gradeInt == null) {
            _uiState.value = state.copy(error = "Enter a valid number")
            return
        }
        if (gradeInt < 0 || gradeInt > maxPoints) {
            _uiState.value = state.copy(error = "Grade must be between 0 and $maxPoints")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(gradingInProgress = true, error = null)
            repository.gradeSubmission(target.id, gradeInt, state.gradingFeedback.trim()).fold(
                onSuccess = {
                    // Notify the student so they see the bell badge update
                    val title = state.assignment?.title.orEmpty()
                    notificationRepository.notifyStudents(
                        studentIds  = listOf(target.studentId),
                        classroomId = classroomId,
                        title       = "Your work has been graded",
                        message     = if (title.isNotBlank())
                            "Grade for \"$title\": $gradeInt/$maxPoints"
                        else
                            "Grade: $gradeInt/$maxPoints",
                        type        = "grade"
                    )
                    closeGradingDialog()
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(
                        gradingInProgress = false,
                        error = it.message ?: "Couldn't save grade"
                    )
                }
            )
        }
    }

    fun submitAssignment(classroomId: String) {
        val assignment = _uiState.value.assignment ?: return
        val uid = auth.currentUser?.uid ?: return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, error = null)

            try {
                // Upload attachments first
                val uploadedUrls = mutableListOf<String>()
                for ((uri, _) in _uiState.value.submissionAttachments) {
                    repository.uploadAttachment(classroomId, uri).fold(
                        onSuccess = { url -> uploadedUrls.add(url) },
                        onFailure = { /* skip failed uploads */ }
                    )
                }

                // Get student name
                val userName = try {
                    val userDoc = FirebaseFirestore.getInstance()
                        .collection("users").document(uid).get().await()
                    userDoc.getString("name") ?: "Unknown"
                } catch (e: Exception) { "Unknown" }

                val submission = Submission(
                    assignmentId = assignment.id,
                    studentId = uid,
                    studentName = userName,
                    content = _uiState.value.submissionText,
                    attachmentUrls = uploadedUrls
                )

                repository.submitAssignment(submission, classroomId).fold(
                    onSuccess = {
                        _uiState.value = _uiState.value.copy(
                            isSubmitting = false,
                            submissionText = "",
                            submissionAttachments = emptyList()
                        )
                    },
                    onFailure = {
                        _uiState.value = _uiState.value.copy(
                            isSubmitting = false,
                            error = it.message ?: "Failed to submit"
                        )
                    }
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    error = e.message ?: "Failed to submit"
                )
            }
        }
    }
}

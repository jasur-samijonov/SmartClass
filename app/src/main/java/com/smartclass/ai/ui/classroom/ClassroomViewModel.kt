package com.smartclass.ai.ui.classroom
import android.net.Uri
import com.smartclass.ai.data.model.User
import com.smartclass.ai.data.repository.AuthRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartclass.ai.data.model.Announcement
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.model.Lesson
import com.smartclass.ai.data.model.Submission
import com.smartclass.ai.data.repository.AssignmentRepository
import com.smartclass.ai.data.repository.ClassroomRepository
import com.smartclass.ai.data.repository.LessonRepository
import com.smartclass.ai.data.repository.NotificationRepository
import com.smartclass.ai.util.FcmSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ClassroomUiState(
    val isLoading: Boolean = true,
    val classroom: Classroom? = null,
    val announcements: List<Announcement> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val students: List<User> = emptyList(),
    val submissions: List<Submission> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val currentUser: User? = null,
    val selectedTab: Int = 0,
    val error: String? = null,
    val announcementText: String = "",
    val showCreateLessonDialog: Boolean = false,
    // Set to the Jitsi room ID right after creating a live lesson so the UI can
    // auto-launch the call for the teacher. Cleared once the intent is fired.
    val pendingJitsiRoomId: String? = null,
    // Content type picker
    val showContentTypePicker: Boolean = false,
    // When the picker was opened from a topic header, pre-assign new content to this topic
    val pendingTopicForContent: String = "",
    // Topic management
    val showCreateTopicDialog: Boolean = false
)

class ClassroomViewModel : ViewModel() {
    private val classroomRepository = ClassroomRepository()
    private val assignmentRepository = AssignmentRepository()
    private val authRepository = AuthRepository()
    private val lessonRepository = LessonRepository()
    private val notificationRepository = NotificationRepository()
    private val _uiState = MutableStateFlow(ClassroomUiState())
    val uiState: StateFlow<ClassroomUiState> = _uiState.asStateFlow()

    fun loadClassroom(classroomId: String) {
        // Load current user profile
        viewModelScope.launch {
            authRepository.currentUser?.uid?.let { uid ->
                authRepository.getUserProfile(uid).fold(
                    onSuccess = { user ->
                        _uiState.value = _uiState.value.copy(currentUser = user)
                    },
                    onFailure = { }
                )
            }
        }

        viewModelScope.launch {
            classroomRepository.getClassroom(classroomId).fold(
                onSuccess = { classroom ->
                    val uniqueStudentIds = classroom.studentIds.distinct()
                    val deduplicatedClassroom = classroom.copy(studentIds = uniqueStudentIds)
                    _uiState.value = _uiState.value.copy(classroom = deduplicatedClassroom, isLoading = false)
                    loadStudentProfiles(uniqueStudentIds)
                    if (classroom.teacherId.isNotBlank()) {
                        loadTeacherName(classroom)
                    }
                    // Ensure this device is subscribed to the classroom FCM topic
                    // (covers students who joined before topic subscription was added)
                    classroomRepository.subscribeToClassroomTopic(classroomId)
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(error = error.message, isLoading = false)
                }
            )
        }
        viewModelScope.launch {
            classroomRepository.getAnnouncements(classroomId).collect { announcements ->
                _uiState.value = _uiState.value.copy(announcements = announcements)
            }
        }
        viewModelScope.launch {
            assignmentRepository.getAssignments(classroomId).collect { assignments ->
                _uiState.value = _uiState.value.copy(assignments = assignments)
                loadAllSubmissions(assignments)
            }
        }
        viewModelScope.launch {
            lessonRepository.getLessons(classroomId).collect { lessons ->
                _uiState.value = _uiState.value.copy(lessons = lessons)
            }
        }
    }

    private fun loadAllSubmissions(assignments: List<Assignment>) {
        for (assignment in assignments) {
            viewModelScope.launch {
                assignmentRepository.getSubmissions(assignment.id).collect { subs ->
                    val currentSubs = _uiState.value.submissions
                        .filter { it.assignmentId != assignment.id }
                    _uiState.value = _uiState.value.copy(
                        submissions = currentSubs + subs
                    )
                }
            }
        }
    }

    private fun loadTeacherName(classroom: Classroom) {
        viewModelScope.launch {
            authRepository.getUserProfile(classroom.teacherId).fold(
                onSuccess = { teacher ->
                    _uiState.value = _uiState.value.copy(
                        classroom = _uiState.value.classroom?.copy(teacherName = teacher.name)
                    )
                },
                onFailure = { }
            )
        }
    }

    private fun loadStudentProfiles(studentIds: List<String>) {
        viewModelScope.launch {
            val students = studentIds.mapNotNull { uid ->
                authRepository.getUserProfile(uid).getOrNull()
            }
            _uiState.value = _uiState.value.copy(students = students)
        }
    }

    fun toggleGrammarVisibility(submissionId: String, visible: Boolean) {
        viewModelScope.launch {
            assignmentRepository.toggleGrammarVisibility(submissionId, visible)
        }
    }

    // ============================================================
    // CONTENT TYPE PICKER (Assignment / Quiz / Material / Topic)
    // ============================================================

    /** Opens the content-type picker without a pre-selected topic. */
    fun showContentTypePicker() {
        _uiState.value = _uiState.value.copy(showContentTypePicker = true, pendingTopicForContent = "")
    }

    /**
     * Opens the content-type picker pre-bound to [topicName].
     * Whatever the teacher creates will be placed inside that topic automatically.
     */
    fun showContentTypePickerForTopic(topicName: String) {
        _uiState.value = _uiState.value.copy(showContentTypePicker = true, pendingTopicForContent = topicName)
    }

    fun hideContentTypePicker() {
        _uiState.value = _uiState.value.copy(showContentTypePicker = false, pendingTopicForContent = "")
    }

    // ============================================================
    // TOPIC MANAGEMENT
    // ============================================================

    fun showCreateTopicDialog() {
        _uiState.value = _uiState.value.copy(showCreateTopicDialog = true, showContentTypePicker = false)
    }

    fun hideCreateTopicDialog() {
        _uiState.value = _uiState.value.copy(showCreateTopicDialog = false)
    }

    fun createTopic(classroomId: String, topicName: String) {
        if (topicName.isBlank()) return
        val currentTopics = _uiState.value.classroom?.topics ?: emptyList()
        if (currentTopics.contains(topicName)) {
            _uiState.value = _uiState.value.copy(showCreateTopicDialog = false)
            return
        }
        viewModelScope.launch {
            classroomRepository.addTopic(classroomId, topicName).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        classroom = _uiState.value.classroom?.copy(
                            topics = currentTopics + topicName
                        ),
                        showCreateTopicDialog = false
                    )
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(error = it.message, showCreateTopicDialog = false)
                }
            )
        }
    }

    fun showCreateLessonDialog() {
        _uiState.value = _uiState.value.copy(showCreateLessonDialog = true)
    }

    fun hideCreateLessonDialog() {
        _uiState.value = _uiState.value.copy(showCreateLessonDialog = false)
    }

    fun createLiveLesson(classroomId: String, title: String) {
        viewModelScope.launch {
            val roomId = "smartclass-${classroomId.take(8)}-${System.currentTimeMillis()}"
            val lesson = Lesson(
                classroomId = classroomId,
                title = title,
                type = "live",
                jitsiRoomId = roomId,
                isLive = true,
                teacherName = _uiState.value.classroom?.teacherName ?: "Teacher"
            )
            lessonRepository.createLesson(lesson)
            // Close dialog AND signal the UI to auto-launch Jitsi for the teacher.
            // The teacher shouldn't have to hunt for the "Join Now" button.
            _uiState.value = _uiState.value.copy(
                showCreateLessonDialog = false,
                pendingJitsiRoomId = roomId
            )
            // Notify all enrolled students that the live lesson has started
            val studentIds = _uiState.value.classroom?.studentIds ?: emptyList()
            val classroomName = _uiState.value.classroom?.name ?: "Your class"
            val liveTitle = "🔴 Live Lesson Started"
            val liveMessage = "$classroomName: \"$title\" is live now — join from the Lessons tab!"
            notificationRepository.notifyStudents(
                studentIds = studentIds,
                classroomId = classroomId,
                title = liveTitle,
                message = liveMessage,
                type = "live_lesson"
            )
            // Also send FCM push so students get system notification even when app is closed
            FcmSender.sendToClassroom(classroomId, liveTitle, liveMessage, mapOf("type" to "live_lesson"))
        }
    }

    /** Called by the UI after it has launched the Jitsi intent so we don't re-fire it. */
    fun clearPendingJitsiRoom() {
        _uiState.value = _uiState.value.copy(pendingJitsiRoomId = null)
    }

    fun endLiveLesson(classroomId: String, lessonId: String) {
        viewModelScope.launch {
            lessonRepository.updateLessonLiveStatus(classroomId, lessonId, false)
        }
    }

    fun uploadRecordedLesson(classroomId: String, title: String, videoUri: Uri) {
        viewModelScope.launch {
            val lesson = Lesson(
                classroomId = classroomId,
                title = title,
                type = "recorded",
                isLive = false,
                teacherName = _uiState.value.classroom?.teacherName ?: "Teacher"
            )
            lessonRepository.createLesson(lesson).fold(
                onSuccess = { lessonId ->
                    // Upload video to Firebase Storage then update lesson with URL
                    lessonRepository.uploadRecordingAndUpdate(classroomId, lessonId, videoUri)
                    _uiState.value = _uiState.value.copy(showCreateLessonDialog = false)
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(error = it.message)
                }
            )
        }
    }

    fun selectTab(index: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = index)
    }

    fun updateAnnouncementText(text: String) {
        _uiState.value = _uiState.value.copy(announcementText = text)
    }

    fun postAnnouncement(classroomId: String, authorName: String) {
        val text = _uiState.value.announcementText
        if (text.isBlank()) return
        val isTeacher = _uiState.value.currentUser?.role == "teacher"
        viewModelScope.launch {
            val announcement = Announcement(
                classroomId = classroomId,
                title = "Announcement",
                content = text,
                authorId = _uiState.value.currentUser?.uid ?: "",
                authorName = authorName
            )
            classroomRepository.postAnnouncement(announcement)
            _uiState.value = _uiState.value.copy(announcementText = "")
            // Only teacher posts trigger notifications (student chat posts don't)
            if (isTeacher) {
                val studentIds = _uiState.value.classroom?.studentIds ?: emptyList()
                val classroomName = _uiState.value.classroom?.name ?: "Your class"
                val annTitle = "📢 $classroomName"
                val annMessage = text.take(120)
                notificationRepository.notifyStudents(
                    studentIds = studentIds,
                    classroomId = classroomId,
                    title = annTitle,
                    message = annMessage,
                    type = "announcement"
                )
                // FCM push for closed-app delivery
                FcmSender.sendToClassroom(classroomId, annTitle, annMessage, mapOf("type" to "announcement"))
            }
        }
    }
}

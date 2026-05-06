package com.smartclass.ai.ui.assignment

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.AttachmentItem
import com.smartclass.ai.data.repository.AssignmentRepository
import com.smartclass.ai.data.repository.NotificationRepository
import com.smartclass.ai.util.FcmSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CreateAssignmentUiState(
    val title: String = "",
    val description: String = "",
    val maxPoints: String = "100",
    val dueDate: Long = 0L,
    val topic: String = "",
    val type: String = "assignment",        // "assignment", "quiz", "material"
    val availableTopics: List<String> = emptyList(), // loaded from classroom
    val showTopicDropdown: Boolean = false,
    val grammarCheckEnabled: Boolean = false,
    val attachments: List<AttachmentItem> = emptyList(),
    val fileUris: List<Uri> = emptyList(),
    val linkAttachments: List<String> = emptyList(),
    val showDatePicker: Boolean = false,
    val showLinkDialog: Boolean = false,
    val isLoading: Boolean = false,
    val isUploading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

class AssignmentViewModel : ViewModel() {
    private val repository = AssignmentRepository()
    private val notificationRepository = NotificationRepository()

    private val _uiState = MutableStateFlow(CreateAssignmentUiState())
    val uiState: StateFlow<CreateAssignmentUiState> = _uiState.asStateFlow()

    fun updateTitle(title: String) {
        _uiState.value = _uiState.value.copy(title = title)
    }

    fun updateDescription(desc: String) {
        _uiState.value = _uiState.value.copy(description = desc)
    }

    fun updateMaxPoints(points: String) {
        _uiState.value = _uiState.value.copy(maxPoints = points)
    }

    fun updateDueDate(date: Long) {
        _uiState.value = _uiState.value.copy(dueDate = date, showDatePicker = false)
    }

    fun clearDueDate() {
        _uiState.value = _uiState.value.copy(dueDate = 0L)
    }

    fun showDatePicker() {
        _uiState.value = _uiState.value.copy(showDatePicker = true)
    }

    fun hideDatePicker() {
        _uiState.value = _uiState.value.copy(showDatePicker = false)
    }

    fun updateTopic(topic: String) {
        _uiState.value = _uiState.value.copy(topic = topic, showTopicDropdown = false)
    }

    fun setType(type: String) {
        _uiState.value = _uiState.value.copy(type = type)
    }

    fun setAvailableTopics(topics: List<String>) {
        _uiState.value = _uiState.value.copy(availableTopics = topics)
    }

    fun showTopicDropdown() {
        _uiState.value = _uiState.value.copy(showTopicDropdown = true)
    }

    fun hideTopicDropdown() {
        _uiState.value = _uiState.value.copy(showTopicDropdown = false)
    }

    fun toggleGrammarCheck(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(grammarCheckEnabled = enabled)
    }

    // File attachments
    fun addFileAttachment(uri: Uri, fileName: String, fileSize: Long) {
        val attachment = AttachmentItem(
            name = fileName,
            url = uri.toString(),
            type = "file",
            fileSize = fileSize
        )
        _uiState.value = _uiState.value.copy(
            attachments = _uiState.value.attachments + attachment,
            fileUris = _uiState.value.fileUris + uri
        )
    }

    fun removeAttachment(index: Int) {
        val attachments = _uiState.value.attachments.toMutableList()
        val fileUris = _uiState.value.fileUris.toMutableList()
        val removed = attachments.removeAt(index)
        if (removed.type == "file" && fileUris.size > index) {
            // Find and remove the corresponding URI
            val fileIndex = _uiState.value.attachments.take(index + 1).count { it.type == "file" } - 1
            if (fileIndex >= 0 && fileIndex < fileUris.size) {
                fileUris.removeAt(fileIndex)
            }
        }
        _uiState.value = _uiState.value.copy(
            attachments = attachments,
            fileUris = fileUris
        )
    }

    // Link attachments
    fun showLinkDialog() {
        _uiState.value = _uiState.value.copy(showLinkDialog = true)
    }

    fun hideLinkDialog() {
        _uiState.value = _uiState.value.copy(showLinkDialog = false)
    }

    fun addLinkAttachment(url: String) {
        val displayName = url
            .removePrefix("https://").removePrefix("http://")
            .take(40)
            .let { if (it.length == 40) "$it..." else it }

        val attachment = AttachmentItem(
            name = displayName,
            url = url,
            type = "link"
        )
        _uiState.value = _uiState.value.copy(
            attachments = _uiState.value.attachments + attachment,
            linkAttachments = _uiState.value.linkAttachments + url,
            showLinkDialog = false
        )
    }

    fun loadClassroomTopics(classroomId: String) {
        viewModelScope.launch {
            repository.getClassroomTopics(classroomId).fold(
                onSuccess = { topics -> _uiState.value = _uiState.value.copy(availableTopics = topics) },
                onFailure = { /* fail silently */ }
            )
        }
    }

    fun createAssignment(classroomId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            try {
                // Upload files first if any
                val uploadedUrls = mutableListOf<String>()
                if (_uiState.value.fileUris.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(isUploading = true)
                    for (uri in _uiState.value.fileUris) {
                        val result = repository.uploadAttachment(classroomId, uri)
                        result.fold(
                            onSuccess = { url -> uploadedUrls.add(url) },
                            onFailure = { /* skip failed uploads */ }
                        )
                    }
                    _uiState.value = _uiState.value.copy(isUploading = false)
                }

                val isMaterial = _uiState.value.type == "material"
                val assignment = Assignment(
                    classroomId = classroomId,
                    title = _uiState.value.title,
                    description = _uiState.value.description,
                    maxPoints = if (isMaterial) 0 else (_uiState.value.maxPoints.toIntOrNull() ?: 100),
                    dueDate = if (isMaterial) 0L else _uiState.value.dueDate,
                    topic = _uiState.value.topic,
                    type = _uiState.value.type,
                    attachmentUrls = uploadedUrls,
                    linkAttachments = _uiState.value.linkAttachments,
                    grammarCheckEnabled = if (isMaterial) false else _uiState.value.grammarCheckEnabled
                )
                repository.createAssignment(assignment).fold(
                    onSuccess = {
                        _uiState.value = _uiState.value.copy(isLoading = false, isSuccess = true)
                        // Notify enrolled students about the new content
                        val (notifTitle, notifType) = when (_uiState.value.type) {
                            "quiz"     -> "📝 New Quiz" to "quiz"
                            "material" -> "📎 New Material" to "material"
                            else       -> "📋 New Assignment" to "assignment"
                        }
                        val notifMessage = "${_uiState.value.title}: ${_uiState.value.description.take(80)}"
                            .trimEnd(':').trimEnd()
                        notificationRepository.notifyStudentsOfClassroom(
                            classroomId = classroomId,
                            title = notifTitle,
                            message = notifMessage,
                            type = notifType
                        )
                        // FCM push for closed-app delivery
                        FcmSender.sendToClassroom(classroomId, notifTitle, notifMessage, mapOf("type" to notifType))
                    },
                    onFailure = {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = it.message ?: "Failed to create assignment"
                        )
                    }
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isUploading = false,
                    error = e.message ?: "Failed to create assignment"
                )
            }
        }
    }
}

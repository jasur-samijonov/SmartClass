package com.smartclass.ai.ui.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartclass.ai.data.model.ChatMessage
import com.smartclass.ai.data.repository.StudentAnalyticsRepository
import com.smartclass.ai.data.service.ai.AIService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AIAssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isLoading: Boolean = false,
    val isTeacher: Boolean = false,
    val studentNames: List<String> = emptyList()
)

class AIAssistantViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AIAssistantUiState())
    val uiState: StateFlow<AIAssistantUiState> = _uiState.asStateFlow()

    private val analyticsRepository = StudentAnalyticsRepository()

    init {
        // Check if teacher and pre-load student names for matching
        viewModelScope.launch {
            val isTeacher = analyticsRepository.isTeacher()
            if (isTeacher) {
                val students = analyticsRepository.getStudentsList()
                _uiState.value = _uiState.value.copy(
                    isTeacher = true,
                    studentNames = students.map { it.name }
                )
            }
        }
    }

    fun updateInput(text: String) {
        _uiState.value = _uiState.value.copy(inputText = text)
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isBlank()) return

        val userMessage = ChatMessage(content = text, isFromUser = true)
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + userMessage,
            inputText = "",
            isLoading = true
        )

        viewModelScope.launch {
            if (_uiState.value.isTeacher) {
                handleTeacherMessage(text)
            } else {
                handleRegularMessage(text)
            }
        }
    }

    private suspend fun handleTeacherMessage(text: String) {
        val lowerText = text.lowercase()

        // Detect student-specific queries
        val studentQueryPatterns = listOf(
            "how is", "how's", "progress", "report on", "analyze",
            "performance", "doing", "grades for", "about student",
            "student report", "tell me about", "overview of",
            "common errors", "mistakes", "weaknesses", "strengths"
        )
        val isStudentQuery = studentQueryPatterns.any { lowerText.contains(it) }

        // Detect class overview queries
        val classOverviewPatterns = listOf(
            "class overview", "all students", "overall class", "class report",
            "how is the class", "class performance", "summary of class",
            "everyone doing", "class progress", "all my students"
        )
        val isClassOverview = classOverviewPatterns.any { lowerText.contains(it) }

        when {
            isClassOverview -> {
                // Gather class-wide overview
                val classData = analyticsRepository.gatherClassOverview()
                AIService.generateStudentReport(text, classData).fold(
                    onSuccess = { response ->
                        addAIMessage(response)
                    },
                    onFailure = { error ->
                        addAIMessage("Sorry, I couldn't generate the class report. Error: ${error.message}")
                    }
                )
            }
            isStudentQuery -> {
                // Try to find student name in the query
                val matchedStudent = _uiState.value.studentNames.find { name ->
                    lowerText.contains(name.lowercase())
                }

                if (matchedStudent != null) {
                    // Gather data for specific student
                    val studentData = analyticsRepository.gatherStudentData(matchedStudent)
                    AIService.generateStudentReport(text, studentData).fold(
                        onSuccess = { response ->
                            addAIMessage(response)
                        },
                        onFailure = { error ->
                            addAIMessage("Sorry, I couldn't analyze this student's data. Error: ${error.message}")
                        }
                    )
                } else {
                    // Student name not found, ask for clarification
                    val studentList = if (_uiState.value.studentNames.isNotEmpty()) {
                        "\n\nYour students:\n" + _uiState.value.studentNames.joinToString("\n") { "- $it" }
                    } else ""

                    addAIMessage(
                        "I'd like to help you with student analytics! Could you specify which student? " +
                        "Please mention their name in your question.$studentList"
                    )
                }
            }
            else -> {
                // Regular chat with teacher context
                val context = "You are helping a TEACHER. They can ask about student progress, class management, " +
                    "assignment ideas, and teaching strategies. If they ask about a student, tell them to mention " +
                    "the student's name and you can pull their data."
                AIService.chat(text, context).fold(
                    onSuccess = { response -> addAIMessage(response) },
                    onFailure = { error ->
                        addAIMessage("Sorry, I couldn't process your request. Error: ${error.message}")
                    }
                )
            }
        }
    }

    private suspend fun handleRegularMessage(text: String) {
        AIService.chat(text).fold(
            onSuccess = { response ->
                addAIMessage(response)
            },
            onFailure = { error ->
                addAIMessage("Sorry, I couldn't process your request. Please try again.\n\nError: ${error.message}")
            }
        )
    }

    private fun addAIMessage(content: String) {
        val aiMessage = ChatMessage(content = content, isFromUser = false)
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + aiMessage,
            isLoading = false
        )
    }
}

package com.smartclass.ai.ui.writing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.smartclass.ai.data.model.WritingStep
import com.smartclass.ai.data.service.ai.AIService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WritingUiState(
    val topic: String = "",
    val currentStep: Int = 0, // 0 = topic selection
    val stepData: WritingStep? = null,
    val answers: List<String> = emptyList(),
    val currentAnswer: String = "",
    val assembledParagraph: String = "",
    val grammarNotes: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isComplete: Boolean = false
)

class WritingViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(WritingUiState())
    val uiState: StateFlow<WritingUiState> = _uiState.asStateFlow()
    private val gson = Gson()

    fun updateTopic(topic: String) {
        _uiState.value = _uiState.value.copy(topic = topic)
    }

    fun startWriting() {
        if (_uiState.value.topic.isBlank()) return
        _uiState.value = _uiState.value.copy(currentStep = 1)
        fetchNextStep()
    }

    fun updateCurrentAnswer(answer: String) {
        _uiState.value = _uiState.value.copy(currentAnswer = answer)
    }

    fun submitAnswer() {
        val answer = _uiState.value.currentAnswer.trim()
        if (answer.isBlank()) return

        val newAnswers = _uiState.value.answers + answer
        val nextStep = _uiState.value.currentStep + 1

        _uiState.value = _uiState.value.copy(
            answers = newAnswers,
            currentAnswer = "",
            currentStep = nextStep
        )

        if (nextStep <= 7) {
            fetchNextStep()
        }
    }

    private fun fetchNextStep() {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            AIService.getWritingStep(
                _uiState.value.topic,
                _uiState.value.currentStep,
                _uiState.value.answers
            ).fold(
                onSuccess = { response ->
                    try {
                        val clean = response.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                        val step = gson.fromJson(clean, WritingStep::class.java)
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            stepData = step,
                            assembledParagraph = step.assembledText,
                            grammarNotes = step.grammarNotes,
                            isComplete = _uiState.value.currentStep >= 6 && step.assembledText.isNotEmpty()
                        )
                        awardXp(6)   // each writing step rewards 6 XP
                    } catch (e: Exception) {
                        // Fallback steps
                        val fallbackStep = getFallbackStep(_uiState.value.currentStep)
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            stepData = fallbackStep
                        )
                    }
                },
                onFailure = { error ->
                    val fallbackStep = getFallbackStep(_uiState.value.currentStep)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        stepData = fallbackStep,
                        error = null
                    )
                }
            )
        }
    }

    private fun getFallbackStep(step: Int): WritingStep {
        return when (step) {
            1 -> WritingStep(1, "Let's start!", "What is the main point you want to make about '${_uiState.value.topic}'?", "Write just one sentence with your main idea.")
            2 -> WritingStep(2, "Good start!", "Why do you think this? Give one reason.", "Think about your personal experience or what you know.")
            3 -> WritingStep(3, "Nice!", "Can you give an example?", "A real example makes your writing stronger.")
            4 -> WritingStep(4, "Almost there!", "Do you have another point or detail to add?", "One more sentence to support your idea.")
            5 -> WritingStep(5, "Last step!", "How would you finish this? Write a closing sentence.", "Summarize your main point or give your final thought.")
            6 -> {
                val assembled = _uiState.value.answers.joinToString(" ")
                WritingStep(6, "Here's your paragraph!", "", "", assembledText = assembled)
            }
            else -> WritingStep(step, "Keep going!", "Continue writing...", "")
        }
    }

    fun reset() {
        _uiState.value = WritingUiState()
    }

    private fun awardXp(xp: Int) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        viewModelScope.launch {
            com.smartclass.ai.util.StreakManager.recordActivity(uid, xp)
        }
    }
}

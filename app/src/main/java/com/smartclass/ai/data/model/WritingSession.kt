package com.smartclass.ai.data.model

data class WritingSession(
    val id: String = "",
    val userId: String = "",
    val topic: String = "",
    val currentStep: Int = 1,
    val answers: List<String> = emptyList(),
    val assembledParagraph: String = "",
    val grammarNotes: String = "",
    val isComplete: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class WritingStep(
    val step: Int = 1,
    val instruction: String = "",
    val question: String = "",
    val hint: String = "",
    val assembledText: String = "",
    val grammarNotes: String = ""
)

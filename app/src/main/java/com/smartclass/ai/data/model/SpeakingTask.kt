package com.smartclass.ai.data.model

data class SpeakingTask(
    val topic: String = "",
    val ideas: List<String> = emptyList(),
    val vocabulary: List<VocabItem> = emptyList(),
    val grammar: List<String> = emptyList(),
    val timeLimit: Int = 120
)

data class VocabItem(
    val word: String = "",
    val meaning: String = ""
)

data class SpeakingFeedback(
    val scores: SpeakingScores = SpeakingScores(),
    val transcription: String = "",
    val strengths: List<String> = emptyList(),
    val improvements: List<String> = emptyList(),
    val pronunciationNotes: List<String> = emptyList(),
    val modelAnswer: String = ""
)

data class SpeakingScores(
    val fluency: Int = 0,
    val vocabulary: Int = 0,
    val grammar: Int = 0,
    val pronunciation: Int = 0,
    val overall: Int = 0
)

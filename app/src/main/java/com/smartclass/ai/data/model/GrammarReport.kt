package com.smartclass.ai.data.model

data class GrammarReport(
    val mistakes: List<GrammarMistake> = emptyList(),
    val summary: GrammarSummary = GrammarSummary()
)

data class GrammarMistake(
    val text: String = "",
    val type: String = "",
    val hint: String = ""
)

data class GrammarSummary(
    val totalMistakes: Int = 0,
    val mainProblems: List<String> = emptyList(),
    val repeatedPatterns: List<String> = emptyList(),
    val level: String = "",
    val teacherNote: String = ""
)

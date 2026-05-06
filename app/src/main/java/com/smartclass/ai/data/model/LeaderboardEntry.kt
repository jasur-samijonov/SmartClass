package com.smartclass.ai.data.model

data class LeaderboardEntry(
    val userId: String = "",
    val userName: String = "",
    val score: Float = 0f,
    val rank: Int = 0,
    val trend: String = "stable" // "up", "down", "stable"
)

data class StudentAnalytics(
    val userId: String = "",
    val userName: String = "",
    val readingConsistency: Float = 0f, // 0-100%
    val speakingImprovement: Float = 0f, // percentage improvement
    val grammarImprovement: Float = 0f, // percentage improvement
    val writingProgress: Float = 0f,
    val overallEngagement: Float = 0f,
    val strengthAreas: List<String> = emptyList(),
    val weakAreas: List<String> = emptyList()
)

package com.smartclass.ai.data.model

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "student", // "teacher" or "student"
    val profileImageUrl: String = "",
    val classroomIds: List<String> = emptyList(),
    val fcmToken: String = "",   // Firebase Cloud Messaging token — saved on login/token refresh
    val createdAt: Long = System.currentTimeMillis(),

    // ── Streak / engagement (retention features) ────────────────────────
    val currentStreak: Int = 0,        // consecutive days with at least one activity
    val longestStreak: Int = 0,        // personal best
    val lastActivityDate: String = "", // YYYY-MM-DD, comparable as a string
    val totalXp: Int = 0               // every recorded activity adds a few XP
)

package com.smartclass.ai.data.model

data class Announcement(
    val id: String = "",
    val classroomId: String = "",
    val title: String = "",
    val content: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

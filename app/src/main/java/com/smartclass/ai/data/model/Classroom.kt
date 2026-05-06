package com.smartclass.ai.data.model

data class Classroom(
    val id: String = "",
    val name: String = "",
    val section: String = "",
    val subject: String = "",
    val description: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val studentIds: List<String> = emptyList(),
    val classCode: String = "",
    val topics: List<String> = emptyList(), // teacher-created topic labels for classwork grouping
    val enabledTools: List<String> = listOf("grammar", "speaking", "writing", "reading"),  // AI tools students see in the Tools tab
    val createdAt: Long = System.currentTimeMillis()
)

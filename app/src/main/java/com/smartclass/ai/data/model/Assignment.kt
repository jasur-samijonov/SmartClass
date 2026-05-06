package com.smartclass.ai.data.model

data class Assignment(
    val id: String = "",
    val classroomId: String = "",
    val title: String = "",
    val description: String = "",
    val dueDate: Long = 0L,
    val maxPoints: Int = 100,
    val attachmentUrls: List<String> = emptyList(),
    val linkAttachments: List<String> = emptyList(),
    val topic: String = "",
    val type: String = "assignment", // "assignment", "quiz", "material"
    val grammarCheckEnabled: Boolean = false,
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class AttachmentItem(
    val name: String = "",
    val url: String = "",
    val type: String = "file", // "file" or "link"
    val fileSize: Long = 0L
)

data class Submission(
    val id: String = "",
    val assignmentId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val content: String = "",
    val attachmentUrls: List<String> = emptyList(),
    val grade: Int? = null,
    val feedback: String = "",
    val submittedAt: Long = System.currentTimeMillis(),
    val status: String = "submitted", // "submitted", "graded", "returned"
    val grammarReport: String = "", // JSON string of grammar check results
    val grammarChecked: Boolean = false, // whether AI grammar check was run
    val grammarVisibleToStudent: Boolean = false // teacher controls visibility
)

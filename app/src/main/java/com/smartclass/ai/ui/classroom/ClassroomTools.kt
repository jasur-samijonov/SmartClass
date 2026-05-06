package com.smartclass.ai.ui.classroom

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The four AI learning tools that can be enabled per-class.
 *
 * Storage: Offering.enabledTools and Classroom.enabledTools store keys from
 * this list. Order is the canonical display order in the Tools tab.
 */
data class ClassroomTool(
    val key: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

object ClassroomTools {
    val ALL: List<ClassroomTool> = listOf(
        ClassroomTool(
            key = "grammar",
            title = "Grammar Checker",
            description = "AI-powered feedback on writing — text or photo of homework.",
            icon = Icons.Default.Spellcheck
        ),
        ClassroomTool(
            key = "speaking",
            title = "Speaking Examiner",
            description = "Practice IELTS/Duolingo speaking tasks with AI evaluation.",
            icon = Icons.Default.Mic
        ),
        ClassroomTool(
            key = "writing",
            title = "Writing Support",
            description = "Step-by-step guided paragraph writing with hints.",
            icon = Icons.Default.EditNote
        ),
        ClassroomTool(
            key = "reading",
            title = "Reading Hub",
            description = "Block-by-block reading with comprehension checks.",
            icon = Icons.Default.MenuBook
        )
    )

    fun forKeys(keys: List<String>): List<ClassroomTool> =
        ALL.filter { it.key in keys }
}

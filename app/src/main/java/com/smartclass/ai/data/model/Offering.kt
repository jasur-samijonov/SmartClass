package com.smartclass.ai.data.model

/**
 * A subject/course a teacher publishes for students to discover and apply to.
 *
 * The Discover screen shows all `status = "open"` offerings. When a student
 * applies and the teacher accepts, the offering is linked to a real Classroom
 * (`classroomId`) and the student is added to its `studentIds`.
 *
 * Visual model: hybrid card.
 *  • If `coverImageUrl` is non-blank, render that image at the top of the card.
 *  • Otherwise render a gradient using `colorTheme` with `emoji` centered.
 *
 * `colorTheme` values: "ocean" | "sunset" | "forest" | "lavender" | "cherry" | "graphite"
 * `language`     values: "en" | "ru" | "uz" | "math" | "code" | "other"
 * `level`        values: "" | "A1" | "A2" | "B1" | "B2" | "C1" | "beginner" | "advanced"
 * `status`       values: "open" | "closed" | "draft"
 */
data class Offering(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val language: String = "en",
    val level: String = "",
    val teacherId: String = "",
    val teacherName: String = "",        // denormalised for fast list rendering
    val teacherPhotoUrl: String = "",    // optional teacher avatar
    val capacity: Int = 12,
    val enrolledCount: Int = 0,
    val schedule: String = "",           // free-text, e.g. "Mon/Wed/Fri 18:00"
    val coverImageUrl: String = "",      // Firebase Storage URL — blank means use gradient fallback
    val colorTheme: String = "ocean",
    val emoji: String = "book",   // icon key — see OfferingTheme.iconFor()
    val status: String = "open",
    val classroomId: String = "",        // links to the Classroom that backs this offering once any student is accepted
    val enabledTools: List<String> = listOf("grammar", "speaking", "writing", "reading"),  // which AI tools students see inside this class
    val createdAt: Long = System.currentTimeMillis()
)

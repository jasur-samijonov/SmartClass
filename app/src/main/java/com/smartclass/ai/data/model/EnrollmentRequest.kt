package com.smartclass.ai.data.model

/**
 * A student's application to join an Offering. Created by the student when
 * they tap "Apply" on an Offering detail screen, then resolved by the
 * teacher in their Applications inbox.
 *
 * `status` values: "pending" | "accepted" | "rejected"
 *
 * Denormalised fields (offeringTitle, studentName, teacherId, etc.) make
 * inbox/list rendering one-shot — no N+1 lookups.
 */
data class EnrollmentRequest(
    val id: String = "",
    val offeringId: String = "",
    val offeringTitle: String = "",      // denormalised
    val studentId: String = "",
    val studentName: String = "",        // denormalised
    val studentEmail: String = "",       // denormalised — useful when teacher wants to contact directly
    val teacherId: String = "",          // denormalised — enables cheap "applications-for-teacher-X" queries
    val message: String = "",            // optional note from student ("I really want to improve my B2 writing…")
    val status: String = "pending",
    val createdAt: Long = System.currentTimeMillis(),
    val decidedAt: Long = 0L              // set when teacher accepts/rejects
)

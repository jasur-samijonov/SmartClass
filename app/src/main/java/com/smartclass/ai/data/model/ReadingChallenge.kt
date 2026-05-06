package com.smartclass.ai.data.model

// ============================================================
// READING TRACE SYSTEM (RTS) DATA MODELS
// ============================================================

/**
 * A reading text assigned by teacher, split into blocks
 */
data class ReadingText(
    val id: String = "",
    val title: String = "",
    val fullText: String = "",
    val blocks: List<ReadingBlock> = emptyList(),
    val assignedBy: String = "",           // teacher ID
    val classroomId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val cefrLevel: String = ""             // A2, B1, B2, etc.
)

/**
 * A fragment of text (300-500 words) with micro-reaction question
 */
data class ReadingBlock(
    val index: Int = 0,
    val text: String = "",
    val wordCount: Int = 0,
    val microReaction: MicroReaction? = null
)

/**
 * A micro-reaction question after each block.
 * Student can't randomly select — answers require reading.
 */
data class MicroReaction(
    val question: String = "",             // e.g., "Which sentence surprised you?"
    val options: List<String> = emptyList(), // actual sentences from the block
    val type: String = "surprise"          // surprise, agree, confuse, important
)

/**
 * A student's trace through a reading — their "iz" (trace/footprint)
 */
data class ReadingTrace(
    val id: String = "",
    val userId: String = "",
    val readingTextId: String = "",
    val classroomId: String = "",
    val blockTraces: List<BlockTrace> = emptyList(),
    val exitSentence: String = "",         // "Write ONE sentence you can say confidently"
    val exitSentenceValid: Boolean = false, // AI validated content relevance
    val startedAt: Long = 0L,
    val completedAt: Long = 0L,
    val status: String = "not_started"     // not_started, in_progress, completed
)

/**
 * Trace data for a single block — what the student actually did
 */
data class BlockTrace(
    val blockIndex: Int = 0,
    val highlightedSentence: String = "",  // Personal Highlight — mandatory
    val highlightValid: Boolean = false,   // AI checks: is it from this block? Is it a real sentence?
    val highlightReason: String = "",      // "liked" or "didn't_get"
    val microReactionAnswer: String = "",  // which option they picked
    val meaningResponse: String = "",      // "What is happening?" answer
    val timeSpentSeconds: Int = 0,         // how long on this block
    val startedAt: Long = 0L,
    val completedAt: Long = 0L
)

/**
 * Teacher's heatmap view of a student's reading
 */
data class ReadingHeatmapEntry(
    val studentId: String = "",
    val studentName: String = "",
    val readingTextId: String = "",
    val totalBlocks: Int = 0,
    val blocksCompleted: Int = 0,
    val stoppedAtBlock: Int = -1,          // -1 = completed all
    val highlightQuality: String = "",     // "genuine", "random", "skimmed"
    val averageTimePerBlock: Int = 0,      // seconds
    val fastBlocks: List<Int> = emptyList(), // blocks completed too fast = skimmed
    val status: String = ""                // "read carefully", "skimmed", "incomplete"
)

/**
 * Speaking prompts generated from yesterday's reading
 * (Delayed Language Payoff)
 */
data class ReadingBasedSpeaking(
    val readingTextId: String = "",
    val readingTitle: String = "",
    val speakingPrompts: List<String> = emptyList(),
    val opinionTask: String = "",
    val generatedAt: Long = System.currentTimeMillis()
)

/**
 * Peer highlight visibility (Social but Silent Reading)
 */
data class PeerHighlight(
    val userId: String = "",
    val userName: String = "",
    val blockIndex: Int = 0,
    val highlightedSentence: String = "",
    val reason: String = ""                // "liked" or "didn't_get"
)

// ============================================================
// READING CHALLENGES
// ============================================================

data class ReadingChallenge(
    val id: String = "",
    val classroomId: String = "",
    val title: String = "",
    val description: String = "",
    val durationDays: Int = 7,
    val minutesPerDay: Int = 10,
    val participants: List<String> = emptyList(),
    val createdBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

data class ReadingProgress(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val challengeId: String = "",
    val classroomId: String = "",
    val daysCompleted: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalMinutesRead: Int = 0,
    val lastReadDate: Long = 0L
)

data class ReadingEntry(
    val id: String = "",
    val userId: String = "",
    val bookTitle: String = "",
    val minutesRead: Int = 0,
    val reaction: String = "",
    val note: String = "",
    val date: Long = System.currentTimeMillis()
)

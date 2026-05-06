package com.smartclass.ai.ui.offering

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Color palettes for offering cards. Each theme is a 2-color gradient used
 * in the card's hero area when no `coverImageUrl` is set.
 *
 * Keys persisted on Offering.colorTheme. Add new themes by appending here
 * and adding the key to OfferingTheme.ALL.
 */
object OfferingTheme {

    val ALL = listOf("ocean", "sunset", "forest", "lavender", "cherry", "graphite")

    /** Returns [start, end] colors for the given theme key. Falls back to ocean. */
    fun gradient(theme: String): Pair<Color, Color> = when (theme) {
        "ocean"    -> Color(0xFF0EA5E9) to Color(0xFF1E40AF)
        "sunset"   -> Color(0xFFF97316) to Color(0xFFEC4899)
        "forest"   -> Color(0xFF10B981) to Color(0xFF047857)
        "lavender" -> Color(0xFFA855F7) to Color(0xFF6366F1)
        "cherry"   -> Color(0xFFF43F5E) to Color(0xFFBE123C)
        "graphite" -> Color(0xFF64748B) to Color(0xFF1E293B)
        else       -> Color(0xFF0EA5E9) to Color(0xFF1E40AF)
    }

    /** A representative single color for chips and small UI accents. */
    fun accent(theme: String): Color = gradient(theme).second

    /**
     * Curated icon options for Offering "emoji" field. We keep the field name
     * "emoji" for storage compatibility but each value is a key that maps to
     * a Material icon via [iconFor]. Stored values stay short ASCII strings.
     */
    val EMOJI_OPTIONS = listOf(
        "book",       // generic study / book
        "translate",  // language
        "globe",      // world / geography
        "edit",       // writing
        "speak",      // speaking
        "school",     // graduation / academia
        "calc",       // math
        "code",       // programming
        "science",    // science / research
        "art",        // art / design
        "music",      // music
        "sport",      // sport
        "run"         // fitness / running
    )

    /** Maps an icon key (stored in Offering.emoji) to a Material vector. */
    fun iconFor(key: String): ImageVector = when (key) {
        "book"      -> Icons.Default.MenuBook
        "translate" -> Icons.Default.Translate
        "globe"     -> Icons.Default.Public
        "edit"      -> Icons.Default.Edit
        "speak"     -> Icons.Default.RecordVoiceOver
        "school"    -> Icons.Default.School
        "calc"      -> Icons.Default.Calculate
        "code"      -> Icons.Default.Code
        "science"   -> Icons.Default.Science
        "art"       -> Icons.Default.Brush
        "music"     -> Icons.Default.MusicNote
        "sport"     -> Icons.Default.SportsSoccer
        "run"       -> Icons.Default.DirectionsRun
        // Backward-compat: legacy emoji strings on existing offerings
        "📚"        -> Icons.Default.MenuBook
        "🌍"        -> Icons.Default.Public
        "🇬🇧", "🇷🇺", "🇺🇿" -> Icons.Default.Translate
        "✍️"        -> Icons.Default.Edit
        "🗣️"        -> Icons.Default.RecordVoiceOver
        "🎓"        -> Icons.Default.School
        "🧮"        -> Icons.Default.Calculate
        "💻"        -> Icons.Default.Code
        "🔬"        -> Icons.Default.Science
        "🎨"        -> Icons.Default.Brush
        "🎵"        -> Icons.Default.MusicNote
        "⚽"        -> Icons.Default.SportsSoccer
        "🏃"        -> Icons.Default.DirectionsRun
        else        -> Icons.Default.School
    }

    /** Languages we currently surface as filter / picker options. */
    val LANGUAGE_OPTIONS = listOf(
        "en"    to "English",
        "ru"    to "Russian",
        "uz"    to "Uzbek",
        "math"  to "Math",
        "code"  to "Programming",
        "other" to "Other"
    )

    /** CEFR + generic levels. Empty string = "no level". */
    val LEVEL_OPTIONS = listOf(
        ""           to "—",
        "A1"         to "A1 (Beginner)",
        "A2"         to "A2 (Elementary)",
        "B1"         to "B1 (Intermediate)",
        "B2"         to "B2 (Upper-Intermediate)",
        "C1"         to "C1 (Advanced)",
        "beginner"   to "Beginner",
        "advanced"   to "Advanced"
    )
}

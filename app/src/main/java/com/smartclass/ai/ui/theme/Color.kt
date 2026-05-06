package com.smartclass.ai.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────────────────────
// SmartClass brand palette — Coursera-inspired professional education palette
// with a touch more vibrancy to appeal to younger learners.
//
// Primary blue: a deep, calm navy that signals trust + serious learning.
// Secondary orange: warm CTA accent for "Apply", "Enroll", "Save".
// Tertiary teal: secondary accent for badges, leaderboards, AI tools.
// ─────────────────────────────────────────────────────────────────────────────

// ── Primary (Navy / Royal Blue) ─────────────────────────────────────────────
val BrandPrimary             = Color(0xFF1E40AF)   // primary action
val BrandPrimaryDark         = Color(0xFF1E3A8A)
val BrandPrimaryLight        = Color(0xFF3B82F6)
val BrandPrimaryContainer    = Color(0xFFDBEAFE)   // chips, soft backgrounds
val BrandOnPrimaryContainer  = Color(0xFF1E3A8A)

// ── Secondary (Warm Orange — for CTA accents) ──────────────────────────────
val BrandSecondary             = Color(0xFFEA580C)
val BrandSecondaryContainer    = Color(0xFFFFEDD5)
val BrandOnSecondaryContainer  = Color(0xFF9A3412)

// ── Tertiary (Teal — for AI / feature accents) ─────────────────────────────
val BrandTertiary             = Color(0xFF0D9488)
val BrandTertiaryContainer    = Color(0xFFCCFBF1)
val BrandOnTertiaryContainer  = Color(0xFF134E4A)

// ── Neutral (Light theme) ──────────────────────────────────────────────────
val NeutralBackground   = Color(0xFFFAFBFC)   // very subtle off-white
val NeutralSurface      = Color(0xFFFFFFFF)
val NeutralSurfaceVariant = Color(0xFFF3F4F6)
val NeutralOutline      = Color(0xFFE5E7EB)
val TextPrimaryLight    = Color(0xFF111827)
val TextSecondaryLight  = Color(0xFF6B7280)

// ── Neutral (Dark theme) ───────────────────────────────────────────────────
val DarkBg              = Color(0xFF0F172A)
val DarkSurfaceClr      = Color(0xFF1E293B)
val DarkSurfaceVariant  = Color(0xFF334155)
val DarkOutline         = Color(0xFF475569)
val TextPrimaryDark     = Color(0xFFF1F5F9)
val TextSecondaryDark   = Color(0xFFCBD5E1)

// ── Status colours ─────────────────────────────────────────────────────────
val StatusSuccess         = Color(0xFF16A34A)
val StatusSuccessContainer = Color(0xFFDCFCE7)
val StatusWarning         = Color(0xFFF59E0B)
val StatusWarningContainer = Color(0xFFFEF3C7)
val StatusError           = Color(0xFFDC2626)
val StatusErrorContainer  = Color(0xFFFEE2E2)
val StatusOnErrorContainer = Color(0xFF991B1B)

// ─────────────────────────────────────────────────────────────────────────────
// Backward-compat aliases (kept so any stray import on the old names still
// compiles — they're not used in the new color scheme but harmless to keep).
// ─────────────────────────────────────────────────────────────────────────────
val Blue80    = Color(0xFF93C5FD)
val Blue60    = BrandPrimaryLight
val Blue40    = BrandPrimary
val Blue20    = BrandPrimaryDark
val Teal80    = Color(0xFF99F6E4)
val Teal40    = BrandTertiary
val Cyan      = Color(0xFF06B6D4)
val CyanLight = Color(0xFFCFFAFE)
val DarkBackground = DarkBg
val DarkSurface    = DarkSurfaceClr
val DarkCard       = DarkSurfaceVariant
val LightBackground = NeutralBackground
val LightSurface    = NeutralSurface
val LightCard       = NeutralSurface
val TextPrimary     = TextPrimaryLight
val TextSecondary   = TextSecondaryLight
val TextOnDark      = TextPrimaryDark
val TextOnDarkSecondary = TextSecondaryDark
val Success         = StatusSuccess
val Warning         = StatusWarning
val Error           = StatusError

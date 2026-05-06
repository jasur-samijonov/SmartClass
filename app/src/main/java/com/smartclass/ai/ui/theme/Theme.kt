package com.smartclass.ai.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Coursera-inspired palette for SmartClass:
 *  • Deep navy primary signals trust and professionalism
 *  • Warm orange secondary draws attention to CTAs (Apply, Enroll)
 *  • Teal tertiary accents AI / leaderboards / feature highlights
 *  • Generous whitespace via off-white background and white surfaces
 */

private val LightColorScheme = lightColorScheme(
    primary               = BrandPrimary,
    onPrimary             = Color.White,
    primaryContainer      = BrandPrimaryContainer,
    onPrimaryContainer    = BrandOnPrimaryContainer,

    secondary             = BrandSecondary,
    onSecondary           = Color.White,
    secondaryContainer    = BrandSecondaryContainer,
    onSecondaryContainer  = BrandOnSecondaryContainer,

    tertiary              = BrandTertiary,
    onTertiary            = Color.White,
    tertiaryContainer     = BrandTertiaryContainer,
    onTertiaryContainer   = BrandOnTertiaryContainer,

    background            = NeutralBackground,
    onBackground          = TextPrimaryLight,
    surface               = NeutralSurface,
    onSurface             = TextPrimaryLight,
    surfaceVariant        = NeutralSurfaceVariant,
    onSurfaceVariant      = TextSecondaryLight,
    outline               = NeutralOutline,

    error                 = StatusError,
    onError               = Color.White,
    errorContainer        = StatusErrorContainer,
    onErrorContainer      = StatusOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary               = BrandPrimaryLight,
    onPrimary             = Color.White,
    primaryContainer      = BrandPrimaryDark,
    onPrimaryContainer    = BrandPrimaryContainer,

    secondary             = Color(0xFFFB923C),
    onSecondary            = Color.Black,
    secondaryContainer    = Color(0xFF7C2D12),
    onSecondaryContainer  = Color(0xFFFED7AA),

    tertiary              = Color(0xFF14B8A6),
    onTertiary            = Color.Black,
    tertiaryContainer     = Color(0xFF115E59),
    onTertiaryContainer   = Color(0xFFCCFBF1),

    background            = DarkBg,
    onBackground          = TextPrimaryDark,
    surface               = DarkSurfaceClr,
    onSurface             = TextPrimaryDark,
    surfaceVariant        = DarkSurfaceVariant,
    onSurfaceVariant      = TextSecondaryDark,
    outline               = DarkOutline,

    error                 = Color(0xFFF87171),
    onError               = Color.Black,
    errorContainer        = Color(0xFF7F1D1D),
    onErrorContainer      = Color(0xFFFECACA)
)

@Composable
fun SmartClassAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography  = Typography,
        content     = content
    )
}

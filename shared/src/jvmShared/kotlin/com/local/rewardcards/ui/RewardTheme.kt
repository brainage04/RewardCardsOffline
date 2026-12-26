package com.local.rewardcards.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

class RewardColors(
    val ink: Color,
    val surface: Color,
    val inkBody: Color,
    val inkSoft: Color,
    val inkMuted: Color,
    val panel: Color,
    val buttonPrimary: Color,
    val onButtonPrimary: Color,
    val buttonSecondary: Color,
    val danger: Color,
    val privacyFill: Color,
    val privacyStroke: Color,
    val privacyTitle: Color,
    val privacyBody: Color,
    val swatchRing: Color,
)

private val LightColors = RewardColors(
    ink = Color(0xFF171717),
    surface = Color(0xFFF5F3EE),
    inkBody = Color(0xFF1E1E1E),
    inkSoft = Color(0xFF4B4B4B),
    inkMuted = Color(0xFF5A5A5A),
    panel = Color(0xFFFFFFFF),
    buttonPrimary = Color(0xFF232323),
    onButtonPrimary = Color(0xFFFFFFFF),
    buttonSecondary = Color(0xFFE8E8E8),
    danger = Color(0xFF911F1F),
    privacyFill = Color(0xFFEAF4EB),
    privacyStroke = Color(0xFFADCDB0),
    privacyTitle = Color(0xFF1F5B28),
    privacyBody = Color(0xFF294A2D),
    swatchRing = Color(0xFFFFFFFF),
)

private val DarkColors = RewardColors(
    ink = Color(0xFFF2F0EA),
    surface = Color(0xFF141413),
    inkBody = Color(0xFFECEAE4),
    inkSoft = Color(0xFFC4C2BC),
    inkMuted = Color(0xFFA09E98),
    panel = Color(0xFF1F1F1D),
    buttonPrimary = Color(0xFFECEAE4),
    onButtonPrimary = Color(0xFF171717),
    buttonSecondary = Color(0xFF2E2E2B),
    danger = Color(0xFFFF8A80),
    privacyFill = Color(0xFF1B2A1D),
    privacyStroke = Color(0xFF3E5B42),
    privacyTitle = Color(0xFF8FD39A),
    privacyBody = Color(0xFFB5D9BB),
    swatchRing = Color(0xFF4A4A47),
)

val LocalRewardColors = staticCompositionLocalOf { LightColors }

@Composable
fun RewardTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) DarkColors else LightColors
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.ink,
        onPrimary = colors.surface,
        background = colors.surface,
        onBackground = colors.ink,
        surface = colors.panel,
        onSurface = colors.ink,
        onSurfaceVariant = colors.inkSoft,
        surfaceContainer = colors.panel,
        surfaceContainerHigh = colors.panel,
        surfaceContainerHighest = colors.panel,
        outline = colors.inkMuted,
        error = colors.danger,
    )
    CompositionLocalProvider(LocalRewardColors provides colors) { MaterialTheme(colorScheme = scheme, content = content) }
}

private const val DARK_BACKGROUND_LUMINANCE = 0.5f
private const val MIN_TEXT_LUMINANCE_ON_DARK = 0.35f
private const val LIGHTEN_STEPS = 10

/** Lightens a dark brand colour until it reads on a dark background. Light backgrounds keep it as is. */
fun legibleOn(color: Color, background: Color): Color =
    if (background.luminance() >= DARK_BACKGROUND_LUMINANCE) {
        color
    } else {
        (0..LIGHTEN_STEPS).map { towardWhite(color, it.toFloat() / LIGHTEN_STEPS) }.first { it.luminance() >= MIN_TEXT_LUMINANCE_ON_DARK }
    }

private fun towardWhite(color: Color, amount: Float) =
    Color(color.red + (1f - color.red) * amount, color.green + (1f - color.green) * amount, color.blue + (1f - color.blue) * amount)

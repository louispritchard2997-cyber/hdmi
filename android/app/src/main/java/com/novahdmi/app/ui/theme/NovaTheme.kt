package com.novahdmi.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.novahdmi.app.model.AnimationQuality
import com.novahdmi.app.model.AppPreferences

object NovaColors {
    val DeepObsidian = Color(0xFF07090F)
    val PureOledBlack = Color(0xFF000000)
    val GlassSurface = Color(0xFF121723)
    val ElevatedGlass = Color(0xFF1B2233)
    val SubtleBorder = Color(0x28FFFFFF)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFFA0AABB)
    val SuccessGreen = Color(0xFF30D158)
    val WarningAmber = Color(0xFFFF9F0A)
    val ErrorCrimson = Color(0xFFFF453A)
}

fun animationDurationFor(quality: AnimationQuality): Int = when (quality) {
    AnimationQuality.FLUID -> 220
    AnimationQuality.REDUCED -> 80
    AnimationQuality.OFF -> 0
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun NovaHdmiTheme(
    preferences: AppPreferences,
    content: @Composable () -> Unit
) {
    val accent = Color(preferences.accentColorHex)
    val bg = if (preferences.darkModePureOled) NovaColors.PureOledBlack else NovaColors.DeepObsidian

    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.White,
        secondary = Color(0xFF64D2FF),
        onSecondary = Color(0xFF05131E),
        background = bg,
        onBackground = NovaColors.TextPrimary,
        surface = NovaColors.GlassSurface,
        onSurface = NovaColors.TextPrimary,
        surfaceVariant = NovaColors.ElevatedGlass,
        onSurfaceVariant = NovaColors.TextSecondary,
        error = NovaColors.ErrorCrimson,
        onError = Color.White
    )

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}

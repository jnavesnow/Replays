package com.analogy.trueskatereplays.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

object TrueSkateReplaysBlack {
    val Canvas = Color(0xFF000000)
    val Surface = Color(0xFF0A0A0A)
    val SurfaceElevated = Color(0xFF141414)
    val SurfaceOverlay = Color(0xFF1F1F1F)
    val ChatSurface = Color(0xFF121212)
    val ChatBorder = Color(0xFF262626)
    val Border = Color(0xFF2A2A2A)
    val Divider = Color(0xFF1F1F1F)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB3B3B3)
    val TextTertiary = Color(0xFF808080)
    val Accent = Color(0xFFF2F2F2)
    val AccentMuted = Color(0xFF6E6E6E)
    val Favorite = Color(0xFFFFC107)
    val Error = Color(0xFFFF8A80)
}

val TrueSkateReplaysBlackColorScheme: ColorScheme = darkColorScheme(
    primary = TrueSkateReplaysBlack.Accent,
    onPrimary = TrueSkateReplaysBlack.Canvas,
    primaryContainer = TrueSkateReplaysBlack.SurfaceOverlay,
    onPrimaryContainer = TrueSkateReplaysBlack.TextPrimary,
    secondary = TrueSkateReplaysBlack.TextSecondary,
    onSecondary = TrueSkateReplaysBlack.Canvas,
    secondaryContainer = TrueSkateReplaysBlack.SurfaceElevated,
    onSecondaryContainer = TrueSkateReplaysBlack.TextPrimary,
    tertiary = TrueSkateReplaysBlack.TextSecondary,
    onTertiary = TrueSkateReplaysBlack.Canvas,
    tertiaryContainer = TrueSkateReplaysBlack.SurfaceElevated,
    onTertiaryContainer = TrueSkateReplaysBlack.TextPrimary,
    background = TrueSkateReplaysBlack.Canvas,
    onBackground = TrueSkateReplaysBlack.TextPrimary,
    surface = TrueSkateReplaysBlack.Surface,
    onSurface = TrueSkateReplaysBlack.TextPrimary,
    surfaceVariant = TrueSkateReplaysBlack.SurfaceElevated,
    onSurfaceVariant = TrueSkateReplaysBlack.TextSecondary,
    surfaceTint = TrueSkateReplaysBlack.Canvas,
    inverseSurface = TrueSkateReplaysBlack.TextPrimary,
    inverseOnSurface = TrueSkateReplaysBlack.Canvas,
    error = TrueSkateReplaysBlack.Error,
    onError = TrueSkateReplaysBlack.Canvas,
    errorContainer = TrueSkateReplaysBlack.SurfaceOverlay,
    onErrorContainer = TrueSkateReplaysBlack.Error,
    outline = TrueSkateReplaysBlack.Border,
    outlineVariant = TrueSkateReplaysBlack.Divider,
    scrim = TrueSkateReplaysBlack.Canvas,
)

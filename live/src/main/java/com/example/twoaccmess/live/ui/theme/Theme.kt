package com.example.twoaccmess.live.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LiveQuadColorScheme = darkColorScheme(
    primary = LiveQuadViolet,
    onPrimary = Color(0xFF0B0C10),
    primaryContainer = LiveQuadVioletDim,
    onPrimaryContainer = LiveQuadText,
    secondary = LiveQuadCyan,
    onSecondary = Color(0xFF0B0C10),
    background = LiveQuadBackground,
    onBackground = LiveQuadText,
    surface = LiveQuadSurface,
    onSurface = LiveQuadText,
    surfaceVariant = LiveQuadSurfaceHigh,
    onSurfaceVariant = LiveQuadMuted,
    outline = LiveQuadOutline,
    error = LiveQuadDanger,
    onError = Color(0xFF0B0C10),
)

@Composable
fun LiveQuadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiveQuadColorScheme,
        typography = Typography,
        content = content,
    )
}

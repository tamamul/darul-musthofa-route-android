package com.dmroute.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Green = Color(0xFF1B4D3E)
val Gold = Color(0xFFC9A227)

@Composable
fun DmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Green, onPrimary = Color.White,
            secondary = Gold, onSecondary = Color(0xFF1A1A1A),
            background = Color.White, surface = Color.White,
            onSurface = Color(0xFF111111),
            primaryContainer = Color(0xFFE3EFE9), onPrimaryContainer = Green
        ),
        content = content
    )
}
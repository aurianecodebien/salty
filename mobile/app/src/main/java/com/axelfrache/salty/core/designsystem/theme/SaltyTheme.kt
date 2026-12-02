package com.axelfrache.salty.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Mint = Color(0xFF8ED8B2)
val BottleGreen = Color(0xFF0F2A1E)
val Ink = Color(0xFF12110F)

private val SaltyColorScheme = darkColorScheme(
    primary = Mint,
    onPrimary = BottleGreen,
    secondary = Mint,
    secondaryContainer = BottleGreen,
    onSecondaryContainer = Mint,
    surfaceContainer = Color(0xFF1A1816),
    background = Ink,
    surface = Ink,
    onSurface = Color(0xFFF3EEE6),
    onSurfaceVariant = Color(0xFFA39C90),
)

@Composable
fun SaltyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SaltyColorScheme, content = content)
}

package com.pricepulse.shared.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PriceDown = Color(0xFF16A34A)
val PriceUp = Color(0xFFDC2626)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3DF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF1B0F6B),
    secondary = Color(0xFF00A892),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB8F5EA),
    onSecondaryContainer = Color(0xFF00201B),
    background = Color(0xFFFFFBFF),
    surface = Color(0xFFFFFBFF),
    surfaceVariant = Color(0xFFE8E3F2)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC7BDFF),
    onPrimary = Color(0xFF2A1F7A),
    primaryContainer = Color(0xFF4129C9),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFF4FDBC4),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF005046),
    onSecondaryContainer = Color(0xFFB8F5EA),
    background = Color(0xFF121016),
    surface = Color(0xFF121016)
)

@Composable
fun PricePulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}

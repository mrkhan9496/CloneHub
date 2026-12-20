package com.clonehub.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// CloneHub palette: deep charcoal, emerald primary, subtle gold highlight.
val Charcoal = Color(0xFF0E1113)
val CharcoalSurface = Color(0xFF171C1F)
val CharcoalCard = Color(0xFF1E2428)
val Emerald = Color(0xFF10B981)
val EmeraldDark = Color(0xFF047857)
val Gold = Color(0xFFD4AF37)
val OnCharcoal = Color(0xFFE6EDEA)
val MutedOnCharcoal = Color(0xFF9FB3AB)

private val DarkColors = darkColorScheme(
    primary = Emerald,
    onPrimary = Color(0xFF04241A),
    secondary = Gold,
    onSecondary = Color(0xFF2A2103),
    background = Charcoal,
    onBackground = OnCharcoal,
    surface = CharcoalSurface,
    onSurface = OnCharcoal,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = MutedOnCharcoal,
    outline = Color(0xFF33413B)
)

private val LightColors = lightColorScheme(
    primary = EmeraldDark,
    onPrimary = Color.White,
    secondary = Color(0xFF8A6D1F),
    background = Color(0xFFF4F7F5),
    onBackground = Color(0xFF14201B),
    surface = Color.White,
    onSurface = Color(0xFF14201B),
    surfaceVariant = Color(0xFFE3EBE7),
    onSurfaceVariant = Color(0xFF43564E)
)

@Composable
fun CloneHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val FaunaLightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = ForestOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaSecondaryContainer,
    onSecondaryContainer = TerracottaOnSecondaryContainer,
    tertiary = SavannaTertiary,
    onTertiary = SavannaOnTertiary,
    tertiaryContainer = SavannaTertiaryContainer,
    onTertiaryContainer = SavannaOnTertiaryContainer,
    background = ParchmentBackground,
    onBackground = ParchmentOnBackground,
    surface = ParchmentSurface,
    onSurface = ParchmentOnBackground,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = ParchmentOnSurfaceVariant,
    outline = ParchmentOutline,
    outlineVariant = ParchmentOutlineVariant
)

private val FaunaDarkColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightPrimaryContainer,
    onPrimaryContainer = NightOnPrimaryContainer,
    secondary = NightSecondary,
    onSecondary = NightOnSecondary,
    secondaryContainer = NightSecondaryContainer,
    onSecondaryContainer = NightOnSecondaryContainer,
    tertiary = NightTertiary,
    onTertiary = NightOnTertiary,
    tertiaryContainer = NightTertiaryContainer,
    onTertiaryContainer = NightOnTertiaryContainer,
    background = NightBackground,
    onBackground = NightOnBackground,
    surface = NightSurface,
    onSurface = NightOnBackground,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightOnSurfaceVariant,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant
)

private val FaunaRedNightColorScheme = darkColorScheme(
    primary = RedNightPrimary,
    onPrimary = RedNightOnPrimary,
    primaryContainer = RedNightPrimaryContainer,
    onPrimaryContainer = RedNightOnPrimaryContainer,
    secondary = RedNightSecondary,
    onSecondary = RedNightOnSecondary,
    secondaryContainer = RedNightSecondaryContainer,
    onSecondaryContainer = RedNightOnSecondaryContainer,
    tertiary = RedNightTertiary,
    onTertiary = RedNightOnTertiary,
    tertiaryContainer = RedNightTertiaryContainer,
    onTertiaryContainer = RedNightOnTertiaryContainer,
    background = RedNightBackground,
    onBackground = RedNightOnBackground,
    surface = RedNightSurface,
    onSurface = RedNightOnBackground,
    surfaceVariant = RedNightSurfaceVariant,
    onSurfaceVariant = RedNightOnSurfaceVariant,
    outline = RedNightOutline,
    outlineVariant = RedNightOutlineVariant
)

val FaunaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FaunaFieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    redNightMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDarkEffective = darkTheme || redNightMode
    val colorScheme = when {
        redNightMode -> FaunaRedNightColorScheme
        darkTheme -> FaunaDarkColorScheme
        else -> FaunaLightColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDarkEffective
                controller.isAppearanceLightNavigationBars = !isDarkEffective
            }
        }
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FaunaTypography,
        shapes = FaunaShapes,
        content = content
    )
}



package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = DarkIndigo,
    onPrimary = DarkIndigoContainer,
    primaryContainer = DarkIndigoContainer,
    onPrimaryContainer = StudioIndigoContainer,
    secondary = DarkCoral,
    onSecondary = Color(0xFF561E16),
    secondaryContainer = Color(0xFF732E24),
    onSecondaryContainer = CoralContainer,
    tertiary = DarkOchre,
    onTertiary = Color(0xFF472C00),
    tertiaryContainer = Color(0xFF634000),
    onTertiaryContainer = OchreContainer,
    background = DarkSurface,
    onBackground = DarkOnSurface,
    surface = DarkSurfaceCard,
    onSurface = DarkOnSurface,
    surfaceVariant = Color(0xFF252C42),
    onSurfaceVariant = Color(0xFFB5BDD4),
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = StudioIndigo,
    onPrimary = Color.White,
    primaryContainer = StudioIndigoContainer,
    onPrimaryContainer = StudioOnIndigoContainer,
    secondary = CoralAccent,
    onSecondary = Color.White,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = OnCoralContainer,
    tertiary = OchreGold,
    onTertiary = Color.White,
    tertiaryContainer = OchreContainer,
    onTertiaryContainer = OnOchreContainer,
    background = CanvasCream,
    onBackground = InkSlate,
    surface = CanvasPaper,
    onSurface = InkSlate,
    surfaceVariant = CanvasVariant,
    onSurfaceVariant = MutedSlate,
    outline = OutlineSand
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun EduDrawingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF022C22),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldBright,
    secondary = AmberAccent,
    onSecondary = Color(0xFF2B1800),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = Color(0xFFFCD34D),
    tertiary = WaterBlue,
    onTertiary = Color.White,
    background = ForestBgDark,
    onBackground = CreamOnDark,
    surface = ForestSurfaceDark,
    onSurface = CreamOnDark,
    surfaceVariant = ForestSurfaceVariantDark,
    onSurfaceVariant = MutedOnDark,
    outline = ForestOutlineDark,
    error = BattleRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldDeep,
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = Color(0xFF2563EB),
    onTertiary = Color.White,
    background = SageBgLight,
    onBackground = InkOnLight,
    surface = SageSurfaceLight,
    onSurface = InkOnLight,
    surfaceVariant = SageSurfaceVariantLight,
    onSurfaceVariant = MutedOnLight,
    outline = SageOutlineLight,
    error = BattleRed,
    onError = Color.White
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun EsmeraldaStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}

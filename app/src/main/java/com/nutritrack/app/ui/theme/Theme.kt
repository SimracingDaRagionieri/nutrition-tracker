package com.nutritrack.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NutriColors {
    val Background = Color(0xFF0B0D10)
    val Surface = Color(0xFF15181D)
    val SurfaceHigh = Color(0xFF1E232A)
    val Outline = Color(0xFF39414C)
    val OnSurface = Color(0xFFF4F6F8)
    val OnSurfaceMuted = Color(0xFFB2BAC4)
    val Accent = Color(0xFF00E5A0)

    val Protein = Color(0xFFFF6B8B)
    val Carbs = Color(0xFFFFC94D)
    val Fat = Color(0xFF5AB8FF)
    val Fiber = Color(0xFF9BE15D)
    val Water = Color(0xFF4FC3F7)

    val Deficit = Color(0xFF5AB8FF)
    val OnTarget = Color(0xFF00E5A0)
    val Surplus = Color(0xFFFF8A50)
    val Danger = Color(0xFFFF5370)
}

private val colors = darkColorScheme(
    primary = NutriColors.Accent,
    onPrimary = Color(0xFF00281A),
    primaryContainer = Color(0xFF00513A),
    onPrimaryContainer = Color(0xFFB4FFE0),
    secondary = NutriColors.Fat,
    onSecondary = Color(0xFF00213A),
    tertiary = NutriColors.Carbs,
    background = NutriColors.Background,
    onBackground = NutriColors.OnSurface,
    surface = NutriColors.Background,
    onSurface = NutriColors.OnSurface,
    surfaceVariant = NutriColors.SurfaceHigh,
    onSurfaceVariant = NutriColors.OnSurfaceMuted,
    surfaceContainer = NutriColors.Surface,
    surfaceContainerLow = NutriColors.Surface,
    surfaceContainerHigh = NutriColors.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF262C34),
    outline = NutriColors.Outline,
    outlineVariant = Color(0xFF2A3038),
    error = NutriColors.Danger,
)

private val typography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

val NumberStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-0.5).sp)

@Composable
fun NutriTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}

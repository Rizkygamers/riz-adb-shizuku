package com.rizadb.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Claymorphism palette: pastel, low-contrast, soft. Static (no dynamic color) so the
// clay look stays consistent across ROMs.
private val ClayLight = lightColorScheme(
    primary = Color(0xFF5A6CF0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF16215B),
    secondary = Color(0xFF8E9BF5),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFFFF7E6B),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFE7ECF5),
    onBackground = Color(0xFF2A2F3A),
    surface = Color(0xFFEFF3FA),
    onSurface = Color(0xFF2A2F3A),
    surfaceVariant = Color(0xFFDCE2EE),
    onSurfaceVariant = Color(0xFF616A7B),
    surfaceContainerHighest = Color(0xFFE4E9F3),
    outline = Color(0xFFC2CAD9),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
)

private val ClayDark = darkColorScheme(
    primary = Color(0xFF93A2FF),
    onPrimary = Color(0xFF1A1F35),
    primaryContainer = Color(0xFF2C3568),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = Color(0xFF8E9BF5),
    onSecondary = Color(0xFF151A2E),
    tertiary = Color(0xFFFFB0A3),
    onTertiary = Color(0xFF3A1610),
    background = Color(0xFF161A22),
    onBackground = Color(0xFFE7EAF0),
    surface = Color(0xFF1E232D),
    onSurface = Color(0xFFE7EAF0),
    surfaceVariant = Color(0xFF262C38),
    onSurfaceVariant = Color(0xFFA6AEBD),
    surfaceContainerHighest = Color(0xFF242A36),
    outline = Color(0xFF3A4256),
    error = Color(0xFFFF6B70),
    onError = Color(0xFF3A0A0C),
)

private val ClayShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val Base = Typography()

private val ClayTypography = Typography(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

/**
 * Claymorphism theme.
 * @param themeMode 0 = ikut sistem, 1 = terang, 2 = gelap
 */
@Composable
fun RizTheme(
    themeMode: Int = 0,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) ClayDark else ClayLight,
        shapes = ClayShapes,
        typography = ClayTypography,
        content = content,
    )
}

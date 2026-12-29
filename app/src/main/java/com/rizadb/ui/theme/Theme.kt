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
// clay look stays consistent across ROMs. Every role is defined so chips/dialogs/banners
// don't fall back to M3 baseline purple.
private val ClayLight = lightColorScheme(
    primary = Color(0xFF5A6CF0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF1A2358),
    secondary = Color(0xFF7B84F5),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E8FF),
    onSecondaryContainer = Color(0xFF1B2452),
    tertiary = Color(0xFFFF7E6B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE0DA),
    onTertiaryContainer = Color(0xFF4A140D),
    background = Color(0xFFE9EEF8),
    onBackground = Color(0xFF232838),
    surface = Color(0xFFF1F4FB),
    onSurface = Color(0xFF232838),
    surfaceVariant = Color(0xFFDFE5F2),
    onSurfaceVariant = Color(0xFF5C6578),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FE),
    surfaceContainer = Color(0xFFEDF1F9),
    surfaceContainerHigh = Color(0xFFE6EBF5),
    surfaceContainerHighest = Color(0xFFDFE5F1),
    surfaceDim = Color(0xFFD7DDEA),
    surfaceBright = Color(0xFFF8FAFF),
    outline = Color(0xFFBFC7D9),
    outlineVariant = Color(0xFFD5DBE8),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD8),
    onErrorContainer = Color(0xFF410008),
    inverseSurface = Color(0xFF2E3342),
    inverseOnSurface = Color(0xFFF0F2F9),
    inversePrimary = Color(0xFFBAC4FF),
    scrim = Color(0xFF000000),
)

private val ClayDark = darkColorScheme(
    primary = Color(0xFFA4B0FF),
    onPrimary = Color(0xFF1B2452),
    primaryContainer = Color(0xFF323D78),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = Color(0xFFAEB6FF),
    onSecondary = Color(0xFF202A55),
    secondaryContainer = Color(0xFF363F6B),
    onSecondaryContainer = Color(0xFFDDE1FF),
    tertiary = Color(0xFFFFB4A6),
    onTertiary = Color(0xFF4A140D),
    tertiaryContainer = Color(0xFF6B2A20),
    onTertiaryContainer = Color(0xFFFFDAD2),
    background = Color(0xFF12161F),
    onBackground = Color(0xFFE4E8F2),
    surface = Color(0xFF1A1F2B),
    onSurface = Color(0xFFE4E8F2),
    surfaceVariant = Color(0xFF2A3140),
    onSurfaceVariant = Color(0xFFA9B2C5),
    surfaceContainerLowest = Color(0xFF0D1118),
    surfaceContainerLow = Color(0xFF161B25),
    surfaceContainer = Color(0xFF1D2330),
    surfaceContainerHigh = Color(0xFF242B39),
    surfaceContainerHighest = Color(0xFF2C3443),
    surfaceDim = Color(0xFF10141C),
    surfaceBright = Color(0xFF333B4B),
    outline = Color(0xFF3F4859),
    outlineVariant = Color(0xFF333B4A),
    error = Color(0xFFFF6B70),
    onError = Color(0xFF3A0A0C),
    errorContainer = Color(0xFF8C1D22),
    onErrorContainer = Color(0xFFFFDAD8),
    inverseSurface = Color(0xFFE4E8F2),
    inverseOnSurface = Color(0xFF2A2F3A),
    inversePrimary = Color(0xFF4653B8),
    scrim = Color(0xFF000000),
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
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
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

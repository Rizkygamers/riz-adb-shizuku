package com.rizadb.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Soft pastel gradient behind every screen. */
@Composable
fun ClayBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val bottom = if (dark) scheme.surfaceVariant.copy(alpha = 0.35f) else scheme.surfaceVariant.copy(alpha = 0.75f)
    Box(
        modifier = modifier.background(Brush.verticalGradient(listOf(scheme.background, bottom), endY = 1600f)),
        content = content,
    )
}

/**
 * Claymorphism container: large radius, puffy dual shadow and a soft top highlight so it
 * reads as a plump matte blob regardless of the base [color].
 */
@Composable
fun ClayCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(28.dp)
    val highlight = if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f)
    Column(
        modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                clip = false,
                ambientColor = if (dark) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.95f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.6f else 0.16f),
            )
            .background(color, shape)
            .background(Brush.verticalGradient(listOf(highlight, Color.Transparent)), shape)
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.07f else 0.6f), shape)
            .padding(padding),
        content = content,
    )
}

/** Small rounded icon chip used in card headers. */
@Composable
fun ClayIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier
            .size(36.dp)
            .background(tint.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Pill toggle used for segmented sections and refresh interval. */
@Composable
fun ClayPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.7f), shape)
            .border(
                1.dp,
                if (selected) scheme.primary else scheme.outlineVariant,
                shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Soft round status dot + text, used for the Shizuku indicator. */
@Composable
fun ClayStatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(10.dp)
            .background(color, CircleShape)
    )
}

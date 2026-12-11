package com.rizadb.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Claymorphism container: large radius, puffy dual-tone shadow and a soft vertical
 * gradient (lighter on top) so it reads as a plump, matte blob.
 */
@Composable
fun ClayCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(28.dp)
    val top = if (dark) scheme.surfaceContainerHighest else Color.White
    Box(
        modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                clip = false,
                ambientColor = if (dark) Color.Black.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.95f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.6f else 0.16f),
            )
            .background(Brush.verticalGradient(listOf(top, scheme.surface)), shape),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

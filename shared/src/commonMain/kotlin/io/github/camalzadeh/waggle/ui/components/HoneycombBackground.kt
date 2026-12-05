package io.github.camalzadeh.waggle.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/**
 * A quiet honeycomb line pattern with a warm glow in the top corner, for screen backgrounds.
 */
@Composable
fun HoneycombBackground(
    modifier: Modifier = Modifier,
    alpha: Float = 0.06f,
) {
    val line = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val radius = 30.dp.toPx()
                val hexWidth = radius * 2f
                val hexHeight = radius * sqrt(3f)
                val comb = Path()
                var column = 0
                var x = 0f
                while (x < size.width + hexWidth) {
                    var y = if (column % 2 == 1) hexHeight / 2f else 0f
                    while (y < size.height + hexHeight) {
                        comb.addPath(hexagonAt(Offset(x, y), radius * 0.96f))
                        y += hexHeight
                    }
                    x += hexWidth * 0.75f
                    column++
                }
                val glow = Brush.radialGradient(
                    listOf(line.copy(alpha = alpha * 2.2f), Color.Transparent),
                    center = Offset(size.width * 0.88f, 0f),
                    radius = size.maxDimension * 0.7f,
                )
                val fade = Brush.verticalGradient(
                    listOf(line.copy(alpha = alpha), line.copy(alpha = alpha * 0.25f)),
                )
                onDrawBehind {
                    drawRect(glow)
                    drawPath(comb, fade, style = Stroke(1.dp.toPx()))
                }
            },
    )
}

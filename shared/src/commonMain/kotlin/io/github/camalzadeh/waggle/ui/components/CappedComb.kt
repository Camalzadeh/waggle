package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.ui.theme.HiveColors
import kotlin.math.max

/**
 * A strip of small comb cells that visualises the fold record: [capped] cells are sealed with
 * wax (turns already summarised into the record) and [open] cells still hold raw honey (turns
 * kept verbatim). Newly capped cells seal over smoothly.
 */
@Composable
fun CappedComb(
    capped: Int,
    open: Int,
    modifier: Modifier = Modifier,
    cellWidth: Dp = 18.dp,
    maxCells: Int = 32,
) {
    val total = (capped + open).coerceAtMost(maxCells)
    val cappedShown = capped.coerceAtMost(total)
    val sealed by animateFloatAsState(cappedShown.toFloat(), tween(900, easing = FastOutSlowInEasing), label = "capping")
    val outline = MaterialTheme.colorScheme.outline
    val waxStep = cellWidth * 0.75f
    Canvas(
        modifier
            .width(waxStep * max(total - 1, 0) + cellWidth)
            .height(cellWidth / HEX_ASPECT * 1.5f),
    ) {
        val w = cellWidth.toPx()
        val h = w / HEX_ASPECT
        val step = waxStep.toPx()
        for (i in 0 until total) {
            val center = Offset(w / 2f + i * step, h / 2f + if (i % 2 == 1) h / 2f else 0f)
            val radius = w / 2f * 0.92f
            val hex = hexagonAt(center, radius, cornerRadius = radius * 0.18f)
            drawPath(
                hex,
                Brush.verticalGradient(
                    listOf(HiveColors.Honey, HiveColors.HoneyDeep, Color(0xFF8A5205)),
                    startY = center.y - radius,
                    endY = center.y + radius,
                ),
            )
            drawCircle(Color.White.copy(alpha = 0.25f), radius * 0.18f, center + Offset(-radius * 0.3f, -radius * 0.3f))
            val cap = (sealed - i).coerceIn(0f, 1f)
            if (cap > 0f) {
                drawPath(
                    hex,
                    Brush.radialGradient(
                        listOf(Color.White, HiveColors.Wax, Color(0xFFE8CF8F)),
                        center = center + Offset(-radius * 0.25f, -radius * 0.3f),
                        radius = radius * 1.3f,
                    ),
                    alpha = cap,
                )
                drawPath(hexagonAt(center, radius * 0.55f, cornerRadius = radius * 0.12f), Color(0xFFD9B96A).copy(alpha = 0.6f * cap), style = Stroke(radius * 0.08f))
            }
            drawPath(hex, outline.copy(alpha = 0.7f), style = Stroke(radius * 0.1f))
        }
    }
}

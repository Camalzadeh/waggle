package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A forager on duty: while [active] it loops from the hive to a flower and back, which is how
 * Waggle shows a read-only tool running on the server. When idle it rests at the hive.
 */
@Composable
fun ForagerFlight(
    active: Boolean,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val transition = rememberInfiniteTransition(label = "forager")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "trip",
    )
    val trail = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    BoxWithConstraints(modifier.fillMaxWidth().height(56.dp)) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val beePx = with(density) { 26.dp.toPx() }
        val hiveX = with(density) { 26.dp.toPx() }
        val flowerX = widthPx - with(density) { 26.dp.toPx() }
        val start = hiveX + beePx * 0.4f
        val end = flowerX - beePx * 1.1f
        val midY = heightPx * 0.42f
        val arc = heightPx * 0.32f

        Canvas(Modifier.fillMaxSize()) {
            drawSkep(Offset(hiveX, size.height - 4.dp.toPx()), 34.dp.toPx())
            drawFlower(Offset(flowerX, size.height * 0.36f), 7.dp.toPx())
            if (active) {
                drawLine(
                    trail,
                    Offset(start + beePx, midY + beePx / 2f),
                    Offset(end, midY + beePx / 2f),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()), progress * 40.dp.toPx()),
                )
            }
        }

        val outbound = progress < 0.5f
        val q = if (outbound) progress / 0.5f else (progress - 0.5f) / 0.5f
        val eased = FastOutSlowInEasing.transform(q)
        val x: Float
        val y: Float
        if (!active) {
            x = start
            y = heightPx - beePx * 1.25f
        } else if (outbound) {
            x = start + (end - start) * eased
            y = midY - sin(PI * q).toFloat() * arc + sin(q * 18f) * arc * 0.08f
        } else {
            x = end - (end - start) * eased
            y = midY + sin(PI * q).toFloat() * arc * 0.55f
        }
        Bee(
            role = BeeRole.Forager,
            size = 26.dp,
            flapping = active,
            facingRight = !active || outbound,
            modifier = Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) },
        )
        if (label != null) {
            Box(Modifier.fillMaxSize().padding(horizontal = 64.dp), contentAlignment = Alignment.BottomCenter) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

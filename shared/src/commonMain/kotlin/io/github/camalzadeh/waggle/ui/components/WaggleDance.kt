package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The waggle dance: a straight "waggle run" with a fast side-to-side wiggle, then a return loop,
 * alternating right and left to trace a figure eight. Waggle plays it when a report is sent.
 */
@Composable
fun WaggleDance(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "dance")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "figure8",
    )
    val trail = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier.size(140.dp)) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val side = min(w, h)
        val center = Offset(w / 2f, h / 2f)
        val run = side * 0.42f
        val loopRadius = run / 2f
        val beePx = side * 0.3f
        val beeDp = with(density) { beePx.toDp() }

        Canvas(Modifier.fillMaxSize()) {
            val eight = Path().apply {
                moveTo(center.x, center.y + run / 2f)
                lineTo(center.x, center.y - run / 2f)
                arcTo(Rect(center, loopRadius), -90f, 180f, false)
                moveTo(center.x, center.y - run / 2f)
                arcTo(Rect(center, loopRadius), -90f, -180f, false)
            }
            drawPath(
                eight,
                trail.copy(alpha = if (active) 0.35f else 0.15f),
                style = Stroke(side * 0.012f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(side * 0.03f, side * 0.03f))),
            )
            drawCircle(trail.copy(alpha = 0.08f), side * 0.42f, center)
        }

        val cycle = t.toInt().coerceIn(0, 1)
        val q = t - cycle
        val waggleShare = 0.45f
        val position: Offset
        val heading: Float
        if (!active) {
            position = center
            heading = -90f
        } else if (q < waggleShare) {
            val r = q / waggleShare
            val wiggle = sin(r * 2f * PI.toFloat() * 7f) * side * 0.04f
            position = Offset(center.x + wiggle, center.y + run / 2f - run * r)
            heading = -90f + sin(r * 2f * PI.toFloat() * 7f) * 22f
        } else {
            val r = (q - waggleShare) / (1f - waggleShare)
            val direction = if (cycle == 0) 1f else -1f
            val theta = (-90f + direction * 180f * r) * PI.toFloat() / 180f
            position = Offset(center.x + cos(theta) * loopRadius, center.y + sin(theta) * loopRadius)
            val tangent = Offset(-sin(theta) * direction, cos(theta) * direction)
            heading = atan2(tangent.y, tangent.x) * 180f / PI.toFloat()
        }
        Bee(
            role = BeeRole.Worker,
            size = beeDp,
            flapping = active,
            modifier = Modifier
                .offset { IntOffset((position.x - beePx / 2f).roundToInt(), (position.y - beePx / 2f).roundToInt()) }
                .graphicsLayer { rotationZ = heading },
        )
    }
}

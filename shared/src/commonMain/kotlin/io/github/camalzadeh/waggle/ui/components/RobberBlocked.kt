package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.ui.theme.HiveColors
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Guard Bee at the hive entrance. Each time [trigger] changes, a robber bee (an injected
 * instruction found in server data) flies in, is stopped by the guard's shield and tumbles away.
 */
@Composable
fun RobberBlocked(
    trigger: Int,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(2300, easing = LinearEasing))
        }
    }
    val p = progress.value
    BoxWithConstraints(modifier.fillMaxWidth().height(110.dp)) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val guardSize = 46.dp
        val robberSize = 40.dp
        val guardPx = with(density) { guardSize.toPx() }
        val robberPx = with(density) { robberSize.toPx() }
        val skepWidth = with(density) { 64.dp.toPx() }
        val skepX = with(density) { 48.dp.toPx() }
        val groundY = h - with(density) { 8.dp.toPx() }

        // Timeline.
        val approach = FastOutSlowInEasing.transform((p / 0.42f).coerceIn(0f, 1f))
        val impact = ((p - 0.4f) / 0.35f).coerceIn(0f, 1f)
        val flee = FastOutSlowInEasing.transform(((p - 0.5f) / 0.5f).coerceIn(0f, 1f))
        val active = p < 1f

        val guardBaseX = skepX + skepWidth * 0.55f
        val lunge = if (p in 0.36f..0.62f) sin(((p - 0.36f) / 0.26f) * PI.toFloat()) * guardPx * 0.35f else 0f
        val guardX = guardBaseX + lunge
        val guardY = groundY - guardPx * 1.35f
        val contactX = guardBaseX + guardPx * 1.05f

        val robberX = when {
            p < 0.5f -> w + robberPx - (w + robberPx - contactX) * approach
            else -> contactX + (w + robberPx * 2 - contactX) * flee
        }
        val robberY = guardY - robberPx * 0.05f + sin(p * 40f) * robberPx * 0.08f - flee * h * 0.75f
        val robberSpin = flee * 540f

        Canvas(Modifier.fillMaxSize()) {
            drawSkep(Offset(skepX, groundY), skepWidth)
            if (active) {
                drawShieldBurst(Offset(contactX - robberPx * 0.05f, guardY + guardPx / 2f), impact, h * 0.55f)
            }
        }
        Bee(
            role = BeeRole.Guard,
            size = guardSize,
            modifier = Modifier.offset { IntOffset(guardX.roundToInt(), guardY.roundToInt()) },
        )
        if (active) {
            Bee(
                role = BeeRole.Robber,
                size = robberSize,
                facingRight = false,
                modifier = Modifier
                    .offset { IntOffset(robberX.roundToInt(), robberY.roundToInt()) }
                    .graphicsLayer {
                        rotationZ = robberSpin
                        alpha = 1f - ((p - 0.75f) / 0.25f).coerceIn(0f, 1f)
                    },
            )
            val labelAlpha = when {
                p < 0.45f -> 0f
                p < 0.55f -> (p - 0.45f) / 0.1f
                p < 0.85f -> 1f
                else -> 1f - (p - 0.85f) / 0.15f
            }
            Box(Modifier.fillMaxSize().padding(top = 6.dp, end = 12.dp), contentAlignment = Alignment.TopEnd) {
                Text(
                    "Intruder blocked",
                    modifier = Modifier.alpha(labelAlpha),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = HiveColors.Sting,
                )
            }
        }
    }
}

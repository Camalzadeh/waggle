package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.ui.theme.HiveColors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * One honeycomb cell: a wax hexagon filled with honey up to [fill] (0..1).
 *
 * The honey surface ripples gently, the level eases to new values, and a cell coloured
 * [HiveColors.Sting] pulses so critical metrics catch the eye.
 */
@Composable
fun HoneyCell(
    fill: Float,
    color: Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val level by animateFloatAsState(fill.coerceIn(0f, 1f), tween(1100, easing = FastOutSlowInEasing), label = "honey")
    val tint by androidx.compose.animation.animateColorAsState(color, tween(700), label = "tint")
    val transition = rememberInfiniteTransition(label = "cell")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "wave",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val critical = color == HiveColors.Sting
    val shape = HexagonShape()
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f

    Box(
        modifier = modifier
            .aspectRatio(HEX_ASPECT)
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .drawBehind {
                val corner = 0.07f * min(size.width, size.height)
                val hex = hexagonPath(size, cornerRadius = corner)
                drawCellBody(hex, dark)
                clipPath(hex) {
                    drawHoney(level, tint, phase, dark)
                    drawGloss()
                }
                drawCellBorder(hex, tint, selected, if (critical) pulse else 0f, dark)
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
            content()
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

private fun DrawScope.drawCellBody(hex: Path, dark: Boolean) {
    val top = if (dark) Color(0xFF2E2216) else Color(0xFFFFF7E2)
    val bottom = if (dark) Color(0xFF181109) else Color(0xFFF3E1B5)
    drawPath(hex, Brush.verticalGradient(listOf(top, bottom)))
    // Faint inner comb wall for depth.
    val inset = size.minDimension * 0.12f
    val inner = hexagonPath(
        Size(size.width - inset * 2 * HEX_ASPECT, size.height - inset * 2),
        cornerRadius = size.minDimension * 0.05f,
        origin = Offset(inset * HEX_ASPECT, inset),
    )
    drawPath(inner, (if (dark) HiveColors.Wax else HiveColors.Comb).copy(alpha = 0.05f), style = Stroke(size.minDimension * 0.02f))
}

private fun DrawScope.drawHoney(level: Float, color: Color, phase: Float, dark: Boolean) {
    if (level <= 0.001f) return
    val amplitude = size.height * 0.022f * (1f - level * 0.4f)
    val surface = size.height * (1f - level)
    val light = lerp(color, Color.White, if (dark) 0.18f else 0.3f)
    val deep = lerp(color, Color.Black, if (dark) 0.45f else 0.2f)

    // Back wave: slower, translucent, gives the honey thickness.
    drawPath(
        wavePath(surface - amplitude * 0.6f, amplitude, phase * 0.7f + 1.7f, 1.6f),
        Brush.verticalGradient(listOf(light.copy(alpha = 0.35f), deep.copy(alpha = 0.35f)), startY = surface, endY = size.height),
    )
    drawPath(
        wavePath(surface, amplitude, phase, 1.1f),
        Brush.verticalGradient(
            listOf(light.copy(alpha = 0.95f), color.copy(alpha = 0.92f), deep.copy(alpha = 0.95f)),
            startY = surface - amplitude,
            endY = size.height,
        ),
    )
    // Surface sheen.
    drawPath(
        wavePath(surface, amplitude, phase, 1.1f, closed = false),
        Color.White.copy(alpha = 0.28f),
        style = Stroke(size.minDimension * 0.012f),
    )
    // A few slow bubbles.
    for (i in 0 until 3) {
        val t = ((phase / (2 * PI).toFloat()) + i / 3f) % 1f
        val y = size.height - (size.height - surface) * t
        if (y > surface + amplitude * 2) {
            val x = size.width * (0.3f + 0.2f * i) + sin(phase * 2 + i) * size.width * 0.02f
            drawCircle(Color.White.copy(alpha = 0.22f * (1f - t)), radius = size.minDimension * (0.012f + 0.006f * i), center = Offset(x, y))
        }
    }
}

private fun DrawScope.wavePath(base: Float, amplitude: Float, phase: Float, waves: Float, closed: Boolean = true): Path {
    val path = Path()
    val steps = 32
    for (s in 0..steps) {
        val x = size.width * s / steps
        val y = base + amplitude * sin(x / size.width * 2f * PI.toFloat() * waves + phase)
        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (closed) {
        path.lineTo(size.width, size.height)
        path.lineTo(0f, size.height)
        path.close()
    }
    return path
}

private fun DrawScope.drawGloss() {
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(size.width * 0.34f, size.height * 0.16f),
            radius = size.width * 0.32f,
        ),
        topLeft = Offset(size.width * 0.08f, size.height * 0.02f),
        size = Size(size.width * 0.55f, size.height * 0.28f),
    )
}

private fun DrawScope.drawCellBorder(hex: Path, color: Color, selected: Boolean, pulse: Float, dark: Boolean) {
    val width = size.minDimension * 0.05f
    if (selected) {
        drawPath(hex, color.copy(alpha = 0.55f), style = Stroke(width * 2.6f))
    }
    if (pulse > 0f) {
        drawPath(hex, HiveColors.Sting.copy(alpha = 0.25f + 0.55f * pulse), style = Stroke(width * (1.6f + 1.4f * pulse)))
    }
    val wax = if (dark) HiveColors.Wax else HiveColors.Comb
    drawPath(
        hex,
        Brush.linearGradient(
            listOf(wax.copy(alpha = if (dark) 0.55f else 0.45f), color.copy(alpha = 0.85f), lerp(color, Color.Black, 0.3f)),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        style = Stroke(width),
    )
}

/** Soft shadow that keeps text readable over honey of any colour. */
val HoneyTextShadow = androidx.compose.ui.graphics.Shadow(
    color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f),
    offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
    blurRadius = 4f,
)

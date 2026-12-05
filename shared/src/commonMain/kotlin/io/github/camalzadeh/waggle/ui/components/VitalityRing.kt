package io.github.camalzadeh.waggle.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.camalzadeh.waggle.ui.theme.scoreColor
import kotlin.math.roundToInt

/**
 * Colony vitality: a 0..100 health score drawn as a hexagonal progress ring.
 */
@Composable
fun VitalityRing(
    score: Int,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    label: String = "VITALITY",
) {
    val value by animateFloatAsState(score.coerceIn(0, 100).toFloat(), tween(1200, easing = FastOutSlowInEasing), label = "vitality")
    val color by animateColorAsState(scoreColor(value.roundToInt()), tween(600), label = "vitalityColor")
    val track = MaterialTheme.colorScheme.outlineVariant
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.085f
            val radius = this.size.minDimension / 2f - stroke
            val ring = hexagonAt(Offset(this.size.width / 2f, this.size.height / 2f), radius, pointyTop = true, cornerRadius = radius * 0.14f)
            drawPath(ring, color.copy(alpha = 0.10f))
            drawPath(ring, track, style = Stroke(stroke, join = StrokeJoin.Round))
            val measure = PathMeasure()
            measure.setPath(ring, true)
            val segment = Path()
            measure.getSegment(0f, measure.length * value / 100f, segment, true)
            drawPath(segment, color.copy(alpha = 0.35f), style = Stroke(stroke * 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(segment, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                value.roundToInt().toString(),
                fontSize = (size.value * 0.3f).sp,
                fontWeight = FontWeight.ExtraBold,
                color = color,
            )
            Text(
                label,
                fontSize = (size.value * 0.085f).coerceAtLeast(8f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

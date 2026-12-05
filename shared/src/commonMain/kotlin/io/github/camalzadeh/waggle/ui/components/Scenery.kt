package io.github.camalzadeh.waggle.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.camalzadeh.waggle.ui.theme.HiveColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A traditional straw skep (dome hive) whose base centre is at [base].
 * Returns the centre of its entrance.
 */
internal fun DrawScope.drawSkep(base: Offset, width: Float): Offset {
    val bands = 4
    val bandHeight = width * 0.2f
    for (i in 0 until bands) {
        val t = i / (bands - 1f)
        val w = width * (1f - 0.17f * i - 0.05f * t * t)
        val y = base.y - bandHeight * (i + 1)
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFF2C46B), Color(0xFFC98A2E)),
                startY = y,
                endY = y + bandHeight,
            ),
            topLeft = Offset(base.x - w / 2f, y),
            size = Size(w, bandHeight * 1.04f),
            cornerRadius = CornerRadius(bandHeight / 2f),
        )
        drawRoundRect(
            color = Color(0xFF7A4E17).copy(alpha = 0.45f),
            topLeft = Offset(base.x - w / 2f, y),
            size = Size(w, bandHeight * 1.04f),
            cornerRadius = CornerRadius(bandHeight / 2f),
            style = Stroke(width * 0.02f),
        )
    }
    val topY = base.y - bandHeight * bands
    drawCircle(Color(0xFFE2AE52), width * 0.12f, Offset(base.x, topY + width * 0.03f))
    // Entrance.
    val entrance = Offset(base.x, base.y - bandHeight * 0.55f)
    drawOval(
        Color(0xFF2A1705),
        topLeft = Offset(entrance.x - width * 0.13f, entrance.y - bandHeight * 0.45f),
        size = Size(width * 0.26f, bandHeight * 0.8f),
    )
    // Ground shadow.
    drawOval(Color.Black.copy(alpha = 0.18f), Offset(base.x - width * 0.6f, base.y - width * 0.02f), Size(width * 1.2f, width * 0.1f))
    return entrance
}

/** A five-petal meadow flower with a stem, its bloom centred on [center]. */
internal fun DrawScope.drawFlower(center: Offset, radius: Float, petal: Color = Color(0xFFF7A8C8)) {
    drawLine(HiveColors.Clover.copy(alpha = 0.9f), center, center + Offset(0f, radius * 3.2f), strokeWidth = radius * 0.28f)
    val leaf = Path().apply {
        moveTo(center.x, center.y + radius * 2.2f)
        quadraticTo(center.x + radius * 1.6f, center.y + radius * 1.4f, center.x + radius * 1.9f, center.y + radius * 2.4f)
        quadraticTo(center.x + radius, center.y + radius * 2.8f, center.x, center.y + radius * 2.2f)
    }
    drawPath(leaf, HiveColors.Clover)
    for (i in 0 until 5) {
        val angle = (i * 72.0 - 90.0) * PI / 180.0
        val c = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (radius * 0.72f)
        drawCircle(Brush.radialGradient(listOf(Color.White, petal), center = c, radius = radius * 0.7f), radius * 0.62f, c)
    }
    drawCircle(HiveColors.Pollen, radius * 0.45f, center)
    drawCircle(HiveColors.HoneyDeep.copy(alpha = 0.6f), radius * 0.45f, center, style = Stroke(radius * 0.08f))
}

/** Expanding hexagon shock ring, used when Guard Bee blocks something. */
internal fun DrawScope.drawShieldBurst(center: Offset, progress: Float, maxRadius: Float) {
    if (progress <= 0f || progress >= 1f) return
    val r = maxRadius * (0.25f + 0.75f * progress)
    val alpha = (1f - progress)
    drawPath(hexagonAt(center, r, pointyTop = true, cornerRadius = r * 0.12f), HiveColors.Royal.copy(alpha = 0.35f * alpha))
    drawPath(hexagonAt(center, r, pointyTop = true, cornerRadius = r * 0.12f), Color(0xFFB79CFF).copy(alpha = alpha), style = Stroke(maxRadius * 0.06f))
    drawPath(hexagonAt(center, r * 0.7f, pointyTop = true, cornerRadius = r * 0.1f), HiveColors.Honey.copy(alpha = 0.8f * alpha), style = Stroke(maxRadius * 0.035f))
    for (i in 0 until 6) {
        val angle = (i * 60.0 + 30.0) * PI / 180.0
        val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        drawLine(HiveColors.Pollen.copy(alpha = alpha), center + dir * (r * 1.05f), center + dir * (r * 1.3f), strokeWidth = maxRadius * 0.04f)
    }
}

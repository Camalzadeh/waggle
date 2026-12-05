package io.github.camalzadeh.waggle.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Width / height of a regular flat-topped hexagon. */
const val HEX_ASPECT: Float = 1.1547005f

private val SQRT3 = sqrt(3f)

/**
 * A hexagon that fills its bounds exactly, with softly rounded corners.
 *
 * @param pointyTop `false` (default) gives a flat top, like a honeycomb seen from the front.
 * @param cornerFraction Corner radius as a fraction of the shorter side.
 */
class HexagonShape(
    val pointyTop: Boolean = false,
    private val cornerFraction: Float = 0.07f,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(hexagonPath(size, pointyTop, cornerFraction * min(size.width, size.height)))
}

/** The six corners of a hexagon stretched to [size], clockwise from the right (flat) or top (pointy). */
fun hexagonVertices(size: Size, pointyTop: Boolean, origin: Offset = Offset.Zero): List<Offset> {
    val cx = origin.x + size.width / 2f
    val cy = origin.y + size.height / 2f
    return List(6) { i ->
        if (pointyTop) {
            val angle = (-90.0 + 60.0 * i) * PI / 180.0
            Offset(
                cx + (size.width / SQRT3) * cos(angle).toFloat(),
                cy + (size.height / 2f) * sin(angle).toFloat(),
            )
        } else {
            val angle = (60.0 * i) * PI / 180.0
            Offset(
                cx + (size.width / 2f) * cos(angle).toFloat(),
                cy + (size.height / SQRT3) * sin(angle).toFloat(),
            )
        }
    }
}

/** A hexagon path for [size] at [origin]; corners are rounded by [cornerRadius] pixels. */
fun hexagonPath(
    size: Size,
    pointyTop: Boolean = false,
    cornerRadius: Float = 0f,
    origin: Offset = Offset.Zero,
): Path = roundedPolygon(hexagonVertices(size, pointyTop, origin), cornerRadius)

/** A hexagon of circumradius [radius] centred on [center]. */
fun hexagonAt(center: Offset, radius: Float, pointyTop: Boolean = false, cornerRadius: Float = 0f): Path {
    val size = if (pointyTop) Size(radius * SQRT3, radius * 2f) else Size(radius * 2f, radius * SQRT3)
    return hexagonPath(size, pointyTop, cornerRadius, Offset(center.x - size.width / 2f, center.y - size.height / 2f))
}

private fun roundedPolygon(vertices: List<Offset>, radius: Float): Path {
    val path = Path()
    if (radius <= 0f) {
        vertices.forEachIndexed { i, v -> if (i == 0) path.moveTo(v.x, v.y) else path.lineTo(v.x, v.y) }
        path.close()
        return path
    }
    val n = vertices.size
    for (i in 0 until n) {
        val v = vertices[i]
        val prev = vertices[(i + n - 1) % n]
        val next = vertices[(i + 1) % n]
        val a = v + (prev - v).normalized() * radius
        val b = v + (next - v).normalized() * radius
        if (i == 0) path.moveTo(a.x, a.y) else path.lineTo(a.x, a.y)
        path.quadraticTo(v.x, v.y, b.x, b.y)
    }
    path.close()
    return path
}

private fun Offset.normalized(): Offset {
    val d = getDistance()
    return if (d == 0f) this else Offset(x / d, y / d)
}

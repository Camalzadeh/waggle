package io.github.camalzadeh.waggle.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lays [count] flat-topped cells out as a real honeycomb: columns interlock, and every other
 * column sits half a cell lower. The number of columns follows the available width and the
 * comb is centred horizontally.
 *
 * @param cellSize Width of one cell; its height follows the hexagon ratio.
 */
@Composable
fun HoneycombGrid(
    count: Int,
    modifier: Modifier = Modifier,
    cellSize: Dp = 120.dp,
    spacing: Dp = 6.dp,
    cell: @Composable (index: Int) -> Unit,
) {
    Layout(
        content = { repeat(count) { index -> Box { cell(index) } } },
        modifier = modifier,
    ) { measurables, constraints ->
        val w = cellSize.toPx()
        val h = w / HEX_ASPECT
        val gap = spacing.toPx()
        val colStep = w * 0.75f + gap * 0.866f
        val rowStep = h + gap
        val columns = if (constraints.hasBoundedWidth) {
            max(1, ((constraints.maxWidth - w) / colStep).toInt() + 1)
        } else {
            max(1, count)
        }.coerceAtMost(max(1, count))
        val rows = (count + columns - 1) / max(1, columns)
        val usedWidth = (columns - 1) * colStep + w
        val hasShiftedColumn = columns > 1
        val height = if (count == 0) 0f else rows * rowStep - gap + if (hasShiftedColumn) rowStep / 2f else 0f
        val layoutWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else usedWidth.roundToInt()
        val left = (layoutWidth - usedWidth) / 2f
        val childConstraints = Constraints.fixed(w.roundToInt(), h.roundToInt())
        val placeables = measurables.map { it.measure(childConstraints) }

        layout(layoutWidth, height.roundToInt().coerceIn(constraints.minHeight, max(constraints.minHeight, constraints.maxHeight))) {
            placeables.forEachIndexed { index, placeable ->
                val column = index % columns
                val row = index / columns
                val x = left + column * colStep
                val y = row * rowStep + if (column % 2 == 1) rowStep / 2f else 0f
                placeable.place(x.roundToInt(), y.roundToInt())
            }
        }
    }
}

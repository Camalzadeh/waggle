package com.jamalzadeh.waggle.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Lays [count] flat-topped cells out as a real honeycomb: columns interlock, and every other
 * column sits half a cell lower. The comb is centred horizontally.
 *
 * The layout adapts to the width it gets: cells grow up to [cellSize] and shrink down to
 * [minCellSize], and the number of columns is chosen so the last row is never left with a
 * lonely cell when a more even shape fits.
 */
@Composable
fun HoneycombGrid(
    count: Int,
    modifier: Modifier = Modifier,
    cellSize: Dp = 120.dp,
    minCellSize: Dp = cellSize * 0.72f,
    spacing: Dp = 6.dp,
    cell: @Composable (index: Int) -> Unit,
) {
    Layout(
        content = { repeat(count) { index -> Box { cell(index) } } },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = spacing.toPx()
        val shape = if (constraints.hasBoundedWidth) {
            CombShape.choose(count, constraints.maxWidth.toFloat(), cellSize.toPx(), minCellSize.toPx(), gap)
        } else {
            CombShape(max(1, count), cellSize.toPx())
        }
        val columns = shape.columns
        val w = shape.cellWidth
        val h = w / HEX_ASPECT
        val colStep = w * 0.75f + gap * 0.866f
        val rowStep = h + gap
        val rows = (count + columns - 1) / columns
        val usedWidth = (columns - 1) * colStep + w
        val hasShiftedColumn = columns > 1 && count > 1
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

/** How many columns a comb uses and how wide each cell is. */
internal data class CombShape(val columns: Int, val cellWidth: Float) {
    companion object {
        fun choose(count: Int, width: Float, maxCell: Float, minCell: Float, gap: Float): CombShape {
            if (count <= 1) return CombShape(1, min(maxCell, width))
            val candidates = (1..count).map { columns ->
                val fit = (width - gap * 0.866f * (columns - 1)) / (1f + 0.75f * (columns - 1))
                CombShape(columns, min(maxCell, fit))
            }.filter { it.columns == 1 || it.cellWidth >= minCell }
            val biggest = candidates.maxOf { it.cellWidth }
            val roomy = candidates.filter { it.cellWidth >= biggest * 0.85f }
            fun rows(shape: CombShape) = (count + shape.columns - 1) / shape.columns
            fun even(shape: CombShape): Boolean {
                val last = count - (rows(shape) - 1) * shape.columns
                return rows(shape) == 1 || last * 2 >= shape.columns
            }
            val pool = roomy.filter(::even).ifEmpty { roomy }
            return pool.minWith(compareBy<CombShape> { rows(it) }.thenByDescending { it.cellWidth })
        }
    }
}

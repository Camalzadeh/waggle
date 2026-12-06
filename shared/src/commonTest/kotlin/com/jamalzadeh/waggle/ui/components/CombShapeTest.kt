package com.jamalzadeh.waggle.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CombShapeTest {

    private fun shape(count: Int, width: Float) = CombShape.choose(count, width, maxCell = 160f, minCell = 104f, gap = 6f)

    @Test
    fun aNarrowPhoneUsesTwoFullSizeColumns() {
        val comb = shape(7, 290f)
        assertEquals(2, comb.columns)
        assertEquals(160f, comb.cellWidth)
    }

    @Test
    fun aMediumPaneAvoidsALonelyLastCell() {
        // 3 columns would leave one cell alone on a third row; 4 columns give a 4 + 3 comb.
        assertEquals(4, shape(7, 600f).columns)
    }

    @Test
    fun aWideWindowLaysEveryCellInOneRow() {
        assertEquals(7, shape(7, 1400f).columns)
    }

    @Test
    fun cellsNeverDropBelowTheMinimumWhenMoreRowsAreAllowed() {
        val comb = shape(7, 400f)
        assertTrue(comb.cellWidth >= 104f)
    }

    @Test
    fun aSingleCellIsCentredAndCapped() {
        assertEquals(CombShape(1, 160f), shape(1, 900f))
    }
}

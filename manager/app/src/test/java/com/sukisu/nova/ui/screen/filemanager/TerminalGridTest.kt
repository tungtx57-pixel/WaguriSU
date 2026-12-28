package com.sukisu.nova.ui.screen.filemanager

import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalGridTest {
    @Test
    fun fitsFullCellsAtBothReferenceWindowWidths() {
        val full = TerminalGrid(cell = 11.5f, spacing = 21.6f, ascent = -17.2f, margin = 4.6f)
        val floating = TerminalGrid(cell = 8.1f, spacing = 15.5f, ascent = -12.1f, margin = 3.2f)
        assertEquals(50, full.columns(590))
        assertEquals(50, floating.columns(414))
        assertEquals(22, full.step)
        assertEquals(16, floating.step)
        assertEquals(25, full.rows(574))
        assertEquals(32, floating.rows(518))
    }

    @Test
    fun keepsSelectionAndDrawingAlignedAcrossWideAndSupplementaryCharacters() {
        val grid = TerminalGrid(10f, 20f, -15f, 3f)
        val row = "Việt中文🙂!"
        assertEquals(4, grid.offset(row, 4))
        assertEquals(4, grid.offset(row, 5))
        assertEquals(5, grid.offset(row, 6))
        assertEquals(6, grid.offset(row, 9))
        assertEquals(8, grid.offset(row, 10))
        assertEquals(103f, grid.x(row, 8), 0f)
        assertEquals(row.length, grid.offset(row, 200))
    }
}

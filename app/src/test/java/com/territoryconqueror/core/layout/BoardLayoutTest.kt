package com.territoryconqueror.core.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardLayoutTest {

    private fun assertFitsAndCentred(layout: BoardLayout) {
        assertTrue("board inside screen", layout.left >= 0 && layout.top >= 0)
        assertTrue("board inside screen", layout.right <= layout.screenWidth && layout.bottom <= layout.screenHeight)
        // Centred to within one pixel (integer division).
        assertTrue(kotlin.math.abs(layout.left - (layout.screenWidth - layout.right)) <= 1)
        assertTrue(kotlin.math.abs(layout.top - (layout.screenHeight - layout.bottom)) <= 1)
    }

    @Test
    fun `typical phone landscape leaves room for both HUD panels`() {
        val density = 2.75f
        val layout = BoardLayout.compute(2400, 1080, density, 60, 60)
        assertTrue(layout.isLandscape)
        assertFitsAndCentred(layout)
        val panel = (BoardLayout.MIN_PANEL_DP * density).toInt()
        assertTrue("left panel width ${layout.left} >= $panel", layout.left >= panel)
        assertTrue(layout.screenWidth - layout.right >= panel)
        // Height-limited: (1080 - 2 * 33px margin) / 60 rows = 16.9 -> 16 px cells, a 960 px board.
        assertEquals(16, layout.cellSize)
    }

    @Test
    fun `cell size is the largest whole pixel size that fits`() {
        val density = 2f
        val w = 2000
        val h = 1000
        val layout = BoardLayout.compute(w, h, density, 60, 60)
        val margin = (BoardLayout.EDGE_MARGIN_DP * density).toInt()
        val panel = (BoardLayout.MIN_PANEL_DP * density).toInt()
        val expected = minOf((w - 2 * panel) / 60, (h - 2 * margin) / 60)
        assertEquals(expected, layout.cellSize)
        assertEquals(layout.cellSize * 60, layout.boardWidth)
    }

    @Test
    fun `portrait puts panels above and below`() {
        val density = 2f
        val layout = BoardLayout.compute(1600, 2560, density, 60, 60)
        assertFalse(layout.isLandscape)
        assertFitsAndCentred(layout)
        val panel = (BoardLayout.MIN_PANEL_DP * density).toInt()
        assertTrue(layout.top >= panel)
        assertTrue(layout.screenHeight - layout.bottom >= panel)
    }

    @Test
    fun `tiny surfaces never produce a zero cell size`() {
        val layout = BoardLayout.compute(100, 50, 3f, 60, 60)
        assertEquals(1, layout.cellSize)
    }

    @Test
    fun `cell centres map to screen pixels`() {
        val layout = BoardLayout(1000, 600, left = 200, top = 30, cellSize = 9, columns = 60, rows = 60, isLandscape = true)
        assertEquals(204.5f, layout.centerX(0f), 0.0001f)
        assertEquals(30f + 59.5f * 9, layout.centerY(59f), 0.0001f)
        assertEquals(layout.centerX(3f) + 4.5f, layout.centerX(3.5f), 0.0001f) // fractional (interpolated) positions
    }
}

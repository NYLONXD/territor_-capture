package com.genoma.territoryconqueror.core.geometry

import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.testutil.own
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

class TerritoryOutlineTest {

    /** Collects the curves as polygons (end points and the middle of every curve). */
    private class Loops : TerritoryOutline.Sink {
        val all = ArrayList<ArrayList<Pair<Float, Float>>>()
        override fun moveTo(x: Float, y: Float) {
            all += arrayListOf(x to y)
        }

        override fun quadTo(controlX: Float, controlY: Float, x: Float, y: Float) {
            val (px, py) = all.last().last()
            all.last() += (px + 2 * controlX + x) / 4 to (py + 2 * controlY + y) / 4
            all.last() += x to y
        }

        override fun close() {
            val (sx, sy) = all.last().first()
            val (ex, ey) = all.last().last()
            assertTrue("the outline ends where it began", hypot(sx - ex, sy - ey) < 0.01f)
        }

        fun area(index: Int): Float {
            val p = all[index]
            var sum = 0f
            for (i in p.indices) {
                val (ax, ay) = p[i]
                val (bx, by) = p[(i + 1) % p.size]
                sum += ax * by - bx * ay
            }
            return sum / 2
        }
    }

    private fun trace(grid: Grid, player: Int = 0) = Loops().also { TerritoryOutline(grid.size).trace(grid.owner, player, it) }

    private fun Grid.disc(id: Int, cx: Float, cy: Float, r: Float) {
        for (y in 0 until size) for (x in 0 until size) {
            if (hypot(x + 0.5f - cx, y + 0.5f - cy) <= r) setOwner(index(x, y), id)
        }
    }

    @Test
    fun `nothing owned, nothing drawn`() {
        val grid = Grid(60)
        assertFalse(TerritoryOutline(60).trace(grid.owner, 0, Loops()))
    }

    @Test
    fun `a disc of cells comes out as a smooth circle`() {
        val grid = Grid(100).apply { disc(0, 50f, 50f, 15f) }
        val loops = trace(grid)
        assertEquals(1, loops.all.size)
        for ((x, y) in loops.all[0]) {
            assertEquals("every point is on the circle", 15f, hypot(x - 50f, y - 50f), 0.45f)
        }
        assertEquals((PI * 15 * 15).toFloat(), abs(loops.area(0)), 35f)
    }

    @Test
    fun `no corner of a cell survives on a slanted border`() {
        // Everything below a 30-degree line.
        val grid = Grid(100)
        for (y in 20 until 80) for (x in 20 until 80) {
            if (y + 0.5f > 50f + (x + 0.5f - 50f) * 0.577f) grid.setOwner(grid.index(x, y), 0)
        }
        val border = trace(grid).all[0].filter { (x, y) -> x in 30f..70f && y < 64f }
        assertTrue(border.size > 20)
        for ((x, y) in border) {
            val distance = abs(y - (50f + (x - 50f) * 0.577f)) * 0.866f
            assertTrue("($x, $y) is $distance off the line", distance < 0.35f)
        }
    }

    @Test
    fun `a hole gets its own outline, running the other way`() {
        val grid = Grid(100).apply {
            disc(0, 50f, 50f, 25f)
            disc(1, 50f, 50f, 8f)
        }
        val loops = trace(grid)
        assertEquals(2, loops.all.size)
        assertTrue("opposite directions", loops.area(0) * loops.area(1) < 0)
        assertEquals("the neighbour fills the hole", 1, trace(grid, player = 1).all.size)
    }

    @Test
    fun `land at the rim reaches past the edge of the page`() {
        val grid = Grid(100).apply { own(0, 80, 40, 99, 60) }
        val farthest = trace(grid).all[0].maxOf { (x, y) -> hypot(x - 50f, y - 50f) }
        assertTrue("the renderer clips it to the circle: $farthest", farthest > 50.5f)
    }

    @Test
    fun `specks too small to see are skipped and traces can be repeated`() {
        val outline = TerritoryOutline(100)
        val grid = Grid(100).apply { own(0, 50, 50, 50, 50) }
        assertFalse(outline.trace(grid.owner, 0, Loops()))
        grid.disc(0, 50f, 50f, 10f)
        val a = Loops().also { outline.trace(grid.owner, 0, it) }
        val b = Loops().also { outline.trace(grid.owner, 0, it) }
        assertEquals(a.all, b.all)
    }
}

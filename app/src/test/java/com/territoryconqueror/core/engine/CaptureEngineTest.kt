package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.core.model.PlayerIds.NEUTRAL
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureEngineTest {

    private fun Grid.own(id: Int, x0: Int, y0: Int, x1: Int = x0, y1: Int = y0) {
        for (y in y0..y1) for (x in x0..x1) setOwner(index(x, y), id, 0)
    }

    /** Builds an ordered trail, marks it on the grid and returns the index array. */
    private fun Grid.trailOf(id: Int, vararg cells: Pair<Int, Int>): IntArray {
        val out = IntArray(cells.size)
        cells.forEachIndexed { k, (x, y) ->
            out[k] = index(x, y)
            setTrail(out[k], id)
        }
        return out
    }

    @Test
    fun `u-shaped trail encloses the pocket and converts the trail`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 2, 2, 4, 2)          // a row of home cells
        grid.own(1, 9, 9)                     // an opponent elsewhere keeps the outside region
        val trail = grid.trailOf(HUMAN, 2 to 3, 2 to 4, 3 to 4, 4 to 4, 4 to 3)

        val result = CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(4, 2), tick = 0)

        assertEquals(HUMAN, grid.ownerAt(3, 3))
        assertEquals(5, result.trailCellsConverted)
        assertEquals(1, result.enclosedCells)
        assertEquals(1, result.regionsCaptured)
        assertEquals(3 + 5 + 1, grid.ownedCount(HUMAN))
        assertTrue("trail markers removed", trail.all { grid.trail[it] == -1 })
        assertEquals(NEUTRAL, grid.ownerAt(6, 6))
    }

    @Test
    fun `region containing opponent territory is preserved`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 2, 2, 6, 2)
        grid.own(1, 4, 4)                     // opponent cell inside the loop
        grid.own(1, 9, 9)
        val trail = grid.trailOf(HUMAN, 2 to 3, 2 to 4, 2 to 5, 3 to 5, 4 to 5, 5 to 5, 6 to 5, 6 to 4, 6 to 3)

        val result = CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(6, 2), 0)

        assertEquals(0, result.enclosedCells)
        assertEquals(1, grid.ownerAt(4, 4))
        assertEquals(NEUTRAL, grid.ownerAt(3, 3))
        assertEquals(HUMAN, grid.ownerAt(2, 5))  // trail still becomes territory
    }

    @Test
    fun `one closure can capture several separate regions`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 1, 2, 7, 2)
        grid.own(HUMAN, 4, 3)                 // divider splits the pocket in two
        grid.own(1, 9, 9)
        val trail = grid.trailOf(HUMAN, 1 to 3, 1 to 4, 2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4, 7 to 4, 7 to 3)

        val result = CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(7, 2), 0)

        assertEquals(2, result.regionsCaptured)
        assertEquals(4, result.enclosedCells)
        for (x in listOf(2, 3, 5, 6)) assertEquals(HUMAN, grid.ownerAt(x, 3))
    }

    @Test
    fun `board edge acts as a wall for captures in a corner`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 0, 0, 2, 0)
        grid.own(1, 9, 9)
        val trail = grid.trailOf(HUMAN, 3 to 0, 3 to 1, 3 to 2, 2 to 2, 1 to 2, 0 to 2, 0 to 1)

        val result = CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(0, 0), 0)

        assertEquals(2, result.enclosedCells)
        assertEquals(HUMAN, grid.ownerAt(1, 1))
        assertEquals(HUMAN, grid.ownerAt(2, 1))
    }

    @Test
    fun `wall-to-wall line captures the side without opponents`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 0, 0, 0, 9)           // left column
        grid.own(HUMAN, 9, 0, 9, 9)           // right column
        grid.own(1, 5, 8)                     // opponent lives in the bottom half
        val trail = grid.trailOf(HUMAN, *(1..8).map { it to 5 }.toTypedArray())

        CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(9, 5), 0)

        for (y in 0..4) for (x in 1..8) assertEquals("top ($x,$y)", HUMAN, grid.ownerAt(x, y))
        assertEquals(NEUTRAL, grid.ownerAt(3, 7))
        assertEquals(1, grid.ownerAt(5, 8))
    }

    @Test
    fun `opponent trail inside a captured region is reported as swallowed`() {
        val grid = Grid(12, 12)
        grid.own(HUMAN, 1, 1, 7, 1)
        grid.own(1, 11, 11)
        grid.trailOf(1, 4 to 3)               // opponent trail cell inside the pocket
        val trail = grid.trailOf(HUMAN, 1 to 2, 1 to 3, 1 to 4, 1 to 5, 2 to 5, 3 to 5, 4 to 5, 5 to 5, 6 to 5, 7 to 5, 7 to 4, 7 to 3, 7 to 2)

        val result = CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(7, 1), 0)

        assertTrue(result.swallowedTrail[1])
        assertFalse(result.swallowedTrail[2])
        assertEquals(HUMAN, grid.ownerAt(4, 3))
    }

    @Test
    fun `trail crossing opponent territory steals those cells`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 0, 0, 0, 9)
        grid.own(1, 3, 3, 5, 5)
        val trail = grid.trailOf(HUMAN, 1 to 4, 2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4, 6 to 3, 6 to 2, 5 to 2, 4 to 2, 3 to 2, 2 to 2, 1 to 2)

        CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(0, 2), 0)

        assertEquals(HUMAN, grid.ownerAt(4, 4))
        assertEquals(1, grid.ownerAt(4, 5))
        assertEquals(grid.recount(1), grid.ownedCount(1))
        assertEquals(grid.recount(HUMAN), grid.ownedCount(HUMAN))
    }

    @Test
    fun `capture is deterministic`() {
        fun run(): IntArray {
            val grid = Grid(16, 16)
            grid.own(HUMAN, 2, 2, 8, 2)
            grid.own(1, 15, 15)
            grid.own(2, 5, 4)
            val trail = grid.trailOf(HUMAN, 2 to 3, 2 to 4, 2 to 5, 2 to 6, 3 to 6, 4 to 6, 5 to 6, 6 to 6, 7 to 6, 8 to 6, 8 to 5, 8 to 4, 8 to 3)
            CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(8, 2), 7)
            return grid.owner.copyOf()
        }
        assertArrayEquals(run(), run())
    }

    @Test
    fun `enclosed cells ripple outwards from the closing point`() {
        val grid = Grid(20, 20)
        grid.own(HUMAN, 0, 0, 19, 0)
        grid.own(1, 19, 19)
        val trail = grid.trailOf(HUMAN, *((1..6).map { 0 to it } + (1..19).map { it to 6 } + (5 downTo 1).map { 19 to it }).toTypedArray())

        CaptureEngine(grid).closeTrail(HUMAN, trail, trail.size, grid.index(19, 0), tick = 100)

        val near = grid.changeTick[grid.index(18, 1)]
        val far = grid.changeTick[grid.index(1, 5)]
        assertTrue("near cells reveal first ($near < $far)", near < far)
        assertEquals("trail cells solidify immediately", 100, grid.changeTick[grid.index(10, 6)])
    }
}

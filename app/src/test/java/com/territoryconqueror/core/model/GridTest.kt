package com.territoryconqueror.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridTest {

    @Test
    fun `index round-trips coordinates`() {
        val grid = Grid(60, 60)
        val i = grid.index(17, 42)
        assertEquals(17, grid.xOf(i))
        assertEquals(42, grid.yOf(i))
        assertEquals(3600, grid.cellCount)
    }

    @Test
    fun `new grid is neutral with no trails`() {
        val grid = Grid(10, 10)
        assertTrue(grid.owner.all { it == PlayerIds.NEUTRAL })
        assertTrue(grid.trail.all { it == PlayerIds.NONE })
        assertEquals(0, grid.ownedCount(PlayerIds.HUMAN))
    }

    @Test
    fun `setOwner keeps counters and animation state in sync`() {
        val grid = Grid(10, 10)
        val cell = grid.index(3, 3)
        grid.setOwner(cell, 1, visibleFromTick = 5)
        assertEquals(1, grid.ownedCount(1))
        assertEquals(PlayerIds.NEUTRAL, grid.previousOwner[cell])
        assertEquals(5, grid.changeTick[cell])

        grid.setOwner(cell, 2, visibleFromTick = 9)
        assertEquals(0, grid.ownedCount(1))
        assertEquals(1, grid.ownedCount(2))
        assertEquals(1, grid.previousOwner[cell])

        grid.setOwner(cell, PlayerIds.NEUTRAL, visibleFromTick = 12)
        assertEquals(0, grid.ownedCount(2))
        assertEquals(grid.recount(2), grid.ownedCount(2))
    }

    @Test
    fun `version changes only on real changes`() {
        val grid = Grid(10, 10)
        val v0 = grid.version
        grid.setOwner(0, PlayerIds.NEUTRAL, 0) // no-op
        assertEquals(v0, grid.version)
        grid.setTrail(0, 1)
        assertTrue(grid.version > v0)
    }

    @Test
    fun `bounds checks`() {
        val grid = Grid(5, 4)
        assertTrue(grid.inBounds(0, 0))
        assertTrue(grid.inBounds(4, 3))
        assertFalse(grid.inBounds(5, 0))
        assertFalse(grid.inBounds(0, 4))
        assertFalse(grid.inBounds(-1, 2))
    }

    @Test
    fun `percent uses total board cells`() {
        val grid = Grid(10, 10)
        repeat(25) { grid.setOwner(it, 0, 0) }
        assertEquals(25f, grid.ownedPercent(0), 0.0001f)
    }
}

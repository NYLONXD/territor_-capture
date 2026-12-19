package com.genoma.territoryconqueror.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class GridTest {

    @Test
    fun `the page is round`() {
        val grid = Grid(100)
        assertEquals(PlayerIds.OUTSIDE, grid.ownerAt(2f, 2f))
        assertEquals(PlayerIds.NEUTRAL, grid.ownerAt(50f, 1f))
        assertEquals(PlayerIds.NEUTRAL, grid.ownerAt(99f, 50f))
        assertEquals(PlayerIds.OUTSIDE, grid.ownerAt(-1f, 50f))
        assertEquals(PlayerIds.OUTSIDE, grid.ownerAt(50f, 100f))
        assertEquals(PI * 50 * 50, grid.playableCells.toDouble(), 60.0)
        assertFalse(grid.isInside(0, 0))
        assertTrue(grid.isInside(50, 50))
    }

    @Test
    fun `setOwner keeps the counters in sync and never touches the corners`() {
        val grid = Grid(40)
        val cell = grid.index(20, 20)
        grid.setOwner(cell, 1)
        assertEquals(1, grid.ownedCount(1))
        grid.setOwner(cell, 2)
        assertEquals(0, grid.ownedCount(1))
        assertEquals(1, grid.ownedCount(2))
        grid.setOwner(cell, PlayerIds.NEUTRAL)
        assertEquals(0, grid.ownedCount(2))
        assertEquals(grid.recount(2), grid.ownedCount(2))

        grid.setOwner(0, 1)
        assertEquals(PlayerIds.OUTSIDE, grid.owner[0])
        assertEquals(0, grid.ownedCount(1))
    }

    @Test
    fun `version changes only on real changes`() {
        val grid = Grid(40)
        val v0 = grid.version
        grid.setOwner(grid.index(20, 20), PlayerIds.NEUTRAL) // no-op
        assertEquals(v0, grid.version)
        grid.setOwner(grid.index(20, 20), 1)
        assertTrue(grid.version > v0)
    }

    @Test
    fun `owning the whole circle is 100 percent`() {
        val grid = Grid(40)
        for (i in 0 until grid.cellCount) grid.setOwner(i, 0)
        assertEquals(100f, grid.ownedPercent(0), 0.0001f)
        grid.clear()
        assertEquals(0f, grid.ownedPercent(0), 0f)
        assertEquals(PlayerIds.OUTSIDE, grid.ownerAt(0.5f, 0.5f))
    }

    @Test
    fun `headings turn the short way and stop exactly`() {
        assertEquals(-0.2f, Heading.delta(0.1f, -0.1f), 1e-5f)
        // Across the seam at 180 degrees.
        assertEquals(0.2f, Heading.delta(Heading.LEFT - 0.1f, -Heading.LEFT + 0.1f), 1e-5f)
        assertEquals(0.1f, Heading.turn(0f, 2f, maxStep = 0.1f), 1e-5f)
        assertEquals(0.05f, Heading.turn(0f, 0.05f, maxStep = 0.1f), 1e-5f)
        assertEquals(Heading.DOWN, Heading.of(0f, 3f), 1e-5f)
    }

    @Test
    fun `trails grow, shorten and know where they are not`() {
        val trail = Trail()
        assertFalse(trail.mayBeNear(0f, 0f, 1000f))
        for (k in 0 until 200) trail.add(10f + k * 0.5f, 20f)
        assertEquals(200, trail.size)
        assertEquals(59.5f, trail.x(99), 0f)
        assertTrue(trail.mayBeNear(50f, 21f, 2f))
        assertFalse(trail.mayBeNear(50f, 30f, 2f))
        trail.truncate(5)
        assertEquals(5, trail.size)
        trail.clear()
        trail.add(90f, 90f)
        assertFalse("a new trail forgets the old one", trail.mayBeNear(50f, 20f, 2f))
    }
}

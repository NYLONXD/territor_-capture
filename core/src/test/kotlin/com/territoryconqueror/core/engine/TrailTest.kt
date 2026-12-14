package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.territoryconqueror.core.model.SelfTrailRule
import com.territoryconqueror.testutil.Scenario
import com.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailTest {

    private fun scenario(rule: SelfTrailRule = SelfTrailRule.INVALIDATE_CAPTURE) = Scenario(selfTrailRule = rule).apply {
        park(AI_ONE, 19, 0)
        park(AI_TWO, 19, 19)
        own(HUMAN, 2, 4, 5, 8)
        place(HUMAN, 5, 6, Direction.RIGHT)
    }

    @Test
    fun `leaving territory starts a trail and records cells in order`() {
        val s = scenario()
        s.cells(3)
        val p = s.player(HUMAN)
        assertEquals(3, p.trailLength)
        assertEquals(listOf(s.grid.index(6, 6), s.grid.index(7, 6), s.grid.index(8, 6)), p.trail.take(3))
        assertEquals(s.grid.index(5, 6), p.trailAnchor)
        assertEquals(HUMAN, s.grid.trailAt(7, 6))
        assertTrue(s.events().any { it is GameEvent.TrailStarted && it.playerId == HUMAN })
        assertConsistent(s.world)
    }

    @Test
    fun `returning home closes the trail and captures the enclosed area`() {
        val s = scenario()
        s.cells(3)                                   // (8,6)
        s.steer[HUMAN].next = Direction.UP
        s.cells(2)                                   // (8,4)
        s.steer[HUMAN].next = Direction.LEFT
        s.cells(3)                                   // (5,4) = home
        val p = s.player(HUMAN)
        assertEquals(0, p.trailLength)
        assertEquals(HUMAN, s.grid.ownerAt(7, 5))    // enclosed pocket
        assertEquals(HUMAN, s.grid.ownerAt(8, 4))    // former trail
        assertEquals(NEUTRAL, s.grid.trailAt(8, 4))
        assertTrue(p.capturedCells >= 7)
        val events = s.events()
        assertTrue(events.any { it is GameEvent.TrailCompleted })
        assertTrue(events.any { it is GameEvent.TerritoryCaptured && it.enclosedCells == 2 })
        assertConsistent(s.world)
    }

    @Test
    fun `hitting your own trail invalidates the capture attempt`() {
        val s = scenario()
        s.cells(4)                                   // (9,6)
        s.steer[HUMAN].next = Direction.DOWN
        s.cells(1)                                   // (9,7)
        s.steer[HUMAN].next = Direction.LEFT
        s.cells(1)                                   // (8,7)
        s.steer[HUMAN].next = Direction.UP
        s.events()
        s.cells(1)                                   // (8,6) = own trail
        val p = s.player(HUMAN)
        assertTrue(p.alive)
        assertEquals("a fresh trail restarts where the player stands", 1, p.trailLength)
        assertEquals(s.grid.index(8, 6), p.trail[0])
        assertEquals(NEUTRAL, s.grid.trailAt(6, 6))
        assertEquals(NEUTRAL, s.grid.ownerAt(6, 6))  // nothing was captured
        assertTrue(s.events().any { it is GameEvent.TrailBroken })
        assertConsistent(s.world)
    }

    @Test
    fun `with the eliminate rule hitting your own trail is fatal`() {
        val s = scenario(SelfTrailRule.ELIMINATE)
        s.cells(4)
        s.steer[HUMAN].next = Direction.DOWN
        s.cells(1)
        s.steer[HUMAN].next = Direction.LEFT
        s.cells(1)
        s.steer[HUMAN].next = Direction.UP
        s.cells(1)
        assertFalse(s.player(HUMAN).alive)
        assertConsistent(s.world)
    }

    @Test
    fun `trail never contains duplicate cells`() {
        val s = scenario()
        s.cells(4)
        s.steer[HUMAN].next = Direction.DOWN
        s.cells(2)
        s.steer[HUMAN].next = Direction.LEFT
        s.cells(2)
        s.steer[HUMAN].next = Direction.UP
        s.cells(3)
        val p = s.player(HUMAN)
        val cells = p.trail.take(p.trailLength)
        assertEquals(cells.size, cells.toSet().size)
        assertConsistent(s.world)
    }
}

package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.testutil.Scenario
import com.territoryconqueror.testutil.TICKS_PER_CELL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MovementTest {

    private lateinit var s: Scenario

    @Before
    fun setUp() {
        s = Scenario()
        s.park(AI_ONE, 19, 0)
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 2, 2, 8, 8)
        s.place(HUMAN, 5, 5, Direction.RIGHT)
    }

    @Test
    fun `moves one cell every 8 ticks at 7_5 cells per second`() {
        s.steps(TICKS_PER_CELL - 1)
        assertEquals(5, s.player(HUMAN).x)
        s.steps(1)
        assertEquals(6, s.player(HUMAN).x)
        s.cells(1)
        assertEquals(7, s.player(HUMAN).x)
        assertEquals(5, s.player(HUMAN).y)
    }

    @Test
    fun `movement speed does not depend on rendering - only on ticks`() {
        s.steps(4)
        assertEquals(0.5f, s.player(HUMAN).progress, 1e-6f)
        assertEquals(5.5f, s.player(HUMAN).renderX, 1e-6f)
    }

    @Test
    fun `perpendicular turn near the cell centre is immediate`() {
        s.cells(1)                         // now exactly at the centre of (6,5)
        s.steer[HUMAN].next = Direction.DOWN
        s.steps(1)
        assertEquals(Direction.DOWN, s.player(HUMAN).direction)
        s.steps(TICKS_PER_CELL - 1)
        assertEquals(6, s.player(HUMAN).x)
        assertEquals(6, s.player(HUMAN).y)
    }

    @Test
    fun `turn requested mid-cell waits for the next centre`() {
        s.steps(4)                         // half way between cells
        s.steer[HUMAN].next = Direction.DOWN
        s.steps(1)
        assertEquals(Direction.RIGHT, s.player(HUMAN).direction)
        s.steps(TICKS_PER_CELL - 4)        // reach (6,5) and turn on the following tick
        assertEquals(Direction.DOWN, s.player(HUMAN).direction)
        assertEquals(6, s.player(HUMAN).x)
    }

    @Test
    fun `reversing is allowed at home and keeps the position continuous`() {
        s.steps(3)
        val before = s.player(HUMAN).renderX
        s.steer[HUMAN].next = Direction.LEFT
        s.steps(1)
        val p = s.player(HUMAN)
        assertEquals(Direction.LEFT, p.direction)
        // Moved one tick (0.125 cells) back towards the left from where it was.
        assertEquals(before - 0.125f, p.renderX, 1e-5f)
    }

    @Test
    fun `reversing is refused while a trail is exposed`() {
        s.place(HUMAN, 8, 5, Direction.RIGHT)
        s.cells(2)                         // now outside at (10,5) with a trail
        assertTrue(s.player(HUMAN).hasTrail)
        s.steer[HUMAN].next = Direction.LEFT
        s.steps(1)
        assertEquals(Direction.RIGHT, s.player(HUMAN).direction)
    }

    @Test
    fun `player stops at the board edge and never leaves the board`() {
        s.place(HUMAN, 17, 10, Direction.RIGHT)
        s.cells(10)
        val p = s.player(HUMAN)
        assertEquals(19, p.x)
        assertFalse(p.isMoving)
        s.steer[HUMAN].next = Direction.UP
        s.cells(1)
        assertTrue(p.isMoving)
        assertEquals(9, p.y)
    }

    @Test
    fun `turning into the wall is ignored`() {
        s.place(HUMAN, 10, 0, Direction.RIGHT)
        s.steer[HUMAN].next = Direction.UP
        s.steps(1)
        assertEquals(Direction.RIGHT, s.player(HUMAN).direction)
    }

    @Test
    fun `human turns emit a turn event`() {
        s.events()
        s.steer[HUMAN].next = Direction.UP
        s.steps(1)
        assertTrue(s.events().any { it is GameEvent.TurnTaken })
    }

    @Test
    fun `interpolation endpoints bracket the current tick`() {
        s.steps(3)
        val p = s.player(HUMAN)
        assertEquals(5.25f, p.prevRenderX, 1e-6f)
        assertEquals(5.375f, p.renderX, 1e-6f)
    }
}

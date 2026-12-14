package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.EliminationReason
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.territoryconqueror.core.model.PlayerIds.NONE
import com.territoryconqueror.testutil.Scenario
import com.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionTest {

    @Test
    fun `crossing an opponent trail eliminates the opponent`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 4, 2, 6)
        s.place(HUMAN, 3, 5, Direction.RIGHT)
        s.own(AI_ONE, 4, 0, 6, 1)
        s.trail(AI_ONE, 5 to 2, 5 to 3, 5 to 4, 5 to 5, 5 to 6, 5 to 7)
        s.place(AI_ONE, 5, 7, Direction.DOWN)
        s.freeze(AI_ONE)

        s.cells(2)                                  // human enters (5,5)

        val ai = s.player(AI_ONE)
        assertFalse(ai.alive)
        assertEquals(HUMAN, ai.eliminatedBy)
        assertEquals(1, s.player(HUMAN).eliminations)
        assertEquals(NONE, s.grid.trailAt(5, 3))
        assertEquals("territory released", NEUTRAL, s.grid.ownerAt(5, 0))
        val event = s.events().filterIsInstance<GameEvent.PlayerEliminated>().single()
        assertEquals(EliminationReason.TRAIL_CUT, event.reason)
        assertConsistent(s.world)
    }

    @Test
    fun `an opponent touching the human trail eliminates the human`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 0, 2, 2)
        s.trail(HUMAN, 3 to 1, 4 to 1, 5 to 1, 6 to 1)
        s.place(HUMAN, 6, 1, Direction.RIGHT)
        s.freeze(HUMAN)
        s.own(AI_ONE, 4, 6, 6, 8)
        s.place(AI_ONE, 5, 3, Direction.UP)

        s.cells(2)                                  // AI enters (5,1)

        assertFalse(s.player(HUMAN).alive)
        assertTrue(s.player(AI_ONE).alive)
        assertConsistent(s.world)
    }

    @Test
    fun `mutual trail cuts in the same tick eliminate both players`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 5, 0)
        s.trail(HUMAN, 5 to 1, 5 to 2, 5 to 3)
        s.place(HUMAN, 5, 3, Direction.DOWN)
        s.own(AI_ONE, 7, 4)
        s.trail(AI_ONE, 6 to 4, 5 to 4, 4 to 4, 4 to 3, 4 to 2)
        s.place(AI_ONE, 4, 2, Direction.RIGHT)

        s.cells(1)  // human enters (5,4) = AI trail, AI enters (5,2) = human trail, same tick

        assertFalse(s.player(HUMAN).alive)
        assertFalse(s.player(AI_ONE).alive)
        assertConsistent(s.world)
    }

    @Test
    fun `head-on in a neutral cell eliminates both`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 5)
        s.place(HUMAN, 4, 5, Direction.RIGHT)
        s.own(AI_ONE, 19, 5)
        s.place(AI_ONE, 6, 5, Direction.LEFT)

        s.cells(1)

        assertFalse(s.player(HUMAN).alive)
        assertFalse(s.player(AI_ONE).alive)
        val reasons = s.events().filterIsInstance<GameEvent.PlayerEliminated>().map { it.reason }
        assertTrue(reasons.all { it == EliminationReason.HEAD_ON })
    }

    @Test
    fun `head-on inside your own territory protects you`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 3, 4, 6, 6)
        s.place(HUMAN, 4, 5, Direction.RIGHT)
        s.own(AI_ONE, 15, 5)
        s.place(AI_ONE, 6, 5, Direction.LEFT)

        s.cells(1)  // both enter (5,5), which belongs to the human

        assertTrue(s.player(HUMAN).alive)
        assertFalse(s.player(AI_ONE).alive)
    }

    @Test
    fun `fast movement cannot tunnel through a trail`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 5)
        s.place(HUMAN, 0, 5, Direction.RIGHT)
        s.player(HUMAN).speed = 55f               // 0.92 cells per tick
        s.own(AI_ONE, 10, 0)
        s.trail(AI_ONE, 10 to 1, 10 to 2, 10 to 3, 10 to 4, 10 to 5, 10 to 6)
        s.place(AI_ONE, 10, 6, Direction.DOWN)
        s.freeze(AI_ONE)

        s.steps(14)

        assertFalse(s.player(AI_ONE).alive)
    }

    @Test
    fun `eliminated players stop moving and keep no trail`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 4, 2, 6)
        s.place(HUMAN, 3, 5, Direction.RIGHT)
        s.own(AI_ONE, 4, 0, 6, 1)
        s.trail(AI_ONE, 5 to 2, 5 to 3, 5 to 4, 5 to 5)
        s.place(AI_ONE, 5, 5, Direction.DOWN)
        s.player(AI_ONE).speed = 1f

        s.cells(2)
        val ai = s.player(AI_ONE)
        assertFalse(ai.alive)
        val x = ai.x
        val y = ai.y
        s.cells(5)
        assertEquals(x, ai.x)
        assertEquals(y, ai.y)
        assertEquals(0, ai.trailLength)
    }

    @Test
    fun `capturing an opponent trail eliminates that opponent`() {
        val s = Scenario(width = 24, height = 24)
        s.park(AI_TWO, 23, 23)
        s.own(AI_ONE, 20, 0, 23, 2)
        s.trail(AI_ONE, 4 to 3)                    // stranded inside the human's future pocket
        s.place(AI_ONE, 4, 3, Direction.LEFT)
        s.freeze(AI_ONE)
        s.own(HUMAN, 1, 1, 7, 1)
        s.trail(HUMAN, 7 to 2, 7 to 3, 7 to 4, 7 to 5, 6 to 5, 5 to 5, 4 to 5, 3 to 5, 2 to 5, 1 to 5, 1 to 4, 1 to 3)
        s.place(HUMAN, 1, 3, Direction.UP)

        s.cells(1)  // (1,2)
        s.cells(1)  // (1,1) = home, closes the loop

        assertFalse(s.player(AI_ONE).alive)
        assertEquals(HUMAN, s.player(AI_ONE).eliminatedBy)
        val reason = s.events().filterIsInstance<GameEvent.PlayerEliminated>().single().reason
        assertEquals(EliminationReason.ENCLOSED, reason)
        assertConsistent(s.world)
    }
}

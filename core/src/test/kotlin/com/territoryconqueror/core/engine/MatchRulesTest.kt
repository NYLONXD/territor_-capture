package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.EndReason
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.MatchOutcome
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.testutil.Scenario
import com.territoryconqueror.testutil.ScriptedSteering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchRulesTest {

    @Test
    fun `default spawn gives every player a separate territory`() {
        val world = World(GameConfig(), Array(PlayerIds.COUNT) { ScriptedSteering() })
        for (id in 0 until PlayerIds.COUNT) {
            assertEquals(45, world.grid.ownedCount(id))   // 7x7 minus four corners
            val p = world.players[id]
            assertEquals(id, world.grid.ownerAt(p.x, p.y))
        }
    }

    @Test
    fun `countdown runs before play starts`() {
        val config = GameConfig(countdownSeconds = 3)
        val world = World(config, Array(PlayerIds.COUNT) { ScriptedSteering() })
        val startX = world.players[HUMAN].x
        repeat(3 * 60 - 1) { world.step() }
        assertEquals(MatchPhase.COUNTDOWN, world.phase)
        assertEquals(startX, world.players[HUMAN].x)
        world.step()
        assertEquals(MatchPhase.PLAYING, world.phase)
        val events = mutableListOf<GameEvent>().also { world.drainEventsTo(it) }
        assertEquals(listOf(3, 2, 1), events.filterIsInstance<GameEvent.CountdownTick>().map { it.secondsLeft })
        assertTrue(events.last() is GameEvent.MatchStarted)
    }

    @Test
    fun `timer ends the match and the largest territory wins`() {
        val s = Scenario(durationSeconds = 2)
        s.park(AI_ONE, 19, 0)
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 0, 4, 4)
        s.place(HUMAN, 2, 2, Direction.RIGHT)
        s.freeze(HUMAN)

        s.steps(2 * 60)

        assertEquals(MatchPhase.FINISHED, s.world.phase)
        assertNotNull(s.world.result)
        val result = s.world.result!!
        assertEquals(EndReason.TIME_UP, result.reason)
        assertEquals(MatchOutcome.VICTORY, result.outcome)
        assertEquals(25, result.human.cells)
        assertEquals(6.25f, result.human.percent, 0.001f)
    }

    @Test
    fun `equal territory at the end is a draw`() {
        val s = Scenario(durationSeconds = 1)
        s.park(AI_ONE, 19, 0)
        s.park(AI_TWO, 19, 19)
        s.park(HUMAN, 0, 0)
        s.steps(60)
        assertEquals(MatchOutcome.DRAW, s.world.result!!.outcome)
    }

    @Test
    fun `human elimination is a defeat`() {
        val s = Scenario()
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 5)
        s.place(HUMAN, 4, 5, Direction.RIGHT)
        s.own(AI_ONE, 19, 5)
        s.place(AI_ONE, 6, 5, Direction.LEFT)
        s.cells(1)
        val result = s.world.result!!
        assertEquals(MatchOutcome.DEFEAT, result.outcome)
        assertEquals(EndReason.HUMAN_ELIMINATED, result.reason)
    }

    @Test
    fun `eliminating both opponents is an early victory`() {
        val s = Scenario(earlyVictory = true)
        s.own(HUMAN, 0, 4, 2, 6)
        s.place(HUMAN, 3, 5, Direction.RIGHT)
        s.own(AI_ONE, 4, 0)
        s.trail(AI_ONE, 5 to 3, 5 to 4, 5 to 5)
        s.place(AI_ONE, 5, 3, Direction.UP)
        s.freeze(AI_ONE)
        s.own(AI_TWO, 9, 0)
        s.trail(AI_TWO, 9 to 4, 9 to 5, 9 to 6)
        s.place(AI_TWO, 9, 6, Direction.DOWN)
        s.freeze(AI_TWO)

        s.cells(6)

        val result = s.world.result!!
        assertEquals(EndReason.ALL_OPPONENTS_ELIMINATED, result.reason)
        assertEquals(MatchOutcome.VICTORY, result.outcome)
        assertEquals(2, result.human.eliminations)
    }

    @Test
    fun `a finished match no longer moves anyone`() {
        val s = Scenario(durationSeconds = 1)
        s.park(AI_ONE, 19, 0)
        s.park(AI_TWO, 19, 19)
        s.own(HUMAN, 0, 0, 3, 3)
        s.place(HUMAN, 1, 1, Direction.RIGHT)
        s.steps(60)
        val x = s.player(HUMAN).x
        s.steps(60)
        assertEquals(x, s.player(HUMAN).x)
        assertEquals(MatchPhase.FINISHED, s.world.phase)
    }
}

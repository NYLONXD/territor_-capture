package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.testutil.Scenario
import com.genoma.territoryconqueror.testutil.ScriptedSteering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchRulesTest {

    private fun assertEquals(message: String, expected: Int, actual: Int, tolerance: Int) =
        assertTrue("$message: expected about $expected, was $actual", actual in expected - tolerance..expected + tolerance)

    @Test
    fun `default spawn gives every player a separate territory`() {
        val world = World(GameConfig(), Array(PlayerIds.COUNT) { ScriptedSteering() })
        for (id in 0 until PlayerIds.COUNT) {
            assertEquals("a disc of radius 12", 452, world.grid.ownedCount(id), 12)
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
        assertEquals(startX, world.players[HUMAN].x, 0f)
        world.step()
        assertEquals(MatchPhase.PLAYING, world.phase)
        val events = mutableListOf<GameEvent>().also { world.drainEventsTo(it) }
        assertEquals(listOf(3, 2, 1), events.filterIsInstance<GameEvent.CountdownTick>().map { it.secondsLeft })
        assertTrue(events.last() is GameEvent.MatchStarted)
    }

    @Test
    fun `timer ends the match and the largest territory wins`() {
        val s = Scenario(durationSeconds = 2)
        s.park(AI_ONE, 80, 40)
        s.park(AI_TWO, 80, 60)
        s.own(HUMAN, 30, 40, 49, 59)
        s.place(HUMAN, 40f, 50f, Heading.RIGHT)
        s.freeze(HUMAN)

        s.steps(2 * 60)

        assertEquals(MatchPhase.FINISHED, s.world.phase)
        assertNotNull(s.world.result)
        val result = s.world.result!!
        assertEquals(EndReason.TIME_UP, result.reason)
        assertEquals(MatchOutcome.VICTORY, result.outcome)
        assertEquals(400, result.human.cells)
        assertEquals(s.grid.percentOf(400), result.human.percent, 0.001f)
        assertEquals("a share of the circle, not of the square", 5.09f, result.human.percent, 0.05f)
    }

    @Test
    fun `equal territory at the end is a draw`() {
        val s = Scenario(durationSeconds = 1)
        s.park(AI_ONE, 80, 40)
        s.park(AI_TWO, 80, 60)
        s.park(HUMAN, 20, 50)
        s.steps(60)
        assertEquals(MatchOutcome.DRAW, s.world.result!!.outcome)
    }

    @Test
    fun `human elimination is a defeat`() {
        val s = Scenario()
        s.park(AI_TWO, 80, 60)
        s.own(HUMAN, 10, 45, 20, 55)
        s.place(HUMAN, 45f, 50f, Heading.RIGHT)
        s.own(AI_ONE, 80, 40, 90, 50)
        s.place(AI_ONE, 55f, 50f, Heading.LEFT)
        s.cells(5)
        val result = s.world.result!!
        assertEquals(MatchOutcome.DEFEAT, result.outcome)
        assertEquals(EndReason.HUMAN_ELIMINATED, result.reason)
    }

    @Test
    fun `eliminating both opponents is an early victory`() {
        val s = Scenario(earlyVictory = true)
        s.own(HUMAN, 20, 45, 30, 55)
        s.place(HUMAN, 30f, 50f, Heading.RIGHT)
        s.park(AI_ONE, 40, 20)
        s.trail(AI_ONE, 40f to 24f, 40f to 70f)
        s.park(AI_TWO, 55, 20)
        s.trail(AI_TWO, 55f to 24f, 55f to 70f)

        s.cells(30)

        val result = s.world.result!!
        assertEquals(EndReason.ALL_OPPONENTS_ELIMINATED, result.reason)
        assertEquals(MatchOutcome.VICTORY, result.outcome)
        assertEquals(2, result.human.eliminations)
    }

    @Test
    fun `a finished match no longer moves anyone`() {
        val s = Scenario(durationSeconds = 1)
        s.park(AI_ONE, 80, 40)
        s.park(AI_TWO, 80, 60)
        s.own(HUMAN, 20, 40, 60, 60)
        s.place(HUMAN, 25f, 50f, Heading.RIGHT)
        s.steps(60)
        val x = s.player(HUMAN).x
        s.steps(60)
        assertEquals(x, s.player(HUMAN).x, 0f)
        assertEquals(MatchPhase.FINISHED, s.world.phase)
    }
}

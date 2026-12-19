package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.testutil.ScriptedSteering
import com.genoma.territoryconqueror.testutil.Scenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Online-room rules: 2-4 players, several humans, last player standing. */
class RoomRulesTest {

    @Test
    fun `default spawn works for two and four players`() {
        for (count in listOf(2, 4)) {
            val config = GameConfig(playerCount = count, humanCount = count, rules = MatchRules.ROOM)
            val world = World(config, Array(count) { ScriptedSteering() })
            for (p in world.players) {
                assertEquals("player ${p.id} of $count has a whole disc", 452f, world.grid.ownedCount(p.id).toFloat(), 12f)
                assertEquals(p.id, world.grid.ownerAt(p.x, p.y))
                assertTrue(p.isHuman)
            }
            val a = world.players[0]
            val b = world.players[1]
            assertEquals("0 and 1 start opposite each other", 2 * world.grid.center, a.x + b.x, 0.01f)
            assertEquals(2 * world.grid.center, a.y + b.y, 0.01f)
        }
    }

    @Test
    fun `humans and bots get their own speeds`() {
        val config = GameConfig(playerCount = 4, humanCount = 2, rules = MatchRules.ROOM)
        val world = World(config, Array(4) { ScriptedSteering() })
        assertEquals(listOf(true, true, false, false), world.players.map { it.isHuman })
        assertEquals(config.humanSpeed, world.players[1].speed, 0f)
        assertEquals(config.aiSpeed, world.players[3].speed, 0f)
    }

    /** Player [victim] gets a trail across the path of player 0, who reaches it after ten cells. */
    private fun cutScenario(players: Int, humans: Int, victim: Int): Scenario {
        val s = Scenario(players = players, humans = humans, rules = MatchRules.ROOM)
        s.own(0, 20, 45, 30, 55)
        s.place(0, 30f, 50f, Heading.RIGHT)
        for (id in 1 until players) s.park(id, 75, 20 + id * 15)
        s.trail(victim, 42f to 30f, 42f to 70f)
        return s
    }

    @Test
    fun `last player standing wins the room`() {
        val s = cutScenario(players = 2, humans = 2, victim = 1)
        s.cells(12)

        val result = s.world.result!!
        assertEquals(EndReason.LAST_STANDING, result.reason)
        assertEquals(listOf(0), result.winners)
        assertEquals(MatchOutcome.VICTORY, result.outcomeFor(0))
        assertEquals(MatchOutcome.DEFEAT, result.outcomeFor(1))
        assertEquals(0, result.ranked().first().playerId)
    }

    @Test
    fun `a room continues while two players remain`() {
        val s = cutScenario(players = 3, humans = 2, victim = 1)
        s.cells(12)

        assertFalse(s.player(1).alive)
        assertEquals(MatchPhase.PLAYING, s.world.phase)
    }

    @Test
    fun `the room ends when every human is out`() {
        // Player 0 is the only human; a bot (player 1) runs into the human's trail.
        val s = Scenario(players = 3, humans = 1, rules = MatchRules.ROOM)
        s.own(1, 20, 45, 30, 55)
        s.place(1, 30f, 50f, Heading.RIGHT)
        s.park(0, 75, 35)
        s.park(2, 75, 65)
        s.trail(0, 42f to 30f, 42f to 70f)

        s.cells(12)

        val result = s.world.result!!
        assertEquals(EndReason.ALL_HUMANS_ELIMINATED, result.reason)
        assertEquals(MatchOutcome.DEFEAT, result.outcomeFor(0))
        assertFalse(0 in result.winners)
    }

    @Test
    fun `equal territory at the bell is a draw for both`() {
        val s = Scenario(players = 2, humans = 2, rules = MatchRules.ROOM, durationSeconds = 1)
        s.park(0, 30, 50)
        s.park(1, 70, 50)

        s.steps(60)

        val result = s.world.result!!
        assertEquals(EndReason.TIME_UP, result.reason)
        assertEquals(listOf(0, 1), result.winners)
        assertEquals(MatchOutcome.DRAW, result.outcomeFor(0))
        assertEquals(MatchOutcome.DRAW, result.outcomeFor(1))
    }

    @Test
    fun `a head-on that takes out the last two players is a draw`() {
        val s = Scenario(players = 2, humans = 2, rules = MatchRules.ROOM)
        s.own(0, 15, 47, 21, 53)
        s.place(0, 40f, 50f, Heading.RIGHT)
        s.own(1, 79, 47, 85, 53)
        s.place(1, 60f, 50f, Heading.LEFT)

        s.cells(10)    // they meet in the middle

        val result = s.world.result!!
        assertEquals(EndReason.LAST_STANDING, result.reason)
        assertTrue(s.world.players.none { it.alive })
        assertEquals(listOf(0, 1), result.winners)
        assertEquals(MatchOutcome.DRAW, result.outcomeFor(0))
    }
}

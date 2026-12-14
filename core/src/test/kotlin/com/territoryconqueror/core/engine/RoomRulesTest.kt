package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.EndReason
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.MatchOutcome
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.core.model.MatchRules
import com.territoryconqueror.testutil.ScriptedSteering
import com.territoryconqueror.testutil.Scenario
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
            val homes = HashSet<Int>()
            for (p in world.players) {
                assertEquals("player ${p.id} of $count", 45, world.grid.ownedCount(p.id))
                assertEquals(p.id, world.grid.ownerAt(p.x, p.y))
                assertTrue(p.isHuman)
                homes += world.grid.index(p.x, p.y)
            }
            assertEquals(count, homes.size)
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

    /** Player [victim] gets a lone trail cell at (5, 5) that player 0 runs into after three cells. */
    private fun cutScenario(players: Int, humans: Int, victim: Int): Scenario {
        val s = Scenario(players = players, humans = humans, rules = MatchRules.ROOM)
        s.own(0, 2, 5)
        s.place(0, 2, 5, Direction.RIGHT)
        for (id in 1 until players) s.park(id, 18, id * 4)
        s.trail(victim, 5 to 5)
        return s
    }

    @Test
    fun `last player standing wins the room`() {
        val s = cutScenario(players = 2, humans = 2, victim = 1)
        s.cells(3)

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
        s.cells(3)

        assertFalse(s.player(1).alive)
        assertEquals(MatchPhase.PLAYING, s.world.phase)
    }

    @Test
    fun `the room ends when every human is out`() {
        // Player 0 is the only human; a bot (player 1) runs into the human's trail.
        val s = Scenario(players = 3, humans = 1, rules = MatchRules.ROOM)
        s.own(1, 2, 5)
        s.place(1, 2, 5, Direction.RIGHT)
        s.park(0, 18, 2)
        s.park(2, 18, 18)
        s.trail(0, 5 to 5)

        s.cells(3)

        val result = s.world.result!!
        assertEquals(EndReason.ALL_HUMANS_ELIMINATED, result.reason)
        assertEquals(MatchOutcome.DEFEAT, result.outcomeFor(0))
        assertFalse(0 in result.winners)
    }

    @Test
    fun `equal territory at the bell is a draw for both`() {
        val s = Scenario(players = 2, humans = 2, rules = MatchRules.ROOM, durationSeconds = 1)
        s.own(0, 0, 0, 2, 2)
        s.place(0, 1, 1, Direction.UP)
        s.freeze(0)
        s.own(1, 10, 10, 12, 12)
        s.place(1, 11, 11, Direction.UP)
        s.freeze(1)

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
        s.own(0, 2, 5)
        s.place(0, 2, 5, Direction.RIGHT)
        s.own(1, 8, 5)
        s.place(1, 8, 5, Direction.LEFT)

        s.cells(3)    // both reach (5, 5) on the same tick

        val result = s.world.result!!
        assertEquals(EndReason.LAST_STANDING, result.reason)
        assertTrue(s.world.players.none { it.alive })
        assertEquals(listOf(0, 1), result.winners)
        assertEquals(MatchOutcome.DRAW, result.outcomeFor(0))
    }
}

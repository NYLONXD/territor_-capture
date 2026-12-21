package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.EliminationReason
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.genoma.territoryconqueror.testutil.Scenario
import com.genoma.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionTest {

    private fun Scenario.eliminations() = events().filterIsInstance<GameEvent.PlayerEliminated>()

    @Test
    fun `crossing an opponent trail eliminates the opponent and takes all their land`() {
        val s = Scenario()
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 20, 45, 30, 55)
        s.place(HUMAN, 30f, 50f, Heading.RIGHT)
        s.park(AI_ONE, 40, 20)
        s.trail(AI_ONE, 40f to 24f, 40f to 70f)
        s.place(AI_ONE, 40f, 70f, Heading.DOWN)
        val home = s.grid.ownedCount(HUMAN)
        val theirs = s.grid.ownedCount(AI_ONE)

        s.cells(12)

        assertFalse(s.player(AI_ONE).alive)
        assertTrue(s.player(HUMAN).alive)
        val e = s.eliminations().single()
        assertEquals(EliminationReason.TRAIL_CUT, e.reason)
        assertEquals(HUMAN, e.byPlayerId)
        assertEquals(1, s.player(HUMAN).eliminations)
        assertEquals(0, s.grid.ownedCount(AI_ONE))
        assertEquals(HUMAN, s.grid.ownerAt(40.5f, 20.5f))
        assertEquals(home + theirs, s.grid.ownedCount(HUMAN))
        assertEquals("the land taken counts as captured", theirs, s.player(HUMAN).capturedCells)
        assertEquals("their result keeps what they had", theirs, s.player(AI_ONE).cellsAtElimination)
        assertConsistent(s.world)
    }

    @Test
    fun `passing by a trail without touching it is harmless`() {
        val s = Scenario()
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 20, 45, 30, 55)
        s.place(HUMAN, 30f, 50f, Heading.RIGHT)
        s.park(AI_ONE, 45, 30)
        s.trail(AI_ONE, 45f to 34f, 45f to 43f) // ends seven cells above the human's path
        s.cells(25)
        assertTrue(s.player(AI_ONE).alive)
    }

    @Test
    fun `mutual trail cuts in the same tick eliminate both players`() {
        val s = Scenario()
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 10, 45, 20, 55)
        s.own(AI_ONE, 45, 10, 55, 20)
        // Two trails crossing each player's path at the same distance ahead.
        s.trail(HUMAN, 20f to 50f, 40f to 60f, 50f to 60f, 50f to 45f, 30f to 40f)
        s.place(HUMAN, 30f, 40f, Heading.RIGHT)
        s.trail(AI_ONE, 50f to 20f, 40f to 20f, 40f to 45f, 45f to 50f, 60f to 50f)
        s.place(AI_ONE, 60f, 50f, Heading.LEFT)
        s.cells(12)
        val out = s.eliminations().map { it.playerId }.sorted()
        assertEquals(listOf(HUMAN, AI_ONE), out)
        // Each took the other out, but neither is left to take the land: it is free.
        assertEquals(0, s.grid.ownedCount(HUMAN))
        assertEquals(0, s.grid.ownedCount(AI_ONE))
        assertEquals(NEUTRAL, s.grid.ownerAt(15f, 50f))
        assertConsistent(s.world)
    }

    @Test
    fun `head-on on open ground eliminates both`() {
        val s = Scenario()
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 10, 45, 20, 55)
        s.own(AI_ONE, 80, 45, 90, 55)
        s.place(HUMAN, 40f, 50f, Heading.RIGHT)
        s.place(AI_ONE, 60f, 50f, Heading.LEFT)
        s.cells(10)
        val e = s.eliminations()
        assertEquals(listOf(HUMAN, AI_ONE), e.map { it.playerId }.sorted())
        assertTrue(e.all { it.reason == EliminationReason.HEAD_ON })
        assertEquals(NEUTRAL, s.grid.ownerAt(15f, 50f))
        assertEquals(NEUTRAL, s.grid.ownerAt(85f, 50f))
        assertConsistent(s.world)
    }

    @Test
    fun `head-on inside your own territory protects you`() {
        val s = Scenario()
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 30, 40, 55, 60)
        s.own(AI_ONE, 80, 45, 90, 55)
        s.place(HUMAN, 40f, 50f, Heading.RIGHT)
        s.place(AI_ONE, 60f, 50f, Heading.LEFT)
        s.cells(10)
        assertTrue(s.player(HUMAN).alive)
        assertFalse(s.player(AI_ONE).alive)
        assertEquals("the survivor takes the land", HUMAN, s.grid.ownerAt(85f, 50f))
        assertConsistent(s.world)
    }

    @Test
    fun `nobody is fast enough to jump over a trail`() {
        val s = Scenario()
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 20, 45, 30, 55)
        s.place(HUMAN, 30f, 50f, 0.2f)
        s.player(HUMAN).speed = 59f // almost a cell per tick, the engine's limit
        s.park(AI_ONE, 45, 20)
        s.trail(AI_ONE, 45f to 24f, 45f to 80f)
        s.steps(25)
        assertFalse(s.player(AI_ONE).alive)
    }

    @Test
    fun `enclosing an opponent trail eliminates that opponent`() {
        val s = Scenario()
        s.park(AI_TWO, 80, 50)
        s.own(HUMAN, 30, 60, 60, 70)
        s.park(AI_ONE, 15, 50)
        s.trail(AI_ONE, 44f to 50f, 47f to 50f) // a stray piece of trail, frozen in the middle
        s.trail(HUMAN, 35f to 60f, 35f to 35f, 55f to 35f, 55f to 55f)
        s.place(HUMAN, 55f, 55f, Heading.DOWN)

        s.cells(8)

        val e = s.eliminations().single()
        assertEquals(AI_ONE, e.playerId)
        assertEquals(EliminationReason.ENCLOSED, e.reason)
        assertEquals("their home far away comes along", HUMAN, s.grid.ownerAt(15.5f, 50.5f))
        assertEquals(0, s.grid.ownedCount(AI_ONE))
        assertConsistent(s.world)
    }

    @Test
    fun `eliminated players stop moving and keep no trail`() {
        val s = Scenario(players = 3, rules = MatchRules.ROOM, humans = 2)
        s.park(AI_TWO, 75, 75)
        s.own(HUMAN, 20, 45, 30, 55)
        s.place(HUMAN, 30f, 50f, Heading.RIGHT)
        s.own(AI_ONE, 35, 15, 45, 22)
        s.trail(AI_ONE, 40f to 22f, 40f to 60f)
        s.place(AI_ONE, 40f, 60f, Heading.DOWN)
        s.cells(12)
        val x = s.player(AI_ONE).x
        val y = s.player(AI_ONE).y
        s.cells(5)
        assertFalse(s.player(AI_ONE).alive)
        assertEquals(x, s.player(AI_ONE).x, 0f)
        assertEquals(y, s.player(AI_ONE).y, 0f)
        assertEquals(0, s.player(AI_ONE).trail.size)
    }
}

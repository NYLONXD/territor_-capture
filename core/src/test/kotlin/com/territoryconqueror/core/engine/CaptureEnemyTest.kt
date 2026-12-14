package com.territoryconqueror.core.engine

import com.territoryconqueror.core.ai.AiController
import com.territoryconqueror.core.ai.AiProfile
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.EliminationReason
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.MatchRules
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.territoryconqueror.testutil.Scenario
import com.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The optional rule: closing a loop also takes rival territory. */
class CaptureEnemyTest {

    private fun Grid.own(id: Int, x0: Int, y0: Int, x1: Int = x0, y1: Int = y0) {
        for (y in y0..y1) for (x in x0..x1) setOwner(index(x, y), id, 0)
    }

    private fun Grid.trailOf(id: Int, vararg cells: Pair<Int, Int>): IntArray {
        val out = IntArray(cells.size)
        cells.forEachIndexed { k, (x, y) ->
            out[k] = index(x, y)
            setTrail(out[k], id)
        }
        return out
    }

    /** The loop around (3..5, 3..4) used by several tests. */
    private val loop = arrayOf(2 to 3, 2 to 4, 2 to 5, 3 to 5, 4 to 5, 5 to 5, 6 to 5, 6 to 4, 6 to 3)

    @Test
    fun `enclosed rival territory is captured`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 2, 2, 6, 2)
        grid.own(AI_ONE, 4, 4)            // rival cell inside the loop
        grid.own(AI_ONE, 9, 9)            // and one far away
        val trail = grid.trailOf(HUMAN, *loop)

        val result = CaptureEngine(grid, captureEnemyTerritory = true)
            .closeTrail(HUMAN, trail, trail.size, grid.index(6, 2), 0)

        assertEquals(6, result.enclosedCells)
        assertEquals(1, result.stolenCells)
        assertEquals(HUMAN, grid.ownerAt(4, 4))
        assertEquals(AI_ONE, grid.ownerAt(9, 9))   // outside: the largest region is untouched
        assertEquals(1, grid.ownedCount(AI_ONE))
    }

    @Test
    fun `classic rule still preserves the same region`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 2, 2, 6, 2)
        grid.own(AI_ONE, 4, 4)
        grid.own(AI_ONE, 9, 9)
        val trail = grid.trailOf(HUMAN, *loop)

        val result = CaptureEngine(grid, captureEnemyTerritory = false)
            .closeTrail(HUMAN, trail, trail.size, grid.index(6, 2), 0)

        assertEquals(0, result.enclosedCells)
        assertEquals(AI_ONE, grid.ownerAt(4, 4))
    }

    @Test
    fun `the open board is preserved even with no rival on it`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 2, 2, 6, 2)
        val trail = grid.trailOf(HUMAN, *loop)

        val result = CaptureEngine(grid, captureEnemyTerritory = true)
            .closeTrail(HUMAN, trail, trail.size, grid.index(6, 2), 0)

        assertEquals(1, result.regionsCaptured)
        assertEquals(1, result.regionsPreserved)
        assertEquals(6, result.enclosedCells)
        assertEquals(NEUTRAL, grid.ownerAt(9, 9))
    }

    @Test
    fun `two equally large regions are both preserved`() {
        // Home rows at the top and bottom; a vertical trail down the middle splits the board 32 / 32.
        val grid = Grid(9, 10)
        grid.own(HUMAN, 0, 0, 8, 0)
        grid.own(HUMAN, 0, 9, 8, 9)
        val trail = grid.trailOf(HUMAN, *Array(8) { 4 to it + 1 })

        val result = CaptureEngine(grid, captureEnemyTerritory = true)
            .closeTrail(HUMAN, trail, trail.size, grid.index(4, 9), 0)

        assertEquals(0, result.regionsCaptured)
        assertEquals(2, result.regionsPreserved)
        assertEquals(NEUTRAL, grid.ownerAt(1, 5))
        assertEquals(NEUTRAL, grid.ownerAt(7, 5))
    }

    @Test
    fun `rival trail inside a captured region is swallowed`() {
        val grid = Grid(10, 10)
        grid.own(HUMAN, 2, 2, 6, 2)
        grid.trailOf(AI_ONE, 4, 4)
        val trail = grid.trailOf(HUMAN, *loop)

        val result = CaptureEngine(grid, captureEnemyTerritory = true)
            .closeTrail(HUMAN, trail, trail.size, grid.index(6, 2), 0)

        assertTrue(result.swallowedTrail[AI_ONE])
    }

    private fun Grid.trailOf(id: Int, x: Int, y: Int) = trailOf(id, x to y)

    @Test
    fun `a rival who loses all territory is eliminated`() {
        val s = Scenario(captureEnemy = true)
        s.own(HUMAN, 2, 2, 6, 2)
        s.park(AI_ONE, 4, 4)                       // standing on its only cell, inside the loop
        s.park(AI_TWO, 19, 19)
        s.trail(HUMAN, *loop.sliceArray(0 until loop.size - 1))
        s.place(HUMAN, 6, 4, Direction.UP)         // last trail cell; two cells from home

        s.cells(2)

        assertFalse(s.player(AI_ONE).alive)
        val elimination = s.events().filterIsInstance<GameEvent.PlayerEliminated>().single()
        assertEquals(AI_ONE, elimination.playerId)
        assertEquals(HUMAN, elimination.byPlayerId)
        assertEquals(EliminationReason.LOST_TERRITORY, elimination.reason)
        assertEquals(1, s.player(HUMAN).eliminations)
        assertTrue(s.player(AI_TWO).alive)
        assertConsistent(s.world)
    }

    @Test
    fun `four bots with enemy capture keep every invariant for a whole match`() {
        for (seed in 1L..4L) {
            val config = GameConfig(
                seed = seed, countdownSeconds = 0, matchDurationSeconds = 90,
                playerCount = 4, humanCount = 0, rules = MatchRules.ROOM, captureEnemyTerritory = true,
            )
            val world = World(config, Array(4) { AiController(it, AiProfile.MEDIUM, seed * 13 + it) })
            var stolen = false
            val events = ArrayList<GameEvent>()
            while (world.result == null) {
                val before = IntArray(4) { world.grid.ownedCount(it) }
                world.step()
                world.drainEventsTo(events)
                for (e in events) {
                    if (e is GameEvent.TerritoryCaptured) {
                        // A capture that shrank a living rival means land was stolen.
                        for (id in 0 until 4) {
                            if (id != e.playerId && world.players[id].alive && world.grid.ownedCount(id) < before[id]) stolen = true
                        }
                    }
                }
                events.clear()
                if (world.tick % 30 == 0) assertConsistent(world)
            }
            assertConsistent(world)
            assertTrue("seed $seed: bots stole land at least once", stolen)
        }
    }
}

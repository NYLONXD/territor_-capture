package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.ai.AiController
import com.genoma.territoryconqueror.core.ai.AiProfile
import com.genoma.territoryconqueror.core.model.EliminationReason
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.genoma.territoryconqueror.core.model.Trail
import com.genoma.territoryconqueror.testutil.Scenario
import com.genoma.territoryconqueror.testutil.assertConsistent
import com.genoma.territoryconqueror.testutil.drawLine
import com.genoma.territoryconqueror.testutil.own
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The optional rule: closing a loop also takes rival territory. */
class CaptureEnemyTest {

    private fun loop() = Trail().apply { drawLine(40f to 60f, 40f to 45f, 60f to 45f, 60f to 60f) }

    private fun page() = Grid(100).apply {
        own(HUMAN, 30, 60, 70, 68)
        own(AI_ONE, 48, 50, 52, 54)   // rival land inside the loop: 25 cells
        own(AI_ONE, 45, 20, 55, 25)   // and some far away
    }

    @Test
    fun `enclosed rival territory is captured, the open page is not`() {
        val grid = page()
        val result = CaptureEngine(grid, captureEnemyTerritory = true).closeTrail(HUMAN, loop())
        assertEquals(25, result.stolenCells)
        assertEquals(HUMAN, grid.ownerAt(50f, 52f))
        assertEquals(AI_ONE, grid.ownerAt(50f, 22f))
        assertEquals(66, grid.ownedCount(AI_ONE))
        assertEquals(NEUTRAL, grid.ownerAt(50f, 35f))
    }

    @Test
    fun `a line across rival land takes the land under it`() {
        val grid = page().apply { own(AI_ONE, 36, 48, 44, 52) }
        CaptureEngine(grid, captureEnemyTerritory = true).closeTrail(HUMAN, loop())
        assertEquals(HUMAN, grid.ownerAt(40f, 50f))
        assertEquals("the part outside the loop is left", AI_ONE, grid.ownerAt(36.5f, 50f))
    }

    @Test
    fun `the open page is preserved even with no rival on it`() {
        val grid = Grid(100).apply { own(HUMAN, 30, 60, 70, 68) }
        val result = CaptureEngine(grid, captureEnemyTerritory = true).closeTrail(HUMAN, loop())
        assertEquals(1, result.regionsCaptured)
        assertEquals(1, result.regionsPreserved)
        assertEquals(NEUTRAL, grid.ownerAt(50f, 20f))
    }

    @Test
    fun `two equally large halves are both preserved`() {
        // Home in the middle; lines up and down from it split the page into mirror images.
        val grid = Grid(100).apply { own(HUMAN, 48, 45, 51, 54) }
        val engine = CaptureEngine(grid, captureEnemyTerritory = true)
        engine.closeTrail(HUMAN, Trail().apply { drawLine(50f to 45f, 50f to 1.6f) })
        val result = engine.closeTrail(HUMAN, Trail().apply { drawLine(50f to 55f, 50f to 98.4f) })
        assertEquals(0, result.regionsCaptured)
        assertEquals(2, result.regionsPreserved)
        assertEquals(NEUTRAL, grid.ownerAt(20f, 50f))
        assertEquals(NEUTRAL, grid.ownerAt(80f, 50f))
    }

    @Test
    fun `a rival who loses all territory is eliminated`() {
        val s = Scenario(captureEnemy = true)
        s.own(HUMAN, 30, 60, 70, 68)
        s.park(AI_ONE, 50, 52)                     // standing on its only land, inside the loop
        s.park(AI_TWO, 50, 15)
        s.trail(HUMAN, 40f to 60f, 40f to 43f, 60f to 43f, 60f to 56f)
        s.place(HUMAN, 60f, 56f, Heading.DOWN)

        s.cells(6)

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
        var stolen = false
        for (seed in 1L..4L) {
            val config = GameConfig(
                seed = seed, countdownSeconds = 0, matchDurationSeconds = 90,
                playerCount = 4, humanCount = 0, rules = MatchRules.ROOM, captureEnemyTerritory = true,
            )
            val world = World(config, Array(4) { AiController(it, AiProfile.MEDIUM, seed * 13 + it) })
            val events = ArrayList<GameEvent>()
            while (world.result == null) {
                val before = IntArray(4) { world.grid.ownedCount(it) }
                world.step()
                world.drainEventsTo(events)
                for (e in events) {
                    if (e !is GameEvent.TerritoryCaptured) continue
                    for (id in 0 until 4) {
                        if (id != e.playerId && world.players[id].alive && world.grid.ownedCount(id) < before[id]) stolen = true
                    }
                }
                events.clear()
                if (world.tick % 30 == 0) assertConsistent(world)
            }
            assertConsistent(world)
        }
        assertTrue("bots steal land from each other", stolen)
    }
}

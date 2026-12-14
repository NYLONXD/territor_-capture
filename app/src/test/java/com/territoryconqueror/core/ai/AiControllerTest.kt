package com.territoryconqueror.core.ai

import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.model.Difficulty
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.territoryconqueror.core.model.PlayerIds.HUMAN
import com.territoryconqueror.testutil.Scenario
import com.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiControllerTest {

    /** A full-size match where all three seats are driven by the AI. */
    private fun aiOnlyWorld(seed: Long, difficulty: Difficulty = Difficulty.MEDIUM, earlyVictory: Boolean = false): World {
        val config = GameConfig(seed = seed, countdownSeconds = 0, difficulty = difficulty, earlyVictory = earlyVictory)
        val profile = AiProfile.forDifficulty(difficulty)
        return World(
            config,
            arrayOf(
                AiController(HUMAN, profile, seed * 7 + 1),
                AiController(AI_ONE, profile, seed * 7 + 2),
                AiController(AI_TWO, profile, seed * 7 + 3),
            ),
        )
    }

    @Test
    fun `ai expands its territory on both difficulties`() {
        for (difficulty in Difficulty.entries) {
            val world = aiOnlyWorld(seed = 5, difficulty = difficulty)
            repeat(40 * 60) { world.step() }
            for (p in world.players) {
                assertTrue("$difficulty player ${p.id} grew (peak ${p.peakCells})", p.peakCells > 60)
                assertTrue("$difficulty player ${p.id} captured cells", p.capturedCells > 0)
            }
        }
    }

    @Test
    fun `full ai matches stay consistent, never stall and rarely touch their own trail`() {
        var selfHits = 0
        var captures = 0
        val events = ArrayList<GameEvent>()
        for (seed in 1L..10L) {
            val world = aiOnlyWorld(seed, if (seed % 2 == 0L) Difficulty.EASY else Difficulty.MEDIUM)
            val lastMoveTick = IntArray(PlayerIds.COUNT)
            val lastCell = IntArray(PlayerIds.COUNT) { world.grid.index(world.players[it].x, world.players[it].y) }
            while (world.phase != MatchPhase.FINISHED) {
                world.step()
                for (p in world.players) {
                    val cell = world.grid.index(p.x, p.y)
                    if (cell != lastCell[p.id]) {
                        lastCell[p.id] = cell
                        lastMoveTick[p.id] = world.tick
                    } else if (p.alive) {
                        assertTrue("seed $seed player ${p.id} stalled", world.tick - lastMoveTick[p.id] < 60)
                    }
                }
                if (world.tick % 15 == 0) assertConsistent(world)
                world.drainEventsTo(events)
                selfHits += events.count { it is GameEvent.TrailBroken }
                captures += events.count { it is GameEvent.TrailCompleted }
                events.clear()
            }
            assertConsistent(world)
        }
        assertTrue("AIs completed many loops ($captures)", captures > 100)
        assertTrue("own-trail hits are rare ($selfHits of $captures)", selfHits * 20 < captures)
    }

    @Test
    fun `same seed gives the same match`() {
        fun run(): IntArray {
            val world = aiOnlyWorld(seed = 99)
            repeat(50 * 60) { world.step() }
            return world.grid.owner.copyOf()
        }
        assertArrayEquals(run(), run())
    }

    @Test
    fun `ai escapes home when an enemy gets close to its trail`() {
        val s = Scenario(width = 30, height = 30)
        s.park(AI_TWO, 29, 29)
        s.own(AI_ONE, 2, 8, 4, 12)
        s.trail(AI_ONE, 5 to 10, 6 to 10, 7 to 10, 8 to 10, 9 to 10, 10 to 10, 11 to 10, 12 to 10)
        s.place(AI_ONE, 12, 10, Direction.RIGHT)
        val ai = AiController(AI_ONE, AiProfile.MEDIUM, seed = 3)
        s.steer[AI_ONE].delegate = ai
        // The human runs parallel to the trail, four cells away: close enough to be a threat.
        // (A frozen enemy would not count: threat distance is scaled by the enemy's speed.)
        s.own(HUMAN, 25, 25)
        s.place(HUMAN, 9, 14, Direction.LEFT)

        s.cells(2)

        assertEquals(AiController.Mode.ESCAPE, ai.mode)
        val p = s.player(AI_ONE)
        var closed = false
        repeat(20) {
            s.cells(1)
            if (p.trailLength == 0) closed = true
        }
        assertTrue("made it home and closed the loop", closed)
        assertTrue(p.alive)
        assertEquals(AI_ONE, s.grid.ownerAt(8, 10))
    }

    @Test
    fun `medium ai attacks an exposed trail within range`() {
        val s = Scenario(width = 30, height = 30)
        s.park(AI_TWO, 29, 29)
        s.own(AI_ONE, 10, 10, 14, 14)
        val ai = AiController(AI_ONE, AiProfile.MEDIUM.copy(aggression = 1f), seed = 1)
        s.steer[AI_ONE].delegate = ai
        s.place(AI_ONE, 12, 12, Direction.LEFT)
        // Human trail passing just below the AI's territory.
        s.own(HUMAN, 0, 0)
        s.trail(HUMAN, *(5..20).map { it to 17 }.toTypedArray())
        s.place(HUMAN, 20, 17, Direction.RIGHT)
        s.freeze(HUMAN)

        s.cells(10)

        assertTrue("human trail was cut", !s.player(HUMAN).alive)
    }
}

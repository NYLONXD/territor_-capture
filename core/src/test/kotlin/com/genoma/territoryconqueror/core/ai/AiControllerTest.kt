package com.genoma.territoryconqueror.core.ai

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.testutil.Scenario
import com.genoma.territoryconqueror.testutil.assertConsistent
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
                assertTrue("$difficulty player ${p.id} grew (peak ${p.peakCells})", p.peakCells > 700)
                assertTrue("$difficulty player ${p.id} captured cells", p.capturedCells > 0)
            }
        }
    }

    @Test
    fun `full ai matches stay consistent and bots rarely cross their own trail`() {
        var selfHits = 0
        var captures = 0
        val events = ArrayList<GameEvent>()
        for (seed in 1L..10L) {
            val world = aiOnlyWorld(seed, if (seed % 2 == 0L) Difficulty.EASY else Difficulty.MEDIUM)
            while (world.phase != MatchPhase.FINISHED) {
                world.step()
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
        val s = Scenario(size = 140)
        s.park(AI_TWO, 110, 100)
        s.own(AI_ONE, 20, 60, 34, 80)
        s.trail(AI_ONE, 34f to 70f, 70f to 70f)
        s.place(AI_ONE, 70f, 70f, Heading.RIGHT)
        val ai = AiController(AI_ONE, AiProfile.MEDIUM.copy(threatAwareness = 1f), seed = 3)
        s.steer[AI_ONE].delegate = ai
        // The human runs parallel to the trail, close enough to be a threat.
        // (A frozen enemy would not count: threat distance is scaled by the enemy's speed.)
        s.own(HUMAN, 60, 110, 70, 118)
        s.place(HUMAN, 55f, 88f, Heading.LEFT)

        s.cells(2)
        assertEquals(AiController.Mode.ESCAPE, ai.mode)

        val p = s.player(AI_ONE)
        var closed = false
        repeat(90) {
            s.cells(1)
            if (!p.hasTrail) closed = true
        }
        assertTrue("made it home and closed the loop", closed)
        assertTrue(p.alive)
        assertEquals(AI_ONE, s.grid.ownerAt(50f, 70f))
    }

    @Test
    fun `medium ai attacks an exposed trail within range`() {
        val s = Scenario(size = 140)
        s.park(AI_TWO, 110, 100)
        s.own(AI_ONE, 50, 50, 70, 70)
        val ai = AiController(AI_ONE, AiProfile.MEDIUM.copy(aggression = 1f), seed = 1)
        s.steer[AI_ONE].delegate = ai
        s.place(AI_ONE, 60f, 60f, Heading.LEFT)
        // Human trail passing just below the AI's territory.
        s.park(HUMAN, 20, 80)
        s.trail(HUMAN, 24f to 80f, 90f to 80f)

        s.cells(40)

        assertTrue("human trail was cut", !s.player(HUMAN).alive)
    }

    @Test
    fun `solo matches are lively`() {
        // A guard for tuning: over several matches the bots take a good part of the page.
        var total = 0f
        for (seed in 1L..5L) {
            val world = aiOnlyWorld(seed)
            while (world.phase != MatchPhase.FINISHED) world.step()
            total += world.result!!.standings.sumOf { it.peakPercent.toDouble() }.toFloat()
        }
        assertTrue("average combined peak ${total / 5}%", total / 5 > 25f)
    }
}

package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.ai.AiController
import com.genoma.territoryconqueror.core.ai.AiProfile
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class MoodsTest {

    private val frame = 1 / 60f
    private val safe = FloatArray(PlayerIds.MAX) { 100f }

    private val world = GameConfig(playerCount = 3).let { config -> World(config, Array(3) { AiController(it, AiProfile.MEDIUM, 7L + it) }) }
    private val me = world.players[0]
    private val moods = Moods().apply { reset(world) }

    private fun frames(count: Int, rivals: FloatArray = safe, each: () -> Unit = {}) = repeat(count) {
        each()
        moods.update(world, 1f, frame, rivals)
    }

    /** Turns [me] by [radiansPerSecond], the way the engine does. */
    private fun turning(radiansPerSecond: Float): () -> Unit = {
        me.prevHeading = me.heading
        me.heading += radiansPerSecond * frame
    }

    @Test
    fun `leans while turning, never too far, and stands up again`() {
        frames(30, each = turning(4f))
        assertEquals(4f * Characters.LEAN_PER_TURN, moods.turn[0], 0.5f)
        frames(60, each = turning(9f))
        assertTrue("leans ${moods.turn[0]}", moods.turn[0] in Characters.LEAN_MAX * 0.9f..Characters.LEAN_MAX)
        frames(60, each = turning(-9f))
        assertTrue("the other way: ${moods.turn[0]}", moods.turn[0] < -Characters.LEAN_MAX * 0.9f)
        frames(60, each = turning(0f))
        assertEquals(0f, moods.turn[0], 0.1f)
    }

    @Test
    fun `leans to the inside of the curve, whichever way it goes`() {
        val quarter = (PI / 2).toFloat()
        assertEquals("up, turning to the right", 1f, leanDirection(-quarter), 0.001f)
        assertEquals("down, turning to the left", -1f, leanDirection(quarter), 0.001f)
        assertEquals("to the right, turning down", 1f, leanDirection(0f), 0.001f)
        // No jump from one direction to the next.
        for (step in 0 until 360) {
            val a = leanDirection(Math.toRadians(step.toDouble()).toFloat())
            val b = leanDirection(Math.toRadians(step + 1.0).toFloat())
            assertEquals(a, b, 0.05f)
        }
    }

    @Test
    fun `is happy for a moment after a real capture, longer for a big one`() {
        fun happyFrames(percent: Float): Int {
            me.capturedCells += (world.grid.playableCells * percent / 100).toInt()
            var count = 0
            frames(180) { if (moods.happy(0)) count++ }
            return count
        }
        assertEquals("a nibble", 0, happyFrames(0.05f))
        val small = happyFrames(0.5f)
        val big = happyFrames(15f)
        assertTrue("$small frames", small >= (Characters.HAPPY_SECONDS_SMALL * 60).toInt() - 1)
        assertTrue("$big after $small", big > small && big <= Characters.HAPPY_SECONDS_BIG * 60 + 1)
        assertFalse(moods.happy(1))
        assertEquals(0f, moods.hop(0), 0f)
    }

    @Test
    fun `is scared only while a rival is near the line`() {
        assertEquals(0f, fearAt(Characters.SCARED_AT), 0f)
        assertEquals(1f, fearAt(Characters.TERRIFIED_AT), 0f)
        assertEquals(1f, fearAt(0f), 0f)
        frames(60, rivals = FloatArray(PlayerIds.MAX) { if (it == 0) 2f else 100f })
        assertEquals(1f, moods.fear[0], 0.01f)
        assertEquals(0f, moods.fear[1], 0f)
        frames(60)
        assertEquals(0f, moods.fear[0], 0.01f)
    }

    @Test
    fun `the crown goes to a clear leader and does not jump to and fro`() {
        val none = PlayerIds.NONE
        assertEquals("level at the start", none, pickLeader(floatArrayOf(4f, 4f, 4f), 3, none))
        assertEquals(1, pickLeader(floatArrayOf(4f, 6f, 5f), 3, none))
        assertEquals("a hair behind keeps it", 1, pickLeader(floatArrayOf(6.1f, 6f, 5f), 3, 1))
        assertEquals("clearly beaten", 0, pickLeader(floatArrayOf(6.5f, 6f, 5f), 3, 1))
        assertEquals("out: on to the next", 2, pickLeader(floatArrayOf(4f, -1f, 5f), 3, 1))
        assertEquals("out, and the others are level", none, pickLeader(floatArrayOf(5f, -1f, 5f), 3, 1))
        assertEquals("the last one standing", 0, pickLeader(floatArrayOf(3f, -1f, -1f), 3, 1))
        assertEquals("nobody left", none, pickLeader(floatArrayOf(-1f, -1f, -1f), 3, 1))
    }

    @Test
    fun `nobody wears the crown when a match begins`() {
        frames(5)
        assertEquals(PlayerIds.NONE, moods.leader)
    }

    @Test
    fun `eyes are open nearly all the time, and close all the way in a blink`() {
        val open = List(60 * 60) { openEyes(it * frame, id = 2) }
        assertTrue(open.all { it in 0f..1f })
        assertTrue("closes to ${open.min()}", open.min() < 0.15f)
        assertTrue(open.count { it == 1f } > open.size * 0.9)
    }

    @Test
    fun `a paused match changes nothing`() {
        me.heading += 1f
        moods.update(world, 1f, 0f, FloatArray(PlayerIds.MAX))
        assertEquals(0f, moods.turn[0], 0f)
        assertEquals(0f, moods.fear[0], 0f)
    }
}

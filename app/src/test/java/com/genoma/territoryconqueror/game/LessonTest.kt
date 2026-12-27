package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.effects.EffectsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The first match's lesson, watched over a real match with a scripted player and a rival who stays home. */
class LessonTest {

    private val lesson = Lesson()

    /** Where the player is sent, as offsets from their start, one after another; round in circles after the last. */
    private val route = ArrayDeque<Pair<Float, Float>>()
    private var startX = 0f
    private var startY = 0f

    private val player = Steering { world, me ->
        val inwards = if (world.grid.center > startX) 1f else -1f // towards the middle of the page, off the rim
        val next = route.firstOrNull()
        if (next == null) {
            me.heading + 1f
        } else {
            val dx = startX + next.first * inwards - me.x
            val dy = startY + next.second - me.y
            if (dx * dx + dy * dy < 4f) route.removeFirst()
            Heading.of(dx, dy)
        }
    }

    private fun world(seconds: Int = 60) = World(
        GameConfig(playerCount = 2, countdownSeconds = 1, matchDurationSeconds = seconds),
        arrayOf(player, Steering { _, rival -> rival.heading + 1f }),
    ).also {
        startX = it.players[0].x
        startY = it.players[0].y
    }

    /** Plays on for [seconds] and returns every step shown, without repeats. */
    private fun World.play(seconds: Float): List<LessonStep?> {
        val shown = ArrayList<LessonStep?>()
        repeat((seconds * config.ticksPerSecond).toInt()) {
            step()
            if (tick % 6 == 0) lesson.update(this, 0).let { if (shown.isEmpty() || shown.last() != it) shown += it }
        }
        return shown
    }

    @Test
    fun `it asks for one thing at a time, and ends after the first loop`() {
        val world = world()
        assertEquals("quiet during the countdown, then leave", listOf(null, LessonStep.LEAVE), world.play(3f))
        route += listOf(34f to 0f, 34f to 26f, 0f to 26f, 0f to 0f)
        val shown = world.play(12f)
        assertTrue("still in the match", world.players[0].alive && world.players[0].capturedCells > 0)
        assertEquals(listOf(LessonStep.LEAVE, LessonStep.LOOP, LessonStep.RETURN, LessonStep.DONE, null), shown)
        assertTrue(lesson.learned)
        assertTrue(lesson.over)
    }

    @Test
    fun `staying at home, it keeps asking to leave`() {
        val world = world()
        world.play(2f)
        assertEquals(listOf(LessonStep.LEAVE), world.play(10f))
        assertFalse(lesson.over)
    }

    @Test
    fun `it ends with the match, learned or not`() {
        val world = world(seconds = 4)
        world.play(8f)
        assertEquals(MatchPhase.FINISHED, world.phase)
        assertNull(lesson.update(world, 0))
        assertTrue(lesson.over)
        assertFalse(lesson.learned)
    }

    @Test
    fun `leaving comes before looping`() = assertTrue(EffectsConfig.Lesson.LEFT_SECONDS < EffectsConfig.Lesson.LOOP_SECONDS)
}

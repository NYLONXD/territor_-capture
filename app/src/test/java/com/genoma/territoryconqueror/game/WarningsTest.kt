package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.game.render.Danger
import com.genoma.territoryconqueror.game.render.dangerAt
import com.genoma.territoryconqueror.ui.game.ranking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.genoma.territoryconqueror.effects.EffectsConfig.Danger as Config

/** What the HUD warns about: a rival near your line, the clock running out, your place slipping. */
class WarningsTest {

    private val danger = Danger()

    /** The beats in [seconds] with the nearest rival [distance] away, at 60 frames a second. */
    private fun beats(seconds: Int, distance: (Int) -> Float): Int =
        (0 until seconds * 60).count { danger.update(distance(it), 1f / 60f) > 0f }

    @Test
    fun `no rival near, no warning`() {
        assertEquals(0, beats(5) { Config.RANGE })
        assertEquals(0f, danger.level, 0f)
        assertEquals(0f, danger.pulse, 0f)
    }

    @Test
    fun `the closer the rival, the quicker the heartbeat, up to three a second`() {
        val far = beats(10) { Config.BEAT_AT - 0.5f }
        danger.reset()
        val near = beats(10) { 0f }
        assertTrue("$far far, $near near", far in 15..25 && near in 28..31)
    }

    @Test
    fun `a rival going to and fro at the edge can't rush the heartbeat`() {
        val most = (10 * Config.BEATS_PER_SECOND_NEAR).toInt() + 1
        assertTrue(beats(10) { if (it % 4 < 2) Config.BEAT_AT - 1f else Config.CALM_AT + 1f } <= most)
    }

    @Test
    fun `the first beat comes at once, and the glow fades when the rival leaves`() {
        assertTrue(danger.update(10f, 1f / 60f) > 0f)
        assertEquals(1f, danger.pulse, 0f)
        beats(1) { 10f }
        assertEquals(dangerAt(10f), danger.level, 0.02f)
        beats(1) { Config.RANGE }
        assertEquals(0f, danger.level, 0.02f)
        assertEquals(0f, danger.pulse, 0f)
    }

    @Test
    fun `nothing beats while the match is paused`() = assertEquals(0f, danger.update(0f, 0f), 0f)

    @Test
    fun `each of the last ten seconds ticks once`() {
        val clock = LastSeconds()
        // The HUD updates ten times a second; the clock starts at 0:13 and runs out.
        val ticks = (130 downTo 0).map { clock.next(MatchPhase.PLAYING, (it + 9) / 10) }.filter { it > 0 }
        assertEquals((EffectsConfig.LastSeconds.FROM downTo 1).toList(), ticks)
    }

    @Test
    fun `the clock ticks only while playing, and again in the next match`() {
        val clock = LastSeconds()
        assertEquals(0, clock.next(MatchPhase.COUNTDOWN, 5))
        assertEquals(5, clock.next(MatchPhase.PLAYING, 5))
        assertEquals(0, clock.next(MatchPhase.FINISHED, 5))
        assertEquals(5, clock.next(MatchPhase.PLAYING, 5))
    }

    @Test
    fun `the ranking is best first, with those who are out at the end`() {
        fun player(id: Int, percent: Float, alive: Boolean = true) =
            PlayerHud(id, "P$id", "fox", color = 0, percent = percent, alive = alive, isLocal = id == 0)
        assertEquals(listOf(2, 0, 3, 1), ranking(listOf(player(0, 9f), player(1, 30f, alive = false), player(2, 12f), player(3, 4f))))
        // Level players keep their order, so rows don't swap for nothing.
        assertEquals(listOf(0, 1, 2), ranking(listOf(player(0, 3f), player(1, 3f), player(2, 3f))))
    }
}

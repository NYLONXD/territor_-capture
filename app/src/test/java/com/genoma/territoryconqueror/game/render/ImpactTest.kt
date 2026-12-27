package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.effects.EffectsConfig.Knockout
import com.genoma.territoryconqueror.effects.EffectsConfig.Results
import com.genoma.territoryconqueror.effects.EffectsConfig.Shake
import com.genoma.territoryconqueror.effects.EffectsConfig.SlowMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class ImpactTest {

    private fun ScreenShake.reach(seconds: Float): Float {
        var reach = 0f
        repeat((seconds * 60).toInt()) {
            update(1 / 60f)
            reach = max(reach, max(abs(x), abs(y)))
        }
        return reach
    }

    @Test
    fun `a shake never goes further than asked, and stops where it began`() {
        val shake = ScreenShake()
        shake.start(10f)
        val reach = shake.reach(Shake.SECONDS + 0.1f)
        assertTrue("reached $reach", reach in 3f..10f)
        assertEquals(0f, shake.x, 0f)
        assertEquals(0f, shake.y, 0f)
    }

    @Test
    fun `a light shake does not cut a strong one short`() {
        val shake = ScreenShake()
        shake.start(10f)
        shake.start(1f)
        assertTrue(shake.reach(Shake.SECONDS) > 3f)
    }

    @Test
    fun `slow motion eases back to full speed`() {
        assertEquals(SlowMotion.SPEED, slowMotionSpeed(SlowMotion.SECONDS), 0f)
        assertEquals(1f, slowMotionSpeed(0f), 0f)
        var last = slowMotionSpeed(SlowMotion.EASE_OUT_SECONDS)
        for (k in 9 downTo 0) {
            val speed = slowMotionSpeed(SlowMotion.EASE_OUT_SECONDS * k / 10)
            assertTrue(speed > last)
            last = speed
        }
    }

    @Test
    fun `everything in the air has landed before your results show`() {
        // How far effects get in the time between being taken out and the results.
        var left = SlowMotion.SECONDS
        var effects = 0f
        repeat((Results.DELAY_AFTER_KNOCKOUT_MS * 60 / 1000).toInt()) {
            left = max(0f, left - 1 / 60f)
            effects += slowMotionSpeed(left) / 60f
        }
        val longest = max(Knockout.DROP_LIFE_MAX, Knockout.BREAK_SECONDS + Knockout.PIECE_LIFE_MAX)
        assertTrue("effects run $effects s, the longest needs $longest s", effects > longest)
    }

    @Test
    fun `there is room for three players bursting at once`() {
        assertTrue(3 * (Knockout.DROPS + Knockout.PIECES) <= Knockout.FLYING_POOL)
        assertTrue(3 * (1 + Knockout.SMALL_SPLASHES) <= Knockout.SPLASH_POOL)
    }
}

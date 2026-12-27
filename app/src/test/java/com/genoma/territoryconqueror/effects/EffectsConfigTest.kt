package com.genoma.territoryconqueror.effects

import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.game.render.gainLabel
import com.genoma.territoryconqueror.ui.game.bounceWave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectsConfigTest {

    @Test
    fun `bigger captures get bigger effects, up to a limit`() {
        assertEquals(0f, Capture.strength(0f), 0f)
        assertEquals(0f, Capture.strength(Capture.MIN_PERCENT), 0f)
        assertEquals(1f, Capture.strength(Capture.FULL_PERCENT), 0.0001f)
        assertEquals(1f, Capture.strength(80f), 0f)
        var last = 0f
        for (percent in 1..12) {
            val now = Capture.strength(percent.toFloat())
            assertTrue("$percent%: $now after $last", now > last)
            last = now
        }
    }

    @Test
    fun `the label shows the real amount`() {
        assertEquals("+5%", gainLabel(5f))
        assertEquals("+4.6%", gainLabel(4.62f))
        assertEquals("+0.2%", gainLabel(0.21f))
        assertEquals("+10%", gainLabel(9.98f))
        assertEquals("+20%", gainLabel(20.01f))
    }

    @Test
    fun `the score bounces to its full height once and comes to rest`() {
        assertEquals(0f, bounceWave(0f), 0.0001f)
        assertEquals(0f, bounceWave(1f), 0.0001f)
        assertEquals(1f, (0..100).maxOf { bounceWave(it / 100f) }, 0.02f)
    }
}

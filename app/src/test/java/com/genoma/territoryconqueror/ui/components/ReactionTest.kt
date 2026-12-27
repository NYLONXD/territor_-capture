package com.genoma.territoryconqueror.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionTest {

    @Test
    fun `every reaction starts and ends standing upright, and never sinks into the ground`() {
        for (reaction in Reaction.entries) {
            for (end in listOf(0f, 1f)) {
                assertEquals("$reaction at $end", 0f, reaction.lift(end), 0.001f)
                assertEquals("$reaction at $end", 0f, reaction.tilt(end) % 360f, 0.001f)
            }
            for (i in 0..100) assertTrue("$reaction", reaction.lift(i / 100f) in -0.001f..1.001f)
        }
    }

    @Test
    fun `taps take turns`() {
        assertEquals(Reaction.entries + Reaction.JUMP, (1..4).map(Reaction::to))
    }
}

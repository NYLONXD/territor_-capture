package com.genoma.territoryconqueror.game.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriftingTest {

    @Test
    fun `finds the first copy at or after the start`() {
        assertEquals(5f, Drifting.firstCopy(5f, 0f, 100f), 1e-4f)
        assertEquals(70f, Drifting.firstCopy(-30f, 0f, 100f), 1e-4f)
        assertEquals(150f, Drifting.firstCopy(250f, 120f, 100f), 1e-4f)
        assertEquals(-40f, Drifting.firstCopy(60f, -50f, 100f), 1e-4f)
        assertEquals(20f, Drifting.firstCopy(20f, 20f, 100f), 1e-4f) // exactly at the start counts
    }

    @Test
    fun `a leaf that has fallen a long way still shows up, once per period`() {
        for (position in listOf(-12_345.6f, -1f, 0f, 99.9f, 4_321f, 98_765.4f)) {
            for (start in listOf(-250f, -3.5f, 0f, 77f, 1_000f)) {
                val first = Drifting.firstCopy(position, start, 160f)
                assertTrue("$position from $start gave $first", first >= start && first < start + 160f + 1e-2f)
                // The same place in the pattern: a whole number of periods away.
                val periods = (first - position) / 160f
                assertEquals(Math.round(periods).toFloat(), periods, 1e-2f)
            }
        }
    }
}

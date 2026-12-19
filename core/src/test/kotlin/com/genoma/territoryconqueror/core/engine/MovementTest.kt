package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.testutil.Scenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class MovementTest {

    private fun scenario() = Scenario().apply {
        park(AI_ONE, 75, 25)
        park(AI_TWO, 75, 75)
        own(HUMAN, 20, 20, 60, 70)
        place(HUMAN, 30f, 50f, Heading.RIGHT)
    }

    @Test
    fun `moves at its speed in a straight line`() {
        val s = scenario()
        s.steps(60) // one second at 30 cells per second
        assertEquals(60f, s.player(HUMAN).x, 0.01f)
        assertEquals(50f, s.player(HUMAN).y, 0.01f)
    }

    @Test
    fun `moves in any direction, at the same speed`() {
        val s = scenario()
        s.place(HUMAN, 30f, 50f, 0.5f)
        s.steps(20)
        val p = s.player(HUMAN)
        assertEquals(10f, hypot(p.x - 30f, p.y - 50f), 0.01f)
        assertEquals(0.5f, Heading.of(p.x - 30f, p.y - 50f), 0.001f)
    }

    @Test
    fun `turns smoothly, the short way around`() {
        val s = scenario()
        s.steer[HUMAN].next = Heading.UP
        val p = s.player(HUMAN)
        var previous = p.heading
        val perTick = s.config.turnRate / s.config.ticksPerSecond
        repeat(30) {
            s.steps(1)
            val turned = Heading.delta(previous, p.heading)
            assertTrue("turns left, towards up", turned <= 0f)
            assertTrue("no faster than the turn rate", abs(turned) <= perTick + 0.0001f)
            previous = p.heading
        }
        assertEquals(Heading.UP, p.heading, 0.0001f)
    }

    @Test
    fun `turning around draws a tight curve instead of reversing on the spot`() {
        val s = scenario()
        s.place(HUMAN, 40f, 50f, Heading.RIGHT)
        s.steer[HUMAN].next = Heading.LEFT
        s.steps(40)
        val p = s.player(HUMAN)
        assertEquals(Heading.LEFT, abs(p.heading), 0.001f)
        val sideways = abs(p.y - 50f)
        assertTrue("a curve about seven cells wide, was $sideways", sideways in 4f..9f)
    }

    @Test
    fun `heading straight for the edge glides along it and never leaves the page`() {
        val s = scenario()
        s.own(HUMAN, 5, 5, 60, 95)
        s.place(HUMAN, 20f, 50f, Heading.LEFT)
        s.steer[HUMAN].next = Heading.LEFT // keeps pushing against the edge
        val p = s.player(HUMAN)
        repeat(120) {
            s.steps(1)
            val r = hypot(p.x - 50f, p.y - 50f)
            assertTrue("on the page, r = $r", r <= s.world.maxRadius + 0.001f)
            val moved = hypot(p.x - p.prevX, p.y - p.prevY)
            assertTrue("keeps moving, moved $moved", moved > 0.2f || s.world.tick < 80)
        }
        assertTrue("slid away from the leftmost point", abs(p.y - 50f) > 10f)
    }

    @Test
    fun `previous position is where the tick started`() {
        val s = scenario()
        s.steps(7)
        val x = s.player(HUMAN).x
        s.steps(1)
        assertEquals(x, s.player(HUMAN).prevX, 0f)
    }
}

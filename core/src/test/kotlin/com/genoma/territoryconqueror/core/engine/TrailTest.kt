package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.core.model.SelfTrailRule
import com.genoma.territoryconqueror.testutil.Scenario
import com.genoma.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class TrailTest {

    private fun scenario(rule: SelfTrailRule = SelfTrailRule.INVALIDATE_CAPTURE) = Scenario(selfTrailRule = rule).apply {
        park(AI_ONE, 80, 40)
        park(AI_TWO, 80, 60)
        own(HUMAN, 20, 40, 34, 60)
        place(HUMAN, 30f, 50f, Heading.RIGHT)
    }

    @Test
    fun `leaving territory starts a trail that follows the player`() {
        val s = scenario()
        s.cells(4)
        assertEquals(0, s.player(HUMAN).trail.size)
        s.cells(11)
        val p = s.player(HUMAN)
        assertEquals("starts at the edge of home", 35f, p.trail.x(0), 1f)
        val last = p.trail.size - 1
        assertTrue("reaches the player", hypot(p.x - p.trail.x(last), p.y - p.trail.y(last)) <= World.TRAIL_STEP)
        assertEquals(1, s.events().count { it is GameEvent.TrailStarted })
        assertConsistent(s.world)
    }

    @Test
    fun `coming home captures the loop and everything inside it`() {
        val s = scenario()
        val before = s.grid.ownedCount(HUMAN)
        s.steer[HUMAN].route.addAll(listOf(50f to 50f, 50f to 70f, 27f to 70f, 27f to 55f))
        s.cells(80)

        val p = s.player(HUMAN)
        assertEquals(0, p.trail.size)
        assertEquals("inside the loop", HUMAN, s.grid.ownerAt(42f, 60f))
        assertEquals("under the line", HUMAN, s.grid.ownerAt(50f, 60f))
        assertTrue("outside the loop", s.grid.ownerAt(60f, 60f) != HUMAN)
        val events = s.events()
        assertEquals(1, events.count { it is GameEvent.TrailCompleted })
        val captured = events.filterIsInstance<GameEvent.TerritoryCaptured>().sumOf { it.cellsGained }
        assertEquals(s.grid.ownedCount(HUMAN) - before, captured)
        assertEquals(captured, p.capturedCells)
        assertTrue("a loop of about 16 by 20 plus the corner below, was $captured", captured in 380..620)
    }

    @Test
    fun `crossing your own trail wipes it but you live`() {
        val s = scenario()
        // A small loop in the open, back across the way out.
        s.steer[HUMAN].route.addAll(listOf(60f to 50f, 60f to 60f, 48f to 60f, 48f to 40f))
        s.cells(68)
        val events = s.events()
        assertEquals(1, events.count { it is GameEvent.TrailBroken })
        assertTrue(s.player(HUMAN).alive)
        assertTrue("nothing was captured", events.none { it is GameEvent.TerritoryCaptured })
    }

    @Test
    fun `coming home over the spot where you left still closes the loop`() {
        val s = scenario()
        // Out at (34, 50), around, and back in across the first steps of the trail.
        s.steer[HUMAN].route.addAll(listOf(55f to 50f, 55f to 65f, 42f to 65f, 38f to 46f, 30f to 46f))
        s.cells(80)
        val events = s.events()
        assertTrue(events.none { it is GameEvent.TrailBroken })
        assertEquals(1, events.count { it is GameEvent.TrailCompleted })
        assertEquals(HUMAN, s.grid.ownerAt(48f, 58f))
    }

    @Test
    fun `with the eliminate rule crossing your own trail is fatal`() {
        val s = scenario(SelfTrailRule.ELIMINATE)
        s.steer[HUMAN].route.addAll(listOf(60f to 50f, 60f to 60f, 48f to 60f, 48f to 40f))
        s.cells(68)
        assertEquals(EndReason.HUMAN_ELIMINATED, s.world.result!!.reason)
        assertEquals("nobody took them out: their land is free", 0, s.grid.ownedCount(HUMAN))
        assertEquals(0, s.player(AI_ONE).capturedCells + s.player(AI_TWO).capturedCells)
    }

    @Test
    fun `a U-turn right beside your own trail does not count as crossing it`() {
        val s = scenario()
        s.cells(20)
        s.steer[HUMAN].next = Heading.LEFT
        s.cells(30)
        assertTrue(s.events().none { it is GameEvent.TrailBroken })
        assertEquals("back home", 0, s.player(HUMAN).trail.size)
    }

    @Test
    fun `brushing along the border does not count as a trip`() {
        val s = scenario()
        s.place(HUMAN, 34.5f, 45f, 0.9f)
        s.steps(4)
        s.steer[HUMAN].next = 2.6f
        s.cells(10)
        assertTrue(s.events().none { it is GameEvent.TrailStarted || it is GameEvent.TrailCompleted })
    }
}

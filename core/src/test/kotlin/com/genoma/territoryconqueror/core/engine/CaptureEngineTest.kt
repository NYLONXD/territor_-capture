package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.genoma.territoryconqueror.core.model.PlayerIds.OUTSIDE
import com.genoma.territoryconqueror.core.model.Trail
import com.genoma.territoryconqueror.testutil.drawLine
import com.genoma.territoryconqueror.testutil.own
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules shared by both modes, and what is special about the peaceful one. */
class CaptureEngineTest {

    private fun line(vararg corners: Pair<Float, Float>) = Trail().apply { drawLine(*corners) }

    /** Home is a strip in the middle; the loop goes 15 cells up from it, 20 across and back. */
    private fun pocket(rivalInside: Boolean = false) = Grid(100).apply {
        own(HUMAN, 30, 60, 70, 68)
        own(AI_ONE, 45, 20, 55, 25) // a rival somewhere on the open page
        if (rivalInside) own(AI_ONE, 48, 50, 52, 54)
    }

    private val loop get() = line(40f to 60f, 40f to 45f, 60f to 45f, 60f to 60f)

    @Test
    fun `a loop takes the line and the pocket inside it`() {
        val grid = pocket()
        val result = CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, loop)
        assertEquals(1, result.regionsCaptured)
        assertEquals(1, result.regionsPreserved)
        assertEquals(0, result.stolenCells)
        assertEquals(HUMAN, grid.ownerAt(50f, 52f))
        assertEquals(HUMAN, grid.ownerAt(40f, 50f))
        assertEquals(NEUTRAL, grid.ownerAt(50f, 40f))
        assertTrue("inside about 17 x 13, was ${result.enclosedCells}", result.enclosedCells in 190..260)
        assertEquals(grid.recount(HUMAN), grid.ownedCount(HUMAN))
    }

    @Test
    fun `peaceful - rival land inside the loop stays theirs, the ground around it is yours`() {
        val grid = pocket(rivalInside = true)
        val before = grid.ownedCount(AI_ONE)
        val result = CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, loop)
        assertEquals(0, result.stolenCells)
        assertEquals(before, grid.ownedCount(AI_ONE))
        assertEquals(AI_ONE, grid.ownerAt(50f, 52f))
        assertEquals(HUMAN, grid.ownerAt(43f, 50f))
    }

    @Test
    fun `peaceful - a line across rival land leaves it alone but still closes the pocket`() {
        val grid = pocket()
        grid.own(AI_ONE, 35, 48, 45, 52)
        val before = grid.ownedCount(AI_ONE)
        CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, loop)
        assertEquals(before, grid.ownedCount(AI_ONE))
        assertEquals(AI_ONE, grid.ownerAt(40f, 50f))
        assertEquals(HUMAN, grid.ownerAt(50f, 52f))
    }

    @Test
    fun `peaceful - neutral pockets elsewhere are not swept up`() {
        val grid = pocket()
        grid.own(AI_ONE, 20, 25, 34, 39)
        grid.own(NEUTRAL, 25, 30, 29, 34) // a hole in the rival's land
        CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, loop)
        assertEquals(NEUTRAL, grid.ownerAt(27f, 32f))
    }

    @Test
    fun `the edge of the page closes a region`() {
        val grid = Grid(100)
        grid.own(HUMAN, 10, 45, 25, 55)
        grid.own(AI_ONE, 70, 45, 80, 55)
        // From home straight up to the rim: everything to the left of the line is cut off...
        // ...together with the home strip that reaches the rim on the left.
        grid.own(HUMAN, 0, 49, 10, 51)
        val result = CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, line(25f to 45f, 25f to 7.5f))
        assertEquals(1, result.regionsCaptured)
        assertEquals(HUMAN, grid.ownerAt(15f, 25f))
        assertEquals(NEUTRAL, grid.ownerAt(40f, 25f))
        assertEquals("corners never become land", OUTSIDE, grid.ownerAt(1f, 1f))
    }

    @Test
    fun `a line along the rim leaves no sliver behind`() {
        val grid = Grid(100)
        val trail = Trail()
        for (k in 0..40) {
            val a = -1.2f + k * 0.02f
            trail.add(50f + 48.4f * kotlin.math.cos(a), 50f + 48.4f * kotlin.math.sin(a))
        }
        CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, trail)
        val a = -0.8f
        assertEquals(HUMAN, grid.ownerAt(50f + 49.3f * kotlin.math.cos(a), 50f + 49.3f * kotlin.math.sin(a)))
    }

    @Test
    fun `it knows what was enclosed`() {
        val grid = pocket()
        val result = CaptureEngine(grid, captureEnemyTerritory = false).closeTrail(HUMAN, loop)
        assertTrue(result.encloses(50f, 52f))
        assertFalse(result.encloses(50f, 40f))
        assertFalse("old land was not captured now", result.encloses(50f, 64f))
        assertFalse(result.encloses(-5f, 500f))
    }

    @Test
    fun `capture is deterministic`() {
        val a = pocket().also { CaptureEngine(it, captureEnemyTerritory = false).closeTrail(HUMAN, loop) }
        val b = pocket().also { CaptureEngine(it, captureEnemyTerritory = false).closeTrail(HUMAN, loop) }
        assertArrayEquals(a.owner, b.owner)
    }
}

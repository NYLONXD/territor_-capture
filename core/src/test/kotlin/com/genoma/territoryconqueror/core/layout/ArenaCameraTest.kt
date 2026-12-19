package com.genoma.territoryconqueror.core.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArenaCameraTest {

    @Test
    fun `starts right on its target and then glides`() {
        val camera = ArenaCamera()
        camera.setView(2400f, 1000f)
        camera.moveTowards(100f, 60f, cellsAcross = 100f, dt = 0f, quickness = 5f)
        assertEquals(100f, camera.x, 0f)
        assertEquals("1000 px for 100 cells", 10f, camera.scale, 1e-4f)
        assertEquals("the target is in the middle", 1200f, camera.screenX(100f), 1e-3f)
        assertEquals(500f, camera.screenY(60f), 1e-3f)
        assertEquals(1210f, camera.screenX(101f), 1e-3f)

        camera.moveTowards(120f, 60f, 100f, dt = 0.1f, quickness = 5f)
        assertTrue("on its way: ${camera.x}", camera.x in 105f..115f)
        repeat(100) { camera.moveTowards(120f, 60f, 100f, 0.1f, 5f) }
        assertEquals(120f, camera.x, 0.01f)
    }

    @Test
    fun `gliding does not depend on the frame rate`() {
        fun after(frames: Int): Float {
            val camera = ArenaCamera().apply { setView(1000f, 1000f) }
            camera.moveTowards(0f, 0f, 100f, 0f, 4f)
            repeat(frames) { camera.moveTowards(50f, 0f, 100f, 1f / frames, 4f) }
            return camera.x
        }
        assertEquals(after(30), after(120), 0.01f)
    }

    @Test
    fun `stands still while time stands still`() {
        val camera = ArenaCamera().apply { setView(1000f, 1000f) }
        camera.moveTowards(0f, 0f, 100f, 0f, 4f)
        camera.moveTowards(50f, 50f, 50f, 0f, 4f)
        assertEquals(0f, camera.x, 0f)
    }

    @Test
    fun `a new screen size or a reset jumps`() {
        val camera = ArenaCamera().apply { setView(1000f, 1000f) }
        camera.moveTowards(0f, 0f, 100f, 0f, 4f)
        camera.setView(2000f, 900f)
        camera.moveTowards(50f, 0f, 100f, 0.001f, 4f)
        assertEquals(50f, camera.x, 0f)
        assertEquals(9f, camera.scale, 1e-4f)
        camera.reset()
        camera.moveTowards(-20f, 0f, 100f, 0f, 4f)
        assertEquals(-20f, camera.x, 0f)
    }

    @Test
    fun `the view widens with your land, up to a point`() {
        assertEquals(ArenaCamera.FOLLOW_CELLS, ArenaCamera.followCells(0f), 0f)
        assertTrue(ArenaCamera.followCells(20f) > ArenaCamera.followCells(5f))
        assertEquals(ArenaCamera.followCells(80f), ArenaCamera.followCells(100f), 0f)
    }
}

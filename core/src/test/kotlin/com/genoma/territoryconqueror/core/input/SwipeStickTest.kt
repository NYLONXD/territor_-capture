package com.genoma.territoryconqueror.core.input

import com.genoma.territoryconqueror.core.model.Heading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeStickTest {

    private val stick = SwipeStick(step = 12f)

    @Test
    fun `a tap or a resting finger does not steer`() {
        stick.press(100f, 100f)
        assertTrue(stick.drag(103f, 101f).isNaN())
    }

    @Test
    fun `steers in the direction of the swipe, wherever it starts`() {
        stick.press(500f, 40f)
        assertEquals(Heading.RIGHT, stick.drag(525f, 40f), 1e-5f)
        stick.press(20f, 300f)
        assertEquals(Heading.UP, stick.drag(20f, 270f), 1e-5f)
    }

    @Test
    fun `a short swipe back turns around at once`() {
        stick.press(0f, 0f)
        assertEquals(Heading.RIGHT, stick.drag(300f, 0f), 1e-5f)
        // 15 pixels back is enough, however far the first swipe went.
        assertEquals(Heading.LEFT, stick.drag(285f, 0f), 1e-5f)
    }

    @Test
    fun `small wobbles while holding do not change the heading`() {
        stick.press(0f, 0f)
        stick.drag(40f, 0f)
        assertTrue(stick.drag(44f, 6f).isNaN())
        assertTrue(stick.drag(37f, -5f).isNaN())
    }

    @Test
    fun `a curved swipe steers along the curve`() {
        stick.press(0f, 0f)
        assertEquals(Heading.RIGHT, stick.drag(20f, 0f), 1e-5f)
        assertEquals((Math.PI / 4).toFloat(), stick.drag(35f, 15f), 1e-5f)
        assertEquals(Heading.DOWN, stick.drag(35f, 35f), 1e-5f)
    }
}

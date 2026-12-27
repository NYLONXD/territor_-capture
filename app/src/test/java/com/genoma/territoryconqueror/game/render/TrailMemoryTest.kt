package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.model.Trail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TrailMemoryTest {

    private class Piece(val x: Float, val y: Float, val degrees: Float, val half: Float, val fromPlayer: Float)

    private fun TrailMemory.pieces(headX: Float, headY: Float, most: Int = 40, shortest: Float = 2f): List<Piece> {
        val all = ArrayList<Piece>()
        cut(headX, headY, most, shortest) { x, y, degrees, half, fromPlayer -> all += Piece(x, y, degrees, half, fromPlayer) }
        return all
    }

    private fun trail(vararg points: Pair<Float, Float>) = Trail().apply { for ((x, y) in points) add(x, y) }

    @Test
    fun `a wiped line is still remembered`() {
        val trail = trail(0f to 0f, 5f to 0f)
        val memory = TrailMemory()
        memory.remember(trail)
        trail.clear()
        assertEquals(2, memory.size)
        assertEquals(5, memory.pieces(10f, 0f).size)
    }

    @Test
    fun `the pieces cover the whole line, from home to the player`() {
        val memory = TrailMemory()
        memory.remember(trail(0f to 0f, 3f to 0f, 6f to 0f))
        val pieces = memory.pieces(10f, 0f)
        assertEquals(listOf(1f, 3f, 5f, 7f, 9f), pieces.map { it.x })
        assertTrue(pieces.all { it.half == 1f && abs(it.degrees) < 0.01f })
        // The one at the player goes first, the one at home last.
        assertTrue(pieces.last().fromPlayer < pieces.first().fromPlayer)
        assertTrue(pieces.all { it.fromPlayer in 0f..1f })
    }

    @Test
    fun `pieces turn with the line`() {
        val memory = TrailMemory()
        memory.remember(trail(0f to 0f, 4f to 0f))
        val pieces = memory.pieces(4f, 4f)
        assertEquals(4, pieces.size)
        assertEquals(0f, pieces[0].degrees, 0.01f)
        assertEquals(90f, pieces[3].degrees, 0.01f)
    }

    @Test
    fun `a long line makes no more pieces than allowed, a short one at least one`() {
        val memory = TrailMemory()
        memory.remember(Trail().apply { for (k in 0..3000) add(k * 0.5f, 0f) })
        assertEquals(40, memory.pieces(1510f, 0f).size)
        memory.remember(trail(7f to 7f))
        assertEquals(1, memory.pieces(7.5f, 7f).size)
    }

    @Test
    fun `no line, no pieces`() {
        val memory = TrailMemory()
        memory.remember(Trail())
        assertEquals(0, memory.pieces(3f, 3f).size)
        memory.remember(trail(1f to 1f, 5f to 1f))
        memory.forget()
        assertEquals(0, memory.pieces(3f, 3f).size)
    }

    @Test
    fun `a new line replaces the old one, even when it is already longer`() {
        val memory = TrailMemory()
        memory.remember(trail(0f to 0f, 4f to 0f))
        memory.remember(trail(50f to 50f, 52f to 50f, 54f to 50f))
        assertEquals(3, memory.size)
        assertTrue(memory.pieces(56f, 50f).all { it.x >= 50f && it.y == 50f })
    }
}

package com.genoma.territoryconqueror.game.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticlesTest {

    private fun Particles.throwAt(x: Float, life: Float = 1f, delay: Float = 0f) =
        throwOne(x = x, y = 0f, vx = 10f, vy = 0f, size = 1f, life = life, spin = 1f, color = 0, delay = delay)

    private fun Particles.visible() = (0 until capacity).count { opacity(it) > 0f }

    @Test
    fun `a scrap flies, fades and frees its place`() {
        val pool = Particles(4)
        assertFalse(pool.busy)
        pool.throwAt(5f)
        assertEquals(1f, pool.opacity(0), 0f)
        repeat(30) { pool.update(1 / 60f) }
        assertTrue("moved right: ${pool.x[0]}", pool.x[0] > 6f)
        assertTrue("fell: ${pool.y[0]}", pool.y[0] > 0f)
        repeat(24) { pool.update(1 / 60f) }
        assertTrue("fading: ${pool.opacity(0)}", pool.opacity(0) in 0.01f..0.9f)
        repeat(10) { pool.update(1 / 60f) }
        assertEquals(0, pool.visible())
        assertFalse(pool.busy)
    }

    @Test
    fun `a delayed scrap waits unseen where it was put`() {
        val pool = Particles(4)
        pool.throwAt(5f, delay = 0.2f)
        repeat(6) { pool.update(1 / 60f) }
        assertEquals(0, pool.visible())
        assertEquals(5f, pool.x[0], 0f)
        assertTrue(pool.busy)
        repeat(12) { pool.update(1 / 60f) }
        assertEquals(1, pool.visible())
    }

    @Test
    fun `a piece of a broken line stays in view until it comes loose`() {
        val pool = Particles(4, gravity = 0f, drag = 0f, fade = 0.5f)
        pool.throwOne(x = 5f, y = 0f, vx = 10f, vy = 0f, size = 1f, life = 1f, spin = 0f, color = 0, delay = 0.2f, angle = 30f, seenWaiting = true)
        repeat(6) { pool.update(1 / 60f) }
        assertEquals(1f, pool.opacity(0), 0f)
        assertEquals(5f, pool.x[0], 0f)
        assertEquals(30f, pool.angle[0], 0f)
        assertEquals(0f, pool.grown(0, 0.1f), 0f)
        repeat(12) { pool.update(1 / 60f) }
        assertTrue(pool.x[0] > 5f)
        assertEquals(1f, pool.grown(0, 0.05f), 0f)
    }

    @Test
    fun `a full pool reuses the oldest place`() {
        val pool = Particles(3)
        for (k in 1..5) pool.throwAt(k.toFloat())
        assertEquals(3, pool.visible())
        assertEquals(setOf(3f, 4f, 5f), pool.x.toSet())
    }

    @Test
    fun `clearing empties it, for the next match`() {
        val pool = Particles(3)
        pool.throwAt(1f)
        pool.clear()
        assertFalse(pool.busy)
        assertEquals(0, pool.visible())
    }

    @Test
    fun `random numbers stay between 0 and 1 and spread out`() {
        val pool = Particles(1)
        val values = List(10_000) { pool.random() }
        assertTrue(values.all { it >= 0f && it < 1f })
        assertEquals(0.5, values.average(), 0.02)
    }
}

package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.effects.EffectsConfig.Confetti
import kotlin.math.exp
import kotlin.math.max

/**
 * A fixed number of small things that fly, fall and fade: confetti, drops of paint, pieces of a
 * broken trail. They are made once and reused for the whole match: throwing and moving them never
 * allocates. When all are in use, a new one takes the place of the oldest.
 *
 * Positions are in board cells. Only the arithmetic lives here; the renderer draws them.
 *
 * @param gravity how fast they are pulled down the screen (cells per second, per second).
 * @param drag how fast they lose speed.
 * @param fade the last part of their life in which they fade (0..1).
 */
internal class Particles(
    val capacity: Int,
    private val gravity: Float = Confetti.GRAVITY,
    private val drag: Float = Confetti.DRAG,
    private val fade: Float = Confetti.FADE,
) {
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)

    /** Half its length, and half its width. */
    val size = FloatArray(capacity)
    val thickness = FloatArray(capacity)

    /** Which way up, in degrees. */
    val angle = FloatArray(capacity)
    val color = IntArray(capacity)

    /** What to draw: up to whoever throws and draws them. */
    val shape = IntArray(capacity)

    private val vx = FloatArray(capacity)
    private val vy = FloatArray(capacity)
    private val spin = FloatArray(capacity)
    private val seenWaiting = BooleanArray(capacity)

    /** Seconds since it was thrown. Below 0 it still waits for its turn. */
    private val age = FloatArray(capacity)

    /** Seconds it lives, or 0 for a free place. */
    private val life = FloatArray(capacity)

    private var next = 0
    private var busyFor = 0f
    private var seed = 0x1F2E3D4C

    /** False when there is nothing to move or draw. */
    val busy: Boolean get() = busyFor > 0f

    fun clear() {
        life.fill(0f)
        busyFor = 0f
    }

    /**
     * Throws one from ([x], [y]) at a speed in cells per second, [delay] seconds from now. Until then
     * it waits where it is, unseen unless [seenWaiting].
     */
    fun throwOne(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        size: Float,
        life: Float,
        spin: Float,
        color: Int,
        delay: Float = 0f,
        angle: Float = random() * 360f,
        thickness: Float = size,
        shape: Int = 0,
        seenWaiting: Boolean = false,
    ) {
        val i = next
        next = (next + 1) % capacity
        this.x[i] = x
        this.y[i] = y
        this.vx[i] = vx
        this.vy[i] = vy
        this.size[i] = size
        this.thickness[i] = thickness
        this.life[i] = life
        this.spin[i] = spin
        this.color[i] = color
        this.angle[i] = angle
        this.shape[i] = shape
        this.seenWaiting[i] = seenWaiting
        age[i] = -delay
        busyFor = max(busyFor, delay + life)
    }

    fun update(seconds: Float) {
        if (!busy || seconds <= 0f) return
        busyFor -= seconds
        val slowing = exp(-drag * seconds)
        for (i in 0 until capacity) {
            if (life[i] <= 0f) continue
            age[i] += seconds
            if (age[i] < 0f) continue
            if (age[i] >= life[i]) {
                life[i] = 0f
                continue
            }
            vx[i] *= slowing
            vy[i] = vy[i] * slowing + gravity * seconds
            x[i] += vx[i] * seconds
            y[i] += vy[i] * seconds
            angle[i] += spin[i] * 360f * seconds
        }
    }

    /** 0 = not to be seen (waiting, or gone), 1 = solid. */
    fun opacity(i: Int): Float {
        if (life[i] <= 0f) return 0f
        if (age[i] < 0f) return if (seenWaiting[i]) 1f else 0f
        return ((1f - age[i] / life[i]) / fade).coerceIn(0f, 1f)
    }

    /** How far it has come in its first [seconds]: 0 when thrown, 1 from then on. */
    fun grown(i: Int, seconds: Float): Float = if (seconds <= 0f) 1f else (age[i] / seconds).coerceIn(0f, 1f)

    /** 0..1, from a small generator of its own (no allocation, the same every time). */
    fun random(): Float {
        seed = seed xor (seed shl 13)
        seed = seed xor (seed ushr 17)
        seed = seed xor (seed shl 5)
        return (seed ushr 8) / 16_777_216f
    }

    fun random(from: Float, to: Float): Float = from + (to - from) * random()
}

package com.genoma.territoryconqueror.core.geometry

import com.genoma.territoryconqueror.core.model.PlayerIds
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Turns the fine ownership grid into smooth, closed curves, so territories look drawn by hand
 * instead of made of blocks.
 *
 * How it works, per player:
 * 1. Cells owned by the player count as 1, everything else as 0, and the result is softened with a
 *    small blur. Beyond the rim the page is treated as if the land simply went on, so territories
 *    end exactly at the edge (the renderer clips them to the circle).
 * 2. Marching squares follows the line where the softened value crosses [LEVEL].
 * 3. The points are smoothed, thinned out and joined with curves.
 *
 * The outlines of two neighbours overlap by a hair, so no gap shows between them.
 *
 * Buffers are reused: not thread-safe, and only meant to run when ownership changes.
 */
class TerritoryOutline(private val size: Int) {

    /** Receives the curves, in board coordinates. Maps one-to-one to a graphics path. */
    interface Sink {
        fun moveTo(x: Float, y: Float)
        fun quadTo(controlX: Float, controlY: Float, x: Float, y: Float)
        fun close()
    }

    // The grid with a border around it, so every outline is closed.
    private val n = size + 2 * PAD
    private val source = IntArray(n * n)
    private val field = FloatArray(n * n)
    private val scratch = FloatArray(n * n)

    /** For every crossed grid edge, the edge the outline goes to next (or -1). */
    private val next = IntArray(2 * n * n) { -1 }
    private val starts = IntArray(2 * n * n)
    private var startCount = 0

    private var px = FloatArray(256)
    private var py = FloatArray(256)
    private var sx = FloatArray(256)
    private var sy = FloatArray(256)

    init {
        val center = size / 2f
        val radius = size / 2f
        for (j in 0 until n) for (i in 0 until n) {
            var x = i - PAD + 0.5f
            var y = j - PAD + 0.5f
            val r = hypot(x - center, y - center)
            if (r > radius) { // beyond the rim: the same land as just inside it
                x = center + (x - center) * (radius - 1f) / r
                y = center + (y - center) * (radius - 1f) / r
            }
            source[j * n + i] = y.toInt().coerceIn(0, size - 1) * size + x.toInt().coerceIn(0, size - 1)
        }
    }

    /** Sends the outline of everything [playerId] owns to [sink]. Returns false if there is nothing. */
    fun trace(owner: IntArray, playerId: Int, sink: Sink): Boolean {
        require(owner.size == size * size) { "Wrong page size" }
        if (playerId < 0 || playerId >= PlayerIds.MAX) return false

        // 1. Mark owned cells and find the area they cover.
        var x0 = n
        var y0 = n
        var x1 = -1
        var y1 = -1
        field.fill(0f)
        for (j in 1 until n - 1) {
            val row = j * n
            for (i in 1 until n - 1) {
                if (owner[source[row + i]] != playerId) continue
                field[row + i] = 1f
                if (i < x0) x0 = i
                if (i > x1) x1 = i
                if (j < y0) y0 = j
                if (j > y1) y1 = j
            }
        }
        if (x1 < 0) return false
        x0 = max(1, x0 - BLUR_REACH)
        y0 = max(1, y0 - BLUR_REACH)
        x1 = min(n - 2, x1 + BLUR_REACH)
        y1 = min(n - 2, y1 + BLUR_REACH)

        // 2. Soften. The outermost border stays 0, which closes every outline.
        repeat(2) { blur(x0, y0, x1, y1) }

        // 3. Connect the crossings, square by square.
        startCount = 0
        for (j in y0 - 1..y1) for (i in x0 - 1..x1) connect(i, j)

        // 4. Follow each chain around and draw it.
        var any = false
        for (k in 0 until startCount) {
            if (next[starts[k]] != -1 && follow(starts[k], sink)) any = true
        }
        return any
    }

    private fun blur(x0: Int, y0: Int, x1: Int, y1: Int) {
        for (j in y0..y1) for (i in x0..x1) {
            val k = j * n + i
            scratch[k] = (field[k - 1] + field[k] + field[k + 1]) / 3f
        }
        // The rows just outside the area must not hold old values.
        for (i in x0..x1) {
            scratch[(y0 - 1) * n + i] = 0f
            scratch[(y1 + 1) * n + i] = 0f
        }
        for (j in y0..y1) for (i in x0..x1) {
            val k = j * n + i
            field[k] = (scratch[k - n] + scratch[k] + scratch[k + n]) / 3f
        }
    }

    /** Adds the piece(s) of outline inside the square between four neighbouring samples. */
    private fun connect(i: Int, j: Int) {
        val k = j * n + i
        val tl = field[k]
        val tr = field[k + 1]
        val bl = field[k + n]
        val br = field[k + n + 1]
        val case = (if (tl >= LEVEL) 1 else 0) or (if (tr >= LEVEL) 2 else 0) or
            (if (br >= LEVEL) 4 else 0) or (if (bl >= LEVEL) 8 else 0)
        if (case == 0 || case == 15) return

        // Edge ids: an even id is the edge to the right of a sample, odd the edge below it.
        val top = 2 * k
        val left = 2 * k + 1
        val bottom = 2 * (k + n)
        val right = 2 * (k + 1) + 1
        val joined = tl + tr + bl + br >= 4 * LEVEL // for the two ambiguous cases
        // Always walk with the owned side on the left.
        when (case) {
            1 -> link(left, top)
            2 -> link(top, right)
            4 -> link(right, bottom)
            8 -> link(bottom, left)
            3 -> link(left, right)
            6 -> link(top, bottom)
            12 -> link(right, left)
            9 -> link(bottom, top)
            14 -> link(top, left)
            13 -> link(right, top)
            11 -> link(bottom, right)
            7 -> link(left, bottom)
            5 -> if (joined) {
                link(right, top)
                link(left, bottom)
            } else {
                link(left, top)
                link(right, bottom)
            }

            10 -> if (joined) {
                link(top, left)
                link(bottom, right)
            } else {
                link(top, right)
                link(bottom, left)
            }
        }
    }

    private fun link(from: Int, to: Int) {
        next[from] = to
        starts[startCount++] = from
    }

    private fun follow(start: Int, sink: Sink): Boolean {
        var count = 0
        var edge = start
        while (next[edge] != -1) {
            if (count == px.size) grow()
            val horizontal = edge % 2 == 0
            val k = edge / 2
            val a = field[k]
            val b = field[if (horizontal) k + 1 else k + n]
            val t = (LEVEL - a) / (b - a)
            val x = k % n - PAD + 0.5f
            val y = k / n - PAD + 0.5f
            px[count] = if (horizontal) x + t else x
            py[count] = if (horizontal) y else y + t
            count++
            val following = next[edge]
            next[edge] = -1
            edge = following
        }
        if (count < MIN_POINTS) return false

        // Iron out the flat stretches a grid leaves in every curve, then keep every second point:
        // the curves in between hide the difference.
        repeat(if (count >= THIN_OUT_FROM) SMOOTHING_PASSES else 1) {
            smooth(px, sx, count)
            smooth(py, sy, count)
            sx.copyInto(px, 0, 0, count)
            sy.copyInto(py, 0, 0, count)
        }
        val stride = if (count >= THIN_OUT_FROM) 2 else 1
        val m = count / stride
        fun x(i: Int) = sx[(i % m) * stride]
        fun y(i: Int) = sy[(i % m) * stride]
        sink.moveTo((x(0) + x(1)) / 2, (y(0) + y(1)) / 2)
        for (i in 1..m) sink.quadTo(x(i), y(i), (x(i) + x(i + 1)) / 2, (y(i) + y(i + 1)) / 2)
        sink.close()
        return true
    }

    /** Each point moves a little towards the average of its neighbours. */
    private fun smooth(from: FloatArray, to: FloatArray, count: Int) {
        for (i in 1 until count - 1) to[i] = (from[i - 1] + 2 * from[i] + from[i + 1]) / 4
        to[0] = (from[count - 1] + 2 * from[0] + from[1]) / 4
        to[count - 1] = (from[count - 2] + 2 * from[count - 1] + from[0]) / 4
    }

    private fun grow() {
        px = px.copyOf(px.size * 2)
        py = py.copyOf(py.size * 2)
        sx = sx.copyOf(px.size)
        sy = sy.copyOf(py.size)
    }

    private companion object {
        /** Just under a half: neighbours overlap slightly instead of leaving a hairline gap. */
        const val LEVEL = 0.46f
        const val PAD = 4
        const val BLUR_REACH = 3
        const val MIN_POINTS = 6
        const val THIN_OUT_FROM = 24
        const val SMOOTHING_PASSES = 10
    }
}

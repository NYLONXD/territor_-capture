package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.model.Trail
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * What a player's line looked like a moment ago. The engine wipes the line the instant its owner is
 * taken out, but the renderer still has to show it breaking apart.
 *
 * Copies only the points added since the last look, so remembering every line in every frame is cheap.
 */
internal class TrailMemory {
    private var xs = FloatArray(START_POINTS)
    private var ys = FloatArray(START_POINTS)

    var size = 0
        private set

    fun forget() {
        size = 0
    }

    fun remember(trail: Trail) {
        val points = trail.size
        // Shorter, or no longer through the last point: that line is finished, this is a new one.
        if (points < size || (size > 0 && (xs[size - 1] != trail.x(size - 1) || ys[size - 1] != trail.y(size - 1)))) size = 0
        if (points > xs.size) {
            val room = maxOf(points, xs.size * 2)
            xs = xs.copyOf(room)
            ys = ys.copyOf(room)
        }
        for (k in size until points) {
            xs[k] = trail.x(k)
            ys[k] = trail.y(k)
        }
        size = points
    }

    /**
     * Cuts the line, which ends at the player ([headX], [headY]), into equal straight pieces: at most
     * [most], none shorter than [shortest] unless the whole line is. Calls [piece] for each with its
     * middle, its direction in degrees, half its length, and how far along the line it is, from the
     * player (0) back to home (1).
     */
    inline fun cut(
        headX: Float,
        headY: Float,
        most: Int,
        shortest: Float,
        piece: (x: Float, y: Float, degrees: Float, half: Float, fromPlayer: Float) -> Unit,
    ) {
        if (size == 0 || most <= 0) return
        var length = 0f
        for (k in 0 until size) length += hypot(pointX(k + 1, headX) - xs[k], pointY(k + 1, headY) - ys[k])
        if (length < 0.01f) return
        val count = (length / shortest).toInt().coerceIn(1, most)
        val step = length / count

        var k = 0 // the stretch from point k to k + 1
        var before = 0f // the line's length up to point k
        var startX = xs[0]
        var startY = ys[0]
        for (i in 1..count) {
            val target = if (i == count) length else i * step
            var stretch = hypot(pointX(k + 1, headX) - xs[k], pointY(k + 1, headY) - ys[k])
            while (k < size - 1 && before + stretch < target) {
                before += stretch
                k++
                stretch = hypot(pointX(k + 1, headX) - xs[k], pointY(k + 1, headY) - ys[k])
            }
            val t = if (stretch > 0f) ((target - before) / stretch).coerceIn(0f, 1f) else 1f
            val endX = xs[k] + (pointX(k + 1, headX) - xs[k]) * t
            val endY = ys[k] + (pointY(k + 1, headY) - ys[k]) * t
            piece(
                (startX + endX) / 2,
                (startY + endY) / 2,
                Math.toDegrees(atan2(endY - startY, endX - startX).toDouble()).toFloat(),
                hypot(endX - startX, endY - startY) / 2,
                1f - (i - 0.5f) / count,
            )
            startX = endX
            startY = endY
        }
    }

    /** Point [k] of the line; the one after the last is the player. */
    private fun pointX(k: Int, headX: Float) = if (k < size) xs[k] else headX
    private fun pointY(k: Int, headY: Float) = if (k < size) ys[k] else headY

    private companion object {
        const val START_POINTS = 512
    }
}

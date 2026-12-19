package com.genoma.territoryconqueror.core.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Helpers for headings: the angle a player moves in, as a plain Float in radians. 0 points right
 * and angles grow clockwise as seen on screen (y grows downwards).
 *
 * [NONE] (NaN) means "no heading asked for": keep going straight on.
 */
object Heading {
    const val NONE = Float.NaN

    const val RIGHT = 0f
    const val DOWN = (PI / 2).toFloat()
    const val LEFT = PI.toFloat()
    const val UP = (-PI / 2).toFloat()

    private const val FULL_TURN = (2 * PI).toFloat()
    private const val HALF_TURN = PI.toFloat()

    /** The heading of the vector (dx, dy). */
    fun of(dx: Float, dy: Float): Float = atan2(dy, dx)

    /** The same heading in -π..π. */
    fun normalize(angle: Float): Float {
        var a = angle % FULL_TURN
        if (a > HALF_TURN) a -= FULL_TURN
        if (a < -HALF_TURN) a += FULL_TURN
        return a
    }

    /** The shortest turn from [from] to [to]: negative is counter-clockwise on screen. */
    fun delta(from: Float, to: Float): Float = normalize(to - from)

    /** Turns from [from] towards [to], by at most [maxStep]. */
    fun turn(from: Float, to: Float, maxStep: Float): Float {
        val d = delta(from, to)
        return if (abs(d) <= maxStep) normalize(to) else normalize(from + if (d > 0) maxStep else -maxStep)
    }
}

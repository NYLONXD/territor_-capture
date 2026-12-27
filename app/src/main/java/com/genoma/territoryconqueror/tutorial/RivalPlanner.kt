package com.genoma.territoryconqueror.tutorial

import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Trail
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Hunter
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Target
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Where a rival lives, and the round it walks from there: corner after corner, ending at home. */
internal class RivalRoute(val homeX: Float, val homeY: Float, val xs: FloatArray, val ys: FloatArray) {
    val size: Int get() = xs.size
}

/**
 * Finds places for the tutorial's rival: close enough to see, on the page, and off the player's land
 * as far as there is room. Whatever the player has captured, there is always an answer.
 */
internal object RivalPlanner {
    private const val ANGLES = 24
    private const val TAU = (2 * PI).toFloat()

    /** Kept free between a rival's path and the edge of the page. */
    private const val RIM = 4f
    private const val SAMPLE = 4f

    /** A round in front of a player at (x, y), wherever it fits best. */
    fun round(grid: Grid, x: Float, y: Float): RivalRoute {
        var best: RivalRoute? = null
        var bestCost = Float.MAX_VALUE
        for (k in 0 until ANGLES) {
            val angle = k * TAU / ANGLES
            for (far in -1..1) {
                val distance = Target.DISTANCE + far * Target.DISTANCE_SPREAD
                val route = roundFrom(grid, x + cos(angle) * distance, y + sin(angle) * distance, x, y) ?: continue
                // Phones are held sideways: there is far more to see left and right than up and down.
                val cost = 100f * shareOnLand(grid, route) + 20f * abs(sin(angle)) + 2f * abs(far)
                if (cost < bestCost) {
                    bestCost = cost
                    best = route
                }
            }
        }
        // Towards the middle of the page there is always room; this is for a page that is far too small.
        return best ?: RivalRoute(grid.center, grid.center, floatArrayOf(grid.center), floatArrayOf(grid.center))
    }

    /** The round from a home at (homeX, homeY) in front of a player at (x, y), or null if it leaves the page. */
    fun roundFrom(grid: Grid, homeX: Float, homeY: Float, x: Float, y: Float): RivalRoute? {
        val towards = Heading.of(x - homeX, y - homeY)
        val fx = cos(towards)
        val fy = sin(towards)
        val route = RivalRoute(homeX, homeY, FloatArray(FORWARD.size), FloatArray(FORWARD.size))
        if (!onPage(grid, homeX, homeY, Target.HOME_RADIUS.toFloat())) return null
        for (i in FORWARD.indices) {
            route.xs[i] = homeX + fx * FORWARD[i] - fy * SIDEWAYS[i]
            route.ys[i] = homeY + fy * FORWARD[i] + fx * SIDEWAYS[i]
            if (!onPage(grid, route.xs[i], route.ys[i], RIM)) return null // the page is round: corners are enough
        }
        return route
    }

    /**
     * A place for a hunter near a player at (x, y) walking in [heading]: clear of the [line] behind
     * them and of their way back to the middle of their home at (homeX, homeY), and rather not where
     * they are running.
     */
    fun ambush(grid: Grid, x: Float, y: Float, heading: Float, line: Trail, homeX: Float, homeY: Float): Pair<Float, Float> {
        var bestX = grid.center
        var bestY = grid.center
        var bestCost = Float.MAX_VALUE
        for (k in 0 until ANGLES) {
            val angle = k * TAU / ANGLES
            for (far in -1..1) {
                val distance = Hunter.DISTANCE + far * Hunter.DISTANCE_SPREAD
                val hx = x + cos(angle) * distance
                val hy = y + sin(angle) * distance
                if (!onPage(grid, hx, hy, Hunter.HOME_RADIUS + 1f)) continue
                val onLand = if (grid.ownerAt(hx, hy) == PlayerIds.HUMAN) 50f else 0f
                val fromWayBack = distanceToSegment(hx, hy, x, y, homeX, homeY)
                val inTheWay = (1f - fromWayBack / Hunter.CLEAR_OF_WAY_BACK).coerceAtLeast(0f)
                val atTheLine = (1f - distanceToLine(hx, hy, line) / Hunter.CLEAR_OF_LINE).coerceAtLeast(0f)
                val cost = onLand + 60f * inTheWay + 150f * atTheLine + 15f * abs(sin(angle)) + 12f * cos(angle - heading).coerceAtLeast(0f) + abs(far)
                if (cost < bestCost) {
                    bestCost = cost
                    bestX = hx
                    bestY = hy
                }
            }
        }
        return bestX to bestY
    }

    fun distanceToLine(x: Float, y: Float, line: Trail): Float {
        var nearest = Float.MAX_VALUE
        for (i in 0 until line.size) nearest = minOf(nearest, hypot(line.x(i) - x, line.y(i) - y))
        return nearest
    }

    /** How much of the round (0..1) runs over the player's land. */
    private fun shareOnLand(grid: Grid, route: RivalRoute): Float {
        var samples = 0
        var onLand = 0
        var ax = route.homeX
        var ay = route.homeY
        for (i in 0 until route.size) {
            val bx = route.xs[i]
            val by = route.ys[i]
            val steps = (hypot(bx - ax, by - ay) / SAMPLE).toInt().coerceAtLeast(1)
            for (s in 0 until steps) {
                val t = s / steps.toFloat()
                samples++
                if (grid.ownerAt(ax + (bx - ax) * t, ay + (by - ay) * t) == PlayerIds.HUMAN) onLand++
            }
            ax = bx
            ay = by
        }
        return onLand / samples.toFloat()
    }

    /** How far (px, py) is from the straight way between a and b. */
    fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val length = dx * dx + dy * dy
        val t = if (length == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / length).coerceIn(0f, 1f)
        return hypot(px - (ax + dx * t), py - (ay + dy * t))
    }

    private fun onPage(grid: Grid, x: Float, y: Float, margin: Float): Boolean =
        hypot(x - grid.center, y - grid.center) <= grid.radius - margin

    /** The round's corners seen from home: this far towards the player, and to the side. */
    private val FORWARD = floatArrayOf(3f, Target.DEPTH, Target.DEPTH, 3f, 0f)
    private val SIDEWAYS = floatArrayOf(Target.SIDE, Target.SIDE, -Target.SIDE, -Target.SIDE, 0f)
}

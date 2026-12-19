package com.genoma.territoryconqueror.core.ai

import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import kotlin.math.hypot

/**
 * The AI's map home: how far every part of the page is from a player's territory, without crossing
 * the player's own trail. It works on coarse squares of [SQUARE] cells, which is plenty for
 * planning and makes each update cheap. Reused between decisions (no allocation).
 */
internal class HomeField(private val grid: Grid) {

    private val n = (grid.size + SQUARE - 1) / SQUARE
    private val steps = IntArray(n * n)
    private val blocked = BooleanArray(n * n)
    private val queue = IntArray(n * n)

    fun compute(player: Player) {
        steps.fill(UNREACHABLE)
        blocked.fill(false)
        val trail = player.trail
        for (k in 0 until trail.size) blocked[square(trail.x(k), trail.y(k))] = true

        var tail = 0
        for (i in 0 until n * n) {
            if (grid.ownerAt(centerX(i), centerY(i)) == player.id) {
                steps[i] = 0
                queue[tail++] = i
            }
        }
        var head = 0
        while (head < tail) {
            val i = queue[head++]
            forEachNeighbour(i) { j ->
                if (steps[j] == UNREACHABLE && !blocked[j] && grid.ownerAt(centerX(j), centerY(j)) != PlayerIds.OUTSIDE) {
                    steps[j] = steps[i] + 1
                    queue[tail++] = j
                }
            }
        }
    }

    /** Rough distance home from (x, y) in cells, or [NO_WAY]. */
    fun distance(x: Float, y: Float): Float {
        val best = bestStep(x, y)
        return if (best < 0) NO_WAY else (steps[best] + 1) * SQUARE.toFloat()
    }

    /** The heading to take from (x, y) to get home, or [Heading.NONE] if there is no way. */
    fun heading(x: Float, y: Float): Float {
        var i = bestStep(x, y)
        if (i < 0) return Heading.NONE
        // Look a few squares ahead, so the way home is a line rather than a staircase.
        repeat(LOOK_AHEAD) {
            var best = i
            forEachNeighbour(i) { j -> if (steps[j] < steps[best]) best = j }
            i = best
        }
        return Heading.of(centerX(i) - x, centerY(i) - y)
    }

    /** The square around (x, y), itself included, that is closest to home. */
    private fun bestStep(x: Float, y: Float): Int {
        val here = square(x, y)
        var best = -1
        var bestScore = Float.MAX_VALUE
        val consider = { i: Int ->
            if (steps[i] != UNREACHABLE) {
                val score = steps[i] * SQUARE + hypot(centerX(i) - x, centerY(i) - y) * 0.5f
                if (score < bestScore) {
                    bestScore = score
                    best = i
                }
            }
        }
        consider(here)
        forEachNeighbour(here) { consider(it) }
        return best
    }

    private inline fun forEachNeighbour(i: Int, action: (Int) -> Unit) {
        val x = i % n
        val y = i / n
        for (dy in -1..1) for (dx in -1..1) {
            if (dx == 0 && dy == 0) continue
            val nx = x + dx
            val ny = y + dy
            if (nx < 0 || ny < 0 || nx >= n || ny >= n) continue
            // No squeezing diagonally between two pieces of the trail.
            if (dx != 0 && dy != 0 && blocked[y * n + nx] && blocked[ny * n + x]) continue
            action(ny * n + nx)
        }
    }

    private fun square(x: Float, y: Float): Int =
        (y.toInt() / SQUARE).coerceIn(0, n - 1) * n + (x.toInt() / SQUARE).coerceIn(0, n - 1)

    private fun centerX(i: Int) = (i % n + 0.5f) * SQUARE
    private fun centerY(i: Int) = (i / n + 0.5f) * SQUARE

    companion object {
        const val NO_WAY = 100_000f
        private const val SQUARE = 4
        private const val LOOK_AHEAD = 3
        private const val UNREACHABLE = Int.MAX_VALUE
    }
}

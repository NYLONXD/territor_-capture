package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Trail
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Turns a finished loop into territory.
 *
 * When a player closes a trail (comes back into their own territory):
 * 1. The line itself becomes the player's territory, [LINE_RADIUS] cells to either side.
 * 2. The line has now cut the page into regions, which are flood-filled. The edge of the page
 *    bounds regions too.
 * 3. The single largest region is the open page and stays as it is (ties: every region of that
 *    size). Every other region was enclosed and is captured.
 *
 * What happens to rival land depends on the rule:
 * - **Capture enemy territory** ([captureEnemyTerritory] = true): it is taken like any other land,
 *   under the line and inside the loop. Rivals left without territory are eliminated by the World.
 * - **Peaceful** (false): it stays theirs. The line only claims neutral ground, and only neutral
 *   pockets that the line itself closed off are captured.
 *
 * The cost is O(cells) per capture. All buffers are allocated once, and visited flags use a stamp
 * counter so they never need clearing. The engine is deterministic: it scans in index order.
 */
class CaptureEngine(
    private val grid: Grid,
    private val captureEnemyTerritory: Boolean = false,
) {

    /** Reused result object: read it immediately after [closeTrail], do not keep it. */
    inner class Result {
        /** Cells gained under the line itself. */
        var lineCells = 0
            internal set
        var enclosedCells = 0
            internal set
        /** Enclosed cells that belonged to a rival before the capture. */
        var stolenCells = 0
            internal set
        var regionsCaptured = 0
            internal set
        var regionsPreserved = 0
            internal set

        val cellsGained: Int get() = lineCells + enclosedCells

        /** True if this capture enclosed the spot at (x, y). */
        fun encloses(x: Float, y: Float): Boolean {
            if (x < 0f || y < 0f || x >= grid.size || y >= grid.size) return false
            return enclosedStamp[grid.index(x.toInt(), y.toInt())] == captureNumber
        }

        internal fun reset() {
            lineCells = 0
            enclosedCells = 0
            stolenCells = 0
            regionsCaptured = 0
            regionsPreserved = 0
        }
    }

    private val result = Result()
    private val enclosedStamp = IntArray(grid.cellCount)
    private var captureNumber = 0
    private val visitStamp = IntArray(grid.cellCount)
    private var stamp = 0
    private val queue = IntArray(grid.cellCount)

    // Regions are measured first, then all but the largest are captured.
    private val regionStart = IntArray(grid.cellCount)
    private val regionSize = IntArray(grid.cellCount)

    /** The cells gained under the current line. */
    private val line = IntArray(grid.cellCount)

    /**
     * Gives [playerId] the line [trail] and everything it encloses together with their territory.
     * @param lineRadius half the width of the land the line leaves (wider with the Wide line perk).
     */
    fun closeTrail(playerId: Int, trail: Trail, lineRadius: Float = LINE_RADIUS): Result {
        result.reset()
        captureNumber++
        for (k in 1 until trail.size) {
            stampLine(playerId, trail.x(k - 1), trail.y(k - 1), trail.x(k), trail.y(k), lineRadius)
        }
        if (trail.size == 1) stampLine(playerId, trail.x(0), trail.y(0), trail.x(0), trail.y(0), lineRadius)

        captureAllButLargest(playerId)
        return result
    }

    /** Gives [playerId] every cell whose centre is within the line's radius of the segment a-b. */
    private fun stampLine(playerId: Int, ax: Float, ay: Float, bx: Float, by: Float, lineRadius: Float) {
        // A line along the rim also takes the sliver between it and the edge of the page.
        val nearRim = hypot(bx - grid.center, by - grid.center) > grid.radius - RIM_ZONE
        val r = if (nearRim) max(RIM_RADIUS, lineRadius) else lineRadius
        val x0 = max(0, floor(min(ax, bx) - r).toInt())
        val x1 = min(grid.size - 1, ceil(max(ax, bx) + r).toInt())
        val y0 = max(0, floor(min(ay, by) - r).toInt())
        val y1 = min(grid.size - 1, ceil(max(ay, by) + r).toInt())
        for (y in y0..y1) {
            for (x in x0..x1) {
                val cell = grid.index(x, y)
                if (isBarrier(cell, playerId)) continue
                if (Geometry.distanceSquaredToSegment(x + 0.5f, y + 0.5f, ax, ay, bx, by) > r * r) continue
                grid.setOwner(cell, playerId)
                line[result.lineCells++] = cell
            }
        }
    }

    private fun captureAllButLargest(playerId: Int) {
        // Pass 1: measure every region the line may have cut off.
        nextStamp()
        var regions = 0
        var largest = 0
        fun measure(start: Int) {
            if (isBarrier(start, playerId) || visitStamp[start] == stamp) return
            val size = floodRegion(start, playerId)
            regionStart[regions] = start
            regionSize[regions] = size
            regions++
            if (size > largest) largest = size
        }
        if (captureEnemyTerritory) {
            for (start in 0 until grid.cellCount) measure(start)
        } else {
            // Neutral pockets between rivals exist all the time: only the ones along the line count.
            for (k in 0 until result.lineCells) {
                val cell = line[k]
                val x = grid.xOf(cell)
                val y = grid.yOf(cell)
                if (x > 0) measure(cell - 1)
                if (x < grid.size - 1) measure(cell + 1)
                if (y > 0) measure(cell - grid.size)
                if (y < grid.size - 1) measure(cell + grid.size)
            }
        }

        // Pass 2: capture all but the largest. Regions never touch each other, so capturing one
        // never changes the shape of another, and re-flooding from its start collects exactly the
        // same cells.
        nextStamp()
        for (r in 0 until regions) {
            if (regionSize[r] == largest) {
                result.regionsPreserved++
                continue
            }
            captureRegion(floodRegion(regionStart[r], playerId), playerId)
            result.regionsCaptured++
        }
    }

    /** Land that cannot be captured and that separates regions. */
    private fun isBarrier(cell: Int, playerId: Int): Boolean {
        val owner = grid.owner[cell]
        return owner == playerId || owner == PlayerIds.OUTSIDE || (owner != PlayerIds.NEUTRAL && !captureEnemyTerritory)
    }

    /** BFS from [start] over everything that is not a barrier. Region cells end up in queue[0 until size]. */
    private fun floodRegion(start: Int, playerId: Int): Int {
        val size = grid.size
        var head = 0
        var tail = 0
        queue[tail++] = start
        visitStamp[start] = stamp
        while (head < tail) {
            val cell = queue[head++]
            val x = cell % size
            val y = cell / size
            if (x > 0) tail = visit(cell - 1, playerId, tail)
            if (x < size - 1) tail = visit(cell + 1, playerId, tail)
            if (y > 0) tail = visit(cell - size, playerId, tail)
            if (y < size - 1) tail = visit(cell + size, playerId, tail)
        }
        return tail
    }

    private fun visit(cell: Int, playerId: Int, tail: Int): Int {
        if (visitStamp[cell] == stamp || isBarrier(cell, playerId)) return tail
        visitStamp[cell] = stamp
        queue[tail] = cell
        return tail + 1
    }

    private fun captureRegion(size: Int, playerId: Int) {
        for (k in 0 until size) {
            val cell = queue[k]
            if (grid.owner[cell] != PlayerIds.NEUTRAL) result.stolenCells++
            grid.setOwner(cell, playerId)
            enclosedStamp[cell] = captureNumber
            result.enclosedCells++
        }
    }

    private fun nextStamp() {
        if (stamp == Int.MAX_VALUE) {
            visitStamp.fill(0)
            stamp = 0
        }
        stamp++
    }

    companion object {
        /** Half the width of the land a finished line leaves behind. */
        const val LINE_RADIUS = 1.6f

        /** Within this distance of the edge of the page, lines reach all the way to the edge. */
        private const val RIM_ZONE = 4f
        private const val RIM_RADIUS = 3.2f
    }
}

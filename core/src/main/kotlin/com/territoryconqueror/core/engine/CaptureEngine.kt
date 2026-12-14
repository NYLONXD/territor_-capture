package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.PlayerIds

/**
 * Territory capture using breadth-first flood fill.
 *
 * When a player closes a trail (re-enters their own territory):
 * 1. Every trail cell becomes the player's territory.
 * 2. The player's territory now acts as a barrier. Every connected region (4-neighbourhood) of
 *    the remaining cells is flood-filled. The board edge bounds regions too.
 * 3. Which regions are enclosed depends on the rule:
 *    - **Classic** ([captureEnemyTerritory] = false): a region that contains any opponent-owned
 *      cell is preserved; a region without opponent territory is captured.
 *    - **Capture enemy territory**: the single largest region is the open board and is preserved
 *      (ties: every region of that size); every other region is captured, rival land included.
 *      Rivals left without territory are eliminated by the World.
 * 4. Opponents whose exposed trail lies inside a captured region are reported in
 *    [Result.swallowedTrail] so the World can eliminate them.
 *
 * The cost is O(cells) per capture. All buffers are allocated once, and visited flags use a stamp counter
 * so they never need clearing. The engine is deterministic because it scans regions in index order.
 */
class CaptureEngine(
    private val grid: Grid,
    private val captureEnemyTerritory: Boolean = false,
) {

    /** Reused result object: read it immediately after [closeTrail], do not keep it. */
    class Result {
        var trailCellsConverted = 0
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
        val swallowedTrail = BooleanArray(PlayerIds.MAX)

        val cellsGained: Int get() = trailCellsConverted + enclosedCells

        internal fun reset() {
            trailCellsConverted = 0
            enclosedCells = 0
            stolenCells = 0
            regionsCaptured = 0
            regionsPreserved = 0
            swallowedTrail.fill(false)
        }
    }

    private val result = Result()
    private val visitStamp = IntArray(grid.cellCount)
    private var stamp = 0
    private val queue = IntArray(grid.cellCount)
    private var regionHasOpponent = false

    // Capture-enemy mode: regions are measured first, then all but the largest are captured.
    private val regionStart = if (captureEnemyTerritory) IntArray(grid.cellCount) else IntArray(0)
    private val regionSize = if (captureEnemyTerritory) IntArray(grid.cellCount) else IntArray(0)

    /**
     * Converts the trail and captures enclosed regions for [playerId].
     * @param originCell the cell where the loop was closed (only used for the ripple animation).
     * @param tick current simulation tick (animation timing).
     */
    fun closeTrail(playerId: Int, trail: IntArray, trailLength: Int, originCell: Int, tick: Int): Result {
        result.reset()
        val originX = grid.xOf(originCell)
        val originY = grid.yOf(originCell)

        // 1. The completed trail becomes permanent territory (visible immediately).
        for (k in 0 until trailLength) {
            val cell = trail[k]
            if (grid.trail[cell] == playerId) grid.setTrail(cell, PlayerIds.NONE)
            if (grid.owner[cell] != playerId) {
                grid.setOwner(cell, playerId, tick)
                result.trailCellsConverted++
            }
        }

        // 2-3. Flood-fill every region not owned by the player and capture the enclosed ones.
        if (captureEnemyTerritory) {
            captureAllButLargest(playerId, tick, originX, originY)
        } else {
            captureRegionsWithoutOpponents(playerId, tick, originX, originY)
        }
        return result
    }

    private fun captureRegionsWithoutOpponents(playerId: Int, tick: Int, originX: Int, originY: Int) {
        nextStamp()
        val owner = grid.owner
        for (start in 0 until grid.cellCount) {
            if (owner[start] == playerId || visitStamp[start] == stamp) continue
            val size = floodRegion(start, playerId)
            if (regionHasOpponent) {
                result.regionsPreserved++
            } else {
                captureRegion(size, playerId, tick, originX, originY)
                result.regionsCaptured++
            }
        }
    }

    private fun captureAllButLargest(playerId: Int, tick: Int, originX: Int, originY: Int) {
        // Pass 1: measure every region.
        nextStamp()
        val owner = grid.owner
        var regions = 0
        var largest = 0
        for (start in 0 until grid.cellCount) {
            if (owner[start] == playerId || visitStamp[start] == stamp) continue
            val size = floodRegion(start, playerId)
            regionStart[regions] = start
            regionSize[regions] = size
            regions++
            if (size > largest) largest = size
        }

        // Pass 2: capture all but the largest. Regions are separated by the player's own cells, so
        // capturing one never changes the shape of another, and re-flooding from its start
        // collects exactly the same cells.
        nextStamp()
        for (r in 0 until regions) {
            if (regionSize[r] == largest) {
                result.regionsPreserved++
                continue
            }
            val size = floodRegion(regionStart[r], playerId)
            captureRegion(size, playerId, tick, originX, originY)
            result.regionsCaptured++
        }
    }

    /** BFS from [start] over cells not owned by [playerId]. Region cells end up in queue[0 until size]. */
    private fun floodRegion(start: Int, playerId: Int): Int {
        val width = grid.width
        val height = grid.height
        val owner = grid.owner
        var head = 0
        var tail = 0
        var hasOpponent = false

        queue[tail++] = start
        visitStamp[start] = stamp
        while (head < tail) {
            val cell = queue[head++]
            val cellOwner = owner[cell]
            if (cellOwner != PlayerIds.NEUTRAL && cellOwner != playerId) hasOpponent = true
            val x = cell % width
            val y = cell / width
            if (x > 0) tail = visit(cell - 1, playerId, tail)
            if (x < width - 1) tail = visit(cell + 1, playerId, tail)
            if (y > 0) tail = visit(cell - width, playerId, tail)
            if (y < height - 1) tail = visit(cell + width, playerId, tail)
        }
        regionHasOpponent = hasOpponent
        return tail
    }

    private fun visit(cell: Int, playerId: Int, tail: Int): Int {
        if (grid.owner[cell] == playerId || visitStamp[cell] == stamp) return tail
        visitStamp[cell] = stamp
        queue[tail] = cell
        return tail + 1
    }

    private fun captureRegion(size: Int, playerId: Int, tick: Int, originX: Int, originY: Int) {
        for (k in 0 until size) {
            val cell = queue[k]
            val trailOwner = grid.trail[cell]
            if (trailOwner != PlayerIds.NONE && trailOwner != playerId) {
                result.swallowedTrail[trailOwner] = true
            }
            if (grid.owner[cell] != PlayerIds.NEUTRAL) result.stolenCells++
            grid.setOwner(cell, playerId, Reveal.tickFor(tick, cell, originX, originY, grid.width))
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
}

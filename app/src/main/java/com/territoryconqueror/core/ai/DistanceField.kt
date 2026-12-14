package com.territoryconqueror.core.ai

import com.territoryconqueror.core.model.Grid

/**
 * Multi-source BFS distance maps over the grid, reused between decisions (no allocation).
 *
 * - [computeHome]: steps from every cell to the nearest cell owned by a player, never passing
 *   through that player's own trail. The AI uses it to plan a safe way back.
 * - [computeFrontier]: steps from every cell to the nearest cell NOT owned by a player. Used to
 *   walk out of a large territory towards its border.
 */
class DistanceField(private val grid: Grid) {

    val distance = IntArray(grid.cellCount)
    private val queue = IntArray(grid.cellCount)

    fun computeHome(playerId: Int) {
        distance.fill(UNREACHABLE)
        var tail = 0
        for (cell in 0 until grid.cellCount) {
            if (grid.owner[cell] == playerId) {
                distance[cell] = 0
                queue[tail++] = cell
            }
        }
        expand(tail, blockedTrailOwner = playerId)
    }

    fun computeFrontier(playerId: Int) {
        distance.fill(UNREACHABLE)
        var tail = 0
        for (cell in 0 until grid.cellCount) {
            if (grid.owner[cell] != playerId) {
                distance[cell] = 0
                queue[tail++] = cell
            }
        }
        expand(tail, blockedTrailOwner = NO_BLOCK)
    }

    operator fun get(cell: Int): Int = distance[cell]

    private fun expand(initialTail: Int, blockedTrailOwner: Int) {
        val width = grid.width
        val height = grid.height
        var head = 0
        var tail = initialTail
        while (head < tail) {
            val cell = queue[head++]
            val next = distance[cell] + 1
            val x = cell % width
            val y = cell / width
            if (x > 0) tail = relax(cell - 1, next, tail, blockedTrailOwner)
            if (x < width - 1) tail = relax(cell + 1, next, tail, blockedTrailOwner)
            if (y > 0) tail = relax(cell - width, next, tail, blockedTrailOwner)
            if (y < height - 1) tail = relax(cell + width, next, tail, blockedTrailOwner)
        }
    }

    private fun relax(cell: Int, value: Int, tail: Int, blockedTrailOwner: Int): Int {
        if (distance[cell] != UNREACHABLE) return tail
        if (blockedTrailOwner != NO_BLOCK && grid.trail[cell] == blockedTrailOwner) return tail
        distance[cell] = value
        queue[tail] = cell
        return tail + 1
    }

    companion object {
        const val UNREACHABLE = Int.MAX_VALUE
        private const val NO_BLOCK = Int.MIN_VALUE
    }
}

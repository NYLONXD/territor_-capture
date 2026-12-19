package com.genoma.territoryconqueror.core.model

import com.genoma.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.genoma.territoryconqueror.core.model.PlayerIds.OUTSIDE
import kotlin.math.hypot

/**
 * Who owns which part of the round page.
 *
 * The page is a circle of diameter [size]. Players move freely over it with fractional positions;
 * ownership is kept on a fine grid of cells underneath, far smaller than a player. Nobody ever sees
 * those cells: the renderer draws smooth outlines around them
 * (see [com.genoma.territoryconqueror.core.geometry.TerritoryOutline]).
 *
 * The cell at (x, y) covers x..x+1 by y..y+1 and has the index `y * size + x`. [owner] holds a player
 * id, [PlayerIds.NEUTRAL], or [PlayerIds.OUTSIDE] for the corners beyond the circle.
 *
 * Always change ownership through [setOwner] so that the per-player counters stay correct.
 */
class Grid(val size: Int) {

    init {
        require(size > 0) { "The page must have a positive size" }
    }

    val cellCount: Int = size * size

    /** Centre of the page (the same for x and y). */
    val center: Float = size / 2f

    /** Radius of the page. */
    val radius: Float = size / 2f

    val owner = IntArray(cellCount)

    /** Number of cells inside the circle: what 100% means. */
    val playableCells: Int

    private val ownedCounts = IntArray(PlayerIds.MAX)

    /** Incremented on every ownership change. The renderer uses it to skip redundant work. */
    var version: Int = 0
        private set

    init {
        var inside = 0
        for (y in 0 until size) for (x in 0 until size) {
            val within = hypot(x + 0.5f - center, y + 0.5f - center) <= radius
            owner[y * size + x] = if (within) NEUTRAL else OUTSIDE
            if (within) inside++
        }
        playableCells = inside
    }

    /** Makes the whole page neutral again. */
    fun clear() {
        for (i in 0 until cellCount) if (owner[i] != OUTSIDE) owner[i] = NEUTRAL
        ownedCounts.fill(0)
        version++
    }

    fun index(x: Int, y: Int): Int = y * size + x
    fun xOf(index: Int): Int = index % size
    fun yOf(index: Int): Int = index / size

    /** True if the cell exists and lies inside the circle. */
    fun isInside(x: Int, y: Int): Boolean =
        x >= 0 && y >= 0 && x < size && y < size && owner[index(x, y)] != OUTSIDE

    /** Owner of the cell under a position; [PlayerIds.OUTSIDE] beyond the page. */
    fun ownerAt(x: Float, y: Float): Int {
        if (x < 0f || y < 0f || x >= size || y >= size) return OUTSIDE
        return owner[index(x.toInt(), y.toInt())]
    }

    /** Number of cells currently owned by [playerId]. O(1). */
    fun ownedCount(playerId: Int): Int = ownedCounts[playerId]

    /** Share of the page owned by [playerId], in percent (0..100). */
    fun ownedPercent(playerId: Int): Float = percentOf(ownedCounts[playerId])

    fun percentOf(cells: Int): Float = cells * 100f / playableCells

    /** Changes the owner of a cell. Cells outside the circle never change. */
    fun setOwner(index: Int, newOwner: Int) {
        val old = owner[index]
        if (old == newOwner || old == OUTSIDE) return
        if (old >= 0) ownedCounts[old]--
        if (newOwner >= 0) ownedCounts[newOwner]++
        owner[index] = newOwner
        version++
    }

    /** Recounts ownership from scratch (used by tests to validate the incremental counters). */
    fun recount(playerId: Int): Int = owner.count { it == playerId }

    companion object {
        /** "Never happened", for ticks that record when something last happened. */
        const val NEVER = Int.MIN_VALUE / 4
    }
}

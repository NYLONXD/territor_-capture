package com.territoryconqueror.core.model

import com.territoryconqueror.core.model.PlayerIds.NEUTRAL
import com.territoryconqueror.core.model.PlayerIds.NONE

/**
 * The game board: a fixed grid stored as parallel primitive arrays (no per-cell objects).
 *
 * A cell is addressed by `index = y * width + x`.
 *
 * - [owner]: territory ownership, a player id or [PlayerIds.NEUTRAL].
 * - [trail]: whose exposed trail covers the cell, a player id or [PlayerIds.NONE].
 * - [previousOwner] / [changeTick]: animation state. The renderer blends from the previous owner's
 *   colour to the new one starting at `changeTick`. The engine never reads these back.
 *
 * Always change ownership through [setOwner] so that the per-player counters stay correct.
 */
class Grid(val width: Int, val height: Int) {

    init {
        require(width > 0 && height > 0) { "Grid must have a positive size" }
    }

    val cellCount: Int = width * height

    val owner = IntArray(cellCount)
    val trail = IntArray(cellCount)
    val previousOwner = IntArray(cellCount)
    val changeTick = IntArray(cellCount)

    private val ownedCounts = IntArray(PlayerIds.COUNT)

    /** Incremented on every ownership or trail change. The renderer uses it to skip redundant work. */
    var version: Int = 0
        private set

    init {
        clear()
    }

    fun clear() {
        owner.fill(NEUTRAL)
        trail.fill(NONE)
        previousOwner.fill(NEUTRAL)
        changeTick.fill(NEVER)
        ownedCounts.fill(0)
        version++
    }

    fun index(x: Int, y: Int): Int = y * width + x
    fun xOf(index: Int): Int = index % width
    fun yOf(index: Int): Int = index / width

    fun inBounds(x: Int, y: Int): Boolean = x >= 0 && y >= 0 && x < width && y < height

    fun ownerAt(x: Int, y: Int): Int = owner[index(x, y)]
    fun trailAt(x: Int, y: Int): Int = trail[index(x, y)]

    /** Number of cells currently owned by [playerId]. O(1). */
    fun ownedCount(playerId: Int): Int = ownedCounts[playerId]

    /** Territory share of [playerId] in percent (0..100). */
    fun ownedPercent(playerId: Int): Float = ownedCounts[playerId] * 100f / cellCount

    /**
     * Changes the owner of a cell and records animation state.
     * @param visibleFromTick simulation tick at which the change should start animating.
     */
    fun setOwner(index: Int, newOwner: Int, visibleFromTick: Int) {
        val old = owner[index]
        if (old == newOwner) return
        if (old >= 0) ownedCounts[old]--
        if (newOwner >= 0) ownedCounts[newOwner]++
        owner[index] = newOwner
        previousOwner[index] = old
        changeTick[index] = visibleFromTick
        version++
    }

    fun setTrail(index: Int, playerId: Int) {
        if (trail[index] == playerId) return
        trail[index] = playerId
        version++
    }

    /** Recounts ownership from scratch (used by tests to validate the incremental counters). */
    fun recount(playerId: Int): Int {
        var n = 0
        for (o in owner) if (o == playerId) n++
        return n
    }

    companion object {
        /** "Changed long ago": no animation pending. */
        const val NEVER = Int.MIN_VALUE / 4
    }
}

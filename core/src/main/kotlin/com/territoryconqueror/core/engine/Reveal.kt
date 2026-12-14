package com.territoryconqueror.core.engine

import kotlin.math.abs
import kotlin.math.min

/**
 * Timing of cosmetic "ripple" animations. A cell that changes owner becomes visible a little
 * later the further it is from the origin of the change (for example the point where a loop was closed).
 * This only feeds [com.territoryconqueror.core.model.Grid.changeTick]. Game rules never read it.
 */
internal object Reveal {
    const val MAX_DELAY_TICKS = 48

    fun tickFor(nowTick: Int, cell: Int, originX: Int, originY: Int, width: Int): Int {
        val distance = abs(cell % width - originX) + abs(cell / width - originY)
        return nowTick + min(MAX_DELAY_TICKS, distance * 3 / 5)
    }
}

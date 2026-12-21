package com.genoma.territoryconqueror.game.render

/** Arithmetic for patterns that repeat across the board (falling leaves). */
internal object Drifting {

    /**
     * A pattern repeats every [period] cells, and one of its copies is at [position]. Returns the
     * copy that comes first at or after [start], so drawing from there across the view, a [period]
     * at a time, finds every copy on screen.
     */
    fun firstCopy(position: Float, start: Float, period: Float): Float {
        val offset = (position - start) % period
        return start + if (offset < 0f) offset + period else offset
    }
}

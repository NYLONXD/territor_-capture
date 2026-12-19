package com.genoma.territoryconqueror.core.layout

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Which part of the page is on screen. It glides towards what it is told to look at: usually the
 * player it follows, or the whole page before a match, after it, and while watching.
 *
 * Positions are in board cells; [scale] is how many pixels one cell takes.
 */
class ArenaCamera {
    var x: Float = 0f
        private set
    var y: Float = 0f
        private set
    var scale: Float = 1f
        private set

    var viewWidth: Float = 0f
        private set
    var viewHeight: Float = 0f
        private set
    private var placed = false

    /** The next move jumps straight to its target (a new match, a new screen size). */
    fun reset() {
        placed = false
    }

    fun setView(width: Float, height: Float) {
        if (width == viewWidth && height == viewHeight) return
        viewWidth = width
        viewHeight = height
        placed = false
    }

    /**
     * Glides towards (targetX, targetY), showing [cellsAcross] cells along the shorter side of the
     * screen.
     * @param dt seconds since the last call.
     * @param quickness how fast the gap closes: after 1/quickness seconds about a third is left.
     */
    fun moveTowards(targetX: Float, targetY: Float, cellsAcross: Float, dt: Float, quickness: Float) {
        val targetScale = min(viewWidth, viewHeight) / max(1f, cellsAcross)
        val k = if (placed) 1f - exp(-max(0f, dt) * quickness) else 1f
        x += (targetX - x) * k
        y += (targetY - y) * k
        scale += (targetScale - scale) * k
        placed = true
    }

    fun screenX(boardX: Float): Float = (boardX - x) * scale + viewWidth / 2
    fun screenY(boardY: Float): Float = (boardY - y) * scale + viewHeight / 2

    companion object {
        /** Cells across the short side while playing with a small territory. */
        const val FOLLOW_CELLS = 84f
        private const val FOLLOW_CELLS_MAX = 116f

        /** The whole page, with a margin. */
        fun overviewCells(boardSize: Int): Float = boardSize * 1.1f

        /** The more you own, the further out the camera sits, so your land stays in sight. */
        fun followCells(ownedPercent: Float): Float =
            min(FOLLOW_CELLS_MAX, FOLLOW_CELLS + ownedPercent * 0.8f)
    }
}

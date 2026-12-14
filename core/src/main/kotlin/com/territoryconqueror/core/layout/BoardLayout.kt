package com.territoryconqueror.core.layout

import kotlin.math.max
import kotlin.math.min

/**
 * Where the board sits on screen. Computed identically by the renderer (game thread) and the
 * Compose HUD (UI thread) from the same inputs, so the two always line up.
 *
 * Landscape (the normal case): the board is centred with HUD panels on the left (score + joystick)
 * and right (timer + scoreboard). Portrait (only on large screens that ignore the orientation
 * lock): the panels go above and below instead.
 *
 * The cell size is a whole number of pixels so every tile edge is pixel-aligned and crisp.
 */
data class BoardLayout(
    val screenWidth: Int,
    val screenHeight: Int,
    val left: Int,
    val top: Int,
    val cellSize: Int,
    val columns: Int,
    val rows: Int,
    val isLandscape: Boolean,
) {
    val boardWidth: Int get() = cellSize * columns
    val boardHeight: Int get() = cellSize * rows
    val right: Int get() = left + boardWidth
    val bottom: Int get() = top + boardHeight

    /** Screen x of the centre of a (possibly fractional) column. */
    fun centerX(column: Float): Float = left + (column + 0.5f) * cellSize
    fun centerY(row: Float): Float = top + (row + 0.5f) * cellSize

    companion object {
        /** Minimum width (landscape) / height (portrait) reserved for each HUD panel. */
        const val MIN_PANEL_DP = 168f
        const val EDGE_MARGIN_DP = 12f

        fun compute(widthPx: Int, heightPx: Int, density: Float, columns: Int, rows: Int): BoardLayout {
            val landscape = widthPx >= heightPx
            val margin = (EDGE_MARGIN_DP * density).toInt()
            val panel = (MIN_PANEL_DP * density).toInt()
            val availableWidth = if (landscape) widthPx - 2 * panel else widthPx - 2 * margin
            val availableHeight = if (landscape) heightPx - 2 * margin else heightPx - 2 * panel
            val cell = max(1, min(availableWidth / columns, availableHeight / rows))
            val boardWidth = cell * columns
            val boardHeight = cell * rows
            return BoardLayout(
                screenWidth = widthPx,
                screenHeight = heightPx,
                left = (widthPx - boardWidth) / 2,
                top = (heightPx - boardHeight) / 2,
                cellSize = cell,
                columns = columns,
                rows = rows,
                isLandscape = landscape,
            )
        }
    }
}

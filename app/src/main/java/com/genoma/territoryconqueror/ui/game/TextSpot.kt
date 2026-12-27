package com.genoma.territoryconqueror.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds a free place on the screen for a line of text: as near to [Offset] `action` as it gets without
 * covering the player, the thumb or anything else in `avoid`. All in pixels.
 *
 * It keeps its place while that stays free and the action near, because the camera moves all the time
 * and words that move along are hard to read.
 */
internal class TextSpot {
    private var kept: Offset? = null

    /** How often the text had to move. */
    var moves = 0
        private set

    /** The top left corner for a text of [size] within [area]. */
    fun at(size: Size, area: Rect, action: Offset, avoid: List<Rect>): Offset {
        val best = find(size, area, action, avoid)
        val now = kept
        if (now != null) {
            val text = Rect(now, size)
            val tooFar = distance(text, action) > distance(Rect(best, size), action) + TOO_FAR * area.height
            if (isFree(text, area, avoid) && !tooFar) return now
            if (best != now) moves++
        }
        kept = best
        return best
    }

    companion object {
        private const val COLUMNS = 14
        private const val ROWS = 14

        /** The text moves once another place is nearer to the action by this share of the screen's height. */
        private const val TOO_FAR = 0.4f

        private fun distance(text: Rect, to: Offset): Float =
            hypot(to.x - to.x.coerceIn(text.left, text.right), to.y - to.y.coerceIn(text.top, text.bottom))

        fun isFree(text: Rect, area: Rect, avoid: List<Rect>): Boolean =
            text.left >= area.left - 0.5f && text.top >= area.top - 0.5f && text.right <= area.right + 0.5f && text.bottom <= area.bottom + 0.5f &&
                avoid.none { it.overlaps(text) }

        fun find(size: Size, area: Rect, action: Offset, avoid: List<Rect>): Offset {
            val roomX = (area.width - size.width).coerceAtLeast(0f)
            val roomY = (area.height - size.height).coerceAtLeast(0f)
            var best = area.topLeft
            var bestCost = Float.MAX_VALUE
            for (row in 0..ROWS) for (column in 0..COLUMNS) {
                val text = Rect(Offset(area.left + roomX * column / COLUMNS, area.top + roomY * row / ROWS), size)
                var covered = 0f
                for (other in avoid) {
                    if (!other.overlaps(text)) continue
                    val shared = other.intersect(text)
                    covered += shared.width * shared.height
                }
                // Near what it is about, and rather above or below it than at the far end of the line.
                val offCentre = text.center.x - action.x
                val cost = distance(text, action) + 0.15f * abs(offCentre) + covered * 100f
                if (cost < bestCost) {
                    bestCost = cost
                    best = text.topLeft
                }
            }
            return best
        }
    }
}

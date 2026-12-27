package com.genoma.territoryconqueror.game.render

/**
 * What to point out on the page, for the tutorial: an arrow, the way home, the player's own line. The
 * match fills it in, [GuidePainter] draws it, both on the game thread. Reused, so nothing is allocated
 * while playing. Positions are in board cells.
 */
class Guides {
    enum class Arrow {
        NONE,

        /** Over the border at ([Guides.arrowX], [Guides.arrowY]), pointing along [Guides.arrowAngle]. */
        OUT,

        /** Marks the spot ([Guides.arrowX], [Guides.arrowY]), from whichever side there is room. */
        AT,
    }

    var arrow = Arrow.NONE
    var arrowX = 0f
    var arrowY = 0f
    var arrowAngle = 0f

    /** A dotted curve from the player to their land: x and y of its start, its two handles and its end. */
    var showPath = false
    val path = FloatArray(8)

    /** The player's own line pulses, however far away the rival still is. */
    var alarm = false

    /** Larger and brighter: the hint was given before. */
    var strong = false

    /** The tick this hint started at: it pops up then. */
    var since = 0

    // --- Written by the renderer: where things are on the screen, in pixels ---

    var meX = 0f
    var meY = 0f

    /** Pixels per board cell. */
    var scale = 0f

    /** What the hint is about: the arrow's tip, else the end of the path, else the player. */
    var spotX = 0f
    var spotY = 0f

    fun clear() {
        arrow = Arrow.NONE
        showPath = false
        alarm = false
    }
}

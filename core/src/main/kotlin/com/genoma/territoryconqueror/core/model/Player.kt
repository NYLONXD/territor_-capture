package com.genoma.territoryconqueror.core.model

/**
 * Mutable state of one competitor. Owned and mutated only by the engine (World).
 *
 * [x] and [y] are the player's position in board cells, with fractions, and [heading] is the angle
 * they move in (see [Heading]). Players never stand still.
 */
class Player(
    val id: Int,
    val isHuman: Boolean,
) {
    // --- Movement ---------------------------------------------------------------------------
    var x: Float = 0f
    var y: Float = 0f
    var heading: Float = Heading.RIGHT

    /** Speed in cells per second. */
    var speed: Float = 25f
    var alive: Boolean = true

    // --- Where the player was at the start of the current tick (drawing interpolates from here) ---
    var prevX: Float = 0f
    var prevY: Float = 0f
    var prevHeading: Float = Heading.RIGHT

    // --- Trail -------------------------------------------------------------------------------
    /** The line drawn since leaving home. Empty while at home. */
    val trail = Trail()

    val hasTrail: Boolean get() = trail.size > 0

    // --- Match statistics ---------------------------------------------------------------------
    /** Total cells gained through completed trails during this match. */
    var capturedCells: Int = 0
    var peakCells: Int = 0
    var eliminations: Int = 0
    var eliminatedBy: Int = PlayerIds.NONE
    var eliminatedAtTick: Int = Grid.NEVER
    var cellsAtElimination: Int = 0

    /** Tick of the last trail invalidation (used for a visual flash). */
    var lastTrailBreakTick: Int = Grid.NEVER

    // --- Engine internal ----------------------------------------------------------------------
    internal var hitOwnTrail: Boolean = false

    /** The current trail is long enough to count (and was announced as an event). */
    internal var trailAnnounced: Boolean = false
}

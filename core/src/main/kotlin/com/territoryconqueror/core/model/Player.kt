package com.territoryconqueror.core.model

/**
 * Mutable state of one competitor. Owned and mutated only by the engine (World).
 *
 * Position model: the player is logically at cell ([x], [y]), the last cell centre it reached,
 * and is [progress] of the way (0 ≤ progress < 1) towards the next cell in [direction].
 * The continuous position used for drawing is `x + direction.dx * progress`.
 */
class Player(
    val id: Int,
    val isHuman: Boolean,
    cellCapacity: Int,
) {
    // --- Movement ---------------------------------------------------------------------------
    var x: Int = 0
    var y: Int = 0
    var direction: Direction = Direction.RIGHT
    var progress: Float = 0f

    /** Speed in cells per second. */
    var speed: Float = 7f

    /** False while the player is stopped against the board edge. */
    var isMoving: Boolean = true
    var alive: Boolean = true

    // --- Interpolation (continuous position at the start of the current tick) ----------------
    var prevRenderX: Float = 0f
    var prevRenderY: Float = 0f

    val renderX: Float get() = x + direction.dx * progress
    val renderY: Float get() = y + direction.dy * progress

    // --- Trail -------------------------------------------------------------------------------
    /** Ordered cell indices of the current exposed trail. Only the first [trailLength] are valid. */
    val trail = IntArray(cellCapacity)
    var trailLength: Int = 0

    /** Own cell the trail left from, or -1. Used to draw the trail from the territory edge. */
    var trailAnchor: Int = -1

    val hasTrail: Boolean get() = trailLength > 0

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

    // --- Per-tick scratch flags (engine internal) ----------------------------------------------
    internal var enteredCell: Boolean = false
    internal var hitOwnTrail: Boolean = false
}

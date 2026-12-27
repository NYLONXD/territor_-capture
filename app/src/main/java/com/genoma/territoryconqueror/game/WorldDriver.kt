package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.game.render.Guides

/**
 * Moves a [World] forward in real time for the [GameLoop]. All methods run on the game thread.
 *
 * - [LocalDriver]: solo play, simulates the world on the phone.
 * - [com.genoma.territoryconqueror.tutorial.TutorialMatch]: the tutorial, solo play with a script.
 * - [NetworkDriver]: online play, mirrors the server's world from snapshots.
 */
interface WorldDriver {
    val world: World

    /** Display names, indexed by player id. */
    val names: List<String>

    /** Character ids, indexed by player id. */
    val characters: List<String>

    /** The player this phone controls (highlighted head, danger pulse, sounds, result). */
    val localPlayerId: Int

    /** Whether pausing stops time. Online matches keep running for everyone else. */
    val canPause: Boolean

    /** Advances by [dtSeconds] of real time and adds what happened to [events]. */
    fun advance(dtSeconds: Double, events: MutableList<GameEvent>)

    /** Interpolation between the previous and the current state (0..1), for positions. */
    val alpha: Float

    /** Fractional tick for animations. */
    val now: Float

    /** True once nothing will change any more (finished, and the last animations have played). */
    val settled: Boolean

    /** Arrows and marks to draw on the page. Only the tutorial has them. */
    val guides: Guides? get() = null
}

/** Cuts real time into steps of 1/60 s with an accumulator, so speed is identical at any frame rate. */
internal class FixedSteps(ticksPerSecond: Int) {
    private val stepSeconds = 1.0 / ticksPerSecond
    private var accumulator = 0.0

    /** How far time is into the next step (0..1). */
    var alpha: Float = 0f
        private set

    /** The steps due after another [dtSeconds]. */
    fun take(dtSeconds: Double): Int {
        accumulator += dtSeconds
        var steps = 0
        while (accumulator >= stepSeconds && steps < MAX_STEPS_PER_FRAME) {
            accumulator -= stepSeconds
            steps++
        }
        if (steps == MAX_STEPS_PER_FRAME) accumulator = 0.0 // far behind: drop time instead of spiralling
        alpha = (accumulator / stepSeconds).toFloat()
        return steps
    }

    private companion object {
        const val MAX_STEPS_PER_FRAME = 8
    }
}

/** Solo play: the match is simulated on the phone, in [FixedSteps]. */
class LocalDriver(
    override val world: World,
    override val names: List<String>,
    override val characters: List<String>,
) : WorldDriver {
    override val localPlayerId: Int = PlayerIds.HUMAN
    override val canPause: Boolean = true

    private val steps = FixedSteps(world.config.ticksPerSecond)

    override val alpha: Float get() = steps.alpha

    override val now: Float get() = world.tick + alpha

    override fun advance(dtSeconds: Double, events: MutableList<GameEvent>) {
        repeat(steps.take(dtSeconds)) { world.step() }
        world.drainEventsTo(events)
    }

    override val settled: Boolean
        get() = world.phase == MatchPhase.FINISHED && world.tick - world.finishedAtTick > IDLE_AFTER_FINISH_TICKS

    private companion object {
        const val IDLE_AFTER_FINISH_TICKS = 150
    }
}

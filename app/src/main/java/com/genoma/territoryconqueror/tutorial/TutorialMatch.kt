package com.genoma.territoryconqueror.tutorial

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.game.FixedSteps
import com.genoma.territoryconqueror.game.WorldDriver
import com.genoma.territoryconqueror.game.render.Guides
import kotlin.math.hypot
import kotlin.math.pow

/** What the tutorial teaches, in this order. */
enum class TutorialStep { MOVE, DRAW, CAPTURE, KNOCK_OUT, DANGER, FINISH }

/**
 * The one thing the player is asked to do right now. Mostly there is one per step, but a step that
 * needs a line first asks for that.
 */
enum class TutorialCue {
    /** Drag to move. */
    DRAG,

    /** Walk out of your land. */
    LEAVE,

    /** Close the loop. */
    RETURN,

    /** Cross the rival's line. */
    CUT,

    /** Get home before the rival reaches your line. */
    PROTECT,
}

/** Something to celebrate between two steps. */
enum class TutorialCheer { CAPTURED, KNOCKED_OUT, SAFE }

/** What the screen shows. A new one is only made when something changes. */
data class TutorialState(
    val step: TutorialStep = TutorialStep.MOVE,
    /** Null while celebrating, after being knocked out, and at the end. */
    val cue: TutorialCue? = TutorialCue.DRAG,
    /** How often the hint has been repeated for lack of progress: from 1 on, show it stronger. */
    val hint: Int = 0,
    val cheer: TutorialCheer? = null,
    /** With [TutorialCheer.CAPTURED]: the land the loop really gained, in percent of the page. */
    val gainedPercent: Float = 0f,
)

/**
 * The first match's tutorial: six steps on a [PracticeArena], each done only once the player has done
 * it. It is a [WorldDriver] like any match, so the game loop, renderer, controls and sounds are the
 * real ones.
 *
 * The player can't lose: whoever is knocked out is back home a moment later, with their land, for the
 * same step. And it never says that a match has finished, so nothing is ever recorded.
 */
class TutorialMatch(
    input: HeadingInput,
    override val names: List<String>,
    override val characters: List<String>,
) : WorldDriver {

    private val arena = PracticeArena(input, characters)
    private val steps = FixedSteps(arena.world.config.ticksPerSecond)
    private val tickSeconds = 1f / arena.world.config.ticksPerSecond
    private val tickEvents = ArrayList<GameEvent>()

    override val world: World get() = arena.world
    override val localPlayerId: Int = PlayerIds.HUMAN
    override val canPause: Boolean = true
    override val alpha: Float get() = steps.alpha
    override val now: Float get() = world.tick + steps.alpha
    override val settled: Boolean = false
    override val guides = Guides()
    private val planner = GuidePlanner(guides)

    /** The player stands still and waits for a first touch. */
    val waiting: Boolean get() = arena.waiting

    /** What to show now. Read it on the game thread. */
    var state = TutorialState()
        private set

    /** Seconds spent in this step. */
    private var inStep = 0f

    /** Seconds since the hint was last played. */
    private var sinceHint = 0f

    /** Seconds left of a celebration, of being knocked out, of the rival standing at home. */
    private var cheerLeft = 0f
    private var respawnIn = 0f
    private var restLeft = 0f

    /** How often the player was knocked out in this step. */
    private var knockouts = 0

    /** This step's rival has been on the page. */
    private var rivalCame = false

    // What the arrows were last placed for.
    private var pointedAt: TutorialCue? = null
    private var pointedHint = 0
    private var pointedWorld: World? = null

    // What this tick's events said.
    private var closedLoop = false
    private var cellsGained = 0
    private var rivalOut = false

    override fun advance(dtSeconds: Double, events: MutableList<GameEvent>) {
        repeat(steps.take(dtSeconds)) { tick(events) }
    }

    private fun tick(events: MutableList<GameEvent>) {
        arena.step()
        listen(events)
        when {
            respawnIn > 0f -> {
                respawnIn -= tickSeconds
                if (respawnIn <= 0f) {
                    arena.restart()
                    begin(state.step)
                }
            }

            !arena.me.alive || world.phase == MatchPhase.FINISHED -> {
                respawnIn = TutorialConfig.RESPAWN_SECONDS
                knockouts++
                state = TutorialState(state.step, cue = null)
            }

            cheerLeft > 0f -> {
                cheerLeft -= tickSeconds
                if (cheerLeft <= 0f) begin(TutorialStep.entries[state.step.ordinal + 1])
            }

            state.step != TutorialStep.FINISH -> teach()
        }
        point()
    }

    /** Puts the arrows where this moment's request needs them. */
    private fun point() {
        if (state.cue != pointedAt || state.hint != pointedHint || world !== pointedWorld) {
            if (state.cue != pointedAt || world !== pointedWorld) planner.reset()
            pointedAt = state.cue
            pointedHint = state.hint
            pointedWorld = world
            guides.since = world.tick
            guides.strong = state.hint > 0
        }
        guides.alarm = state.cue == TutorialCue.PROTECT
        when (state.cue) {
            TutorialCue.LEAVE -> planner.leave(world, arena.me)
            TutorialCue.RETURN, TutorialCue.PROTECT -> planner.comeHome(world, arena.me)
            TutorialCue.CUT -> planner.mark(arena.me, arena.rival)
            TutorialCue.DRAG, null -> guides.clear()
        }
    }

    /** Passes this tick's events on to the sounds, except the end of a match: practice has none. */
    private fun listen(events: MutableList<GameEvent>) {
        closedLoop = false
        cellsGained = 0
        rivalOut = false
        world.drainEventsTo(tickEvents)
        for (event in tickEvents) {
            when (event) {
                is GameEvent.TrailCompleted -> if (event.playerId == PlayerIds.HUMAN) closedLoop = true
                is GameEvent.TerritoryCaptured -> if (event.playerId == PlayerIds.HUMAN) cellsGained += event.cellsGained
                is GameEvent.PlayerEliminated -> if (event.playerId == PlayerIds.AI_ONE && event.byPlayerId == PlayerIds.HUMAN) rivalOut = true
                is GameEvent.MatchFinished -> continue
                else -> Unit
            }
            events.add(event)
        }
        tickEvents.clear()
    }

    private fun begin(step: TutorialStep) {
        if (step != state.step) knockouts = 0
        inStep = 0f
        sinceHint = 0f
        rivalCame = false
        arena.hideRival()
        if (step == TutorialStep.FINISH) arena.stop()
        val cue = when (step) {
            TutorialStep.MOVE -> TutorialCue.DRAG
            TutorialStep.DRAW, TutorialStep.DANGER -> TutorialCue.LEAVE
            TutorialStep.CAPTURE -> TutorialCue.RETURN
            TutorialStep.KNOCK_OUT -> TutorialCue.CUT
            TutorialStep.FINISH -> null
        }
        state = TutorialState(step, cue)
    }

    private fun teach() {
        val me = arena.me
        val outside = me.trail.size >= TutorialConfig.LINE_CELLS
        // Before the first touch, no step has really begun.
        if (!arena.waiting) inStep += tickSeconds
        sinceHint += tickSeconds
        when (state.step) {
            TutorialStep.MOVE -> if (inStep >= TutorialConfig.MOVE_SECONDS) begin(TutorialStep.DRAW)

            TutorialStep.DRAW -> if (outside && inStep >= TutorialConfig.READ_SECONDS) begin(TutorialStep.CAPTURE)

            TutorialStep.CAPTURE -> when {
                closedLoop && cellsGained > 0 -> cheer(TutorialCheer.CAPTURED, world.grid.percentOf(cellsGained))
                me.hasTrail -> ask(TutorialCue.RETURN)
                else -> ask(TutorialCue.LEAVE) // home again without a loop
            }

            TutorialStep.KNOCK_OUT -> if (rivalOut) cheer(TutorialCheer.KNOCKED_OUT) else walkRounds()

            TutorialStep.DANGER -> when {
                !rivalCame -> if (me.trail.size >= TutorialConfig.Hunter.AFTER_CELLS) {
                    val (x, y) = RivalPlanner.ambush(world.grid, me.x, me.y, me.heading, me.trail, arena.homeX, arena.homeY)
                    val speed = TutorialConfig.Hunter.SPEED * TutorialConfig.Hunter.SLOWER_EACH_TRY.pow(knockouts)
                    arena.sendHunter(x, y, speed.coerceAtLeast(TutorialConfig.Hunter.SLOWEST))
                    rivalCame = true
                    ask(TutorialCue.PROTECT)
                }

                !me.hasTrail -> {
                    arena.hideRival()
                    cheer(TutorialCheer.SAFE)
                }

                // Knocked out on the way? Then only the way home is left.
                else -> ask(if (arena.rival.alive) TutorialCue.PROTECT else TutorialCue.RETURN)
            }

            TutorialStep.FINISH -> Unit
        }
        if (state.cue != null && sinceHint >= TutorialConfig.HINT_SECONDS) {
            sinceHint = 0f
            state = state.copy(hint = state.hint + 1)
        }
    }

    /** The rival walks round after round in front of the player until its line is cut. */
    private fun walkRounds() {
        val me = arena.me
        when {
            !arena.rival.alive -> {
                arena.sendOnRound(RivalPlanner.round(world.grid, me.x, me.y))
                restLeft = TutorialConfig.Target.REST_SECONDS
            }

            restLeft > 0f -> {
                restLeft -= tickSeconds
                if (restLeft <= 0f) arena.setOff()
            }

            arena.rivalIsBack -> {
                val away = hypot(me.x - arena.rivalHomeX, me.y - arena.rivalHomeY)
                val again = if (away < TutorialConfig.Target.NEAR || away > TutorialConfig.Target.FAR) {
                    null // too close or out of sight: it moves
                } else {
                    RivalPlanner.roundFrom(world.grid, arena.rivalHomeX, arena.rivalHomeY, me.x, me.y)
                }
                if (again != null) arena.sendAgain(again) else arena.sendOnRound(RivalPlanner.round(world.grid, me.x, me.y))
                restLeft = TutorialConfig.Target.REST_SECONDS
            }
        }
    }

    private fun ask(cue: TutorialCue) {
        if (cue == state.cue) return
        sinceHint = 0f
        state = state.copy(cue = cue, hint = 0)
    }

    private fun cheer(cheer: TutorialCheer, gainedPercent: Float = 0f) {
        cheerLeft = TutorialConfig.CHEER_SECONDS
        state = TutorialState(state.step, cue = null, cheer = cheer, gainedPercent = gainedPercent)
    }
}

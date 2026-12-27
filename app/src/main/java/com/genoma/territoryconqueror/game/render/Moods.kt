package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * How each character feels and moves: leaning into a turn, happy about new land, scared for its line,
 * wearing the crown. It only watches the world, and only [HeadPainter] reads it.
 *
 * Arrays are indexed by player id and reused: nothing is allocated per frame.
 */
internal class Moods {

    /** How hard each one is turning, as the degrees it leans: positive is clockwise on screen. */
    val turn = FloatArray(PlayerIds.MAX)

    /** 0 = calm, 1 = a rival is about to touch their line. */
    val fear = FloatArray(PlayerIds.MAX)

    /** Who wears the crown, or [PlayerIds.NONE], and for how many seconds. */
    var leader = PlayerIds.NONE
        private set
    var leaderFor = 0f
        private set

    private val happyLeft = FloatArray(PlayerIds.MAX)
    private val happyTime = FloatArray(PlayerIds.MAX)
    private val lastHeading = FloatArray(PlayerIds.MAX)
    private val seenCells = IntArray(PlayerIds.MAX)
    private val land = FloatArray(PlayerIds.MAX)

    fun reset(world: World) {
        turn.fill(0f)
        fear.fill(0f)
        happyLeft.fill(0f)
        leader = PlayerIds.NONE
        leaderFor = 0f
        for (p in world.players) {
            lastHeading[p.id] = p.heading
            seenCells[p.id] = p.capturedCells
        }
    }

    fun happy(id: Int): Boolean = happyLeft[id] > 0f

    /** Hopping for joy: 0 on the ground, 1 at the top of the first hop. */
    fun hop(id: Int): Float {
        if (!happy(id)) return 0f
        val t = 1f - happyLeft[id] / happyTime[id]
        return abs(sin(t * Characters.HOPS * PI.toFloat())) * (1f - t)
    }

    /**
     * @param seconds since the last frame.
     * @param rivalDistance how far the nearest rival is from each player's line, in cells.
     */
    fun update(world: World, alpha: Float, seconds: Float, rivalDistance: FloatArray) {
        if (seconds <= 0f) return // paused
        val turnEase = 1f - exp(-seconds * Characters.LEAN_QUICKNESS)
        val fearEase = 1f - exp(-seconds * Characters.FEAR_QUICKNESS)
        for (p in world.players) {
            val id = p.id
            val heading = shownHeading(p, alpha)
            val degrees = Heading.delta(lastHeading[id], heading) / seconds * Characters.LEAN_PER_TURN
            lastHeading[id] = heading
            turn[id] += (degrees.coerceIn(-Characters.LEAN_MAX, Characters.LEAN_MAX) - turn[id]) * turnEase
            fear[id] += (fearAt(rivalDistance[id]) - fear[id]) * fearEase
            happyLeft[id] = (happyLeft[id] - seconds).coerceAtLeast(0f)
            noticeCapture(p, world.grid)
            land[id] = if (p.alive) world.grid.ownedPercent(id) else -1f
        }
        leaderFor += seconds
        val now = pickLeader(land, world.players.size, leader)
        if (now != leader) {
            leader = now
            leaderFor = 0f
        }
    }

    private fun noticeCapture(p: Player, grid: Grid) {
        val percent = grid.percentOf(p.capturedCells - seenCells[p.id])
        seenCells[p.id] = p.capturedCells
        if (!p.alive || percent < Capture.MIN_PERCENT) return
        happyTime[p.id] = EffectsConfig.between(Characters.HAPPY_SECONDS_SMALL, Characters.HAPPY_SECONDS_BIG, Capture.strength(percent))
        happyLeft[p.id] = happyTime[p.id]
    }
}

/** The direction [p] is drawn facing, between two simulation steps. */
internal fun shownHeading(p: Player, alpha: Float): Float = p.prevHeading + Heading.delta(p.prevHeading, p.heading) * alpha

/** 0 with the nearest rival far from the line, 1 when they are almost on it. */
internal fun fearAt(distance: Float): Float =
    ((Characters.SCARED_AT - distance) / (Characters.SCARED_AT - Characters.TERRIFIED_AT)).coerceIn(0f, 1f)

/**
 * Which way a clockwise turn tips an upright character that is going towards [heading]: 1 is
 * clockwise, -1 the other way. It leans to the inside of the curve, as a runner does.
 */
internal fun leanDirection(heading: Float): Float {
    val across = cos(heading)
    val down = sin(heading)
    return across * across - down * abs(down)
}

/** 1 = open, 0 = closed: a quick blink every few seconds, never two characters at once for long. */
internal fun openEyes(seconds: Float, id: Int): Float {
    val every = Characters.BLINK_EVERY_SECONDS + id * 0.41f
    val t = (seconds + id * 1.3f + 1f) % every
    return if (t >= Characters.BLINK_SECONDS) 1f else abs(2f * t / Characters.BLINK_SECONDS - 1f)
}

/**
 * Who wears the crown: whoever has the most [land] (in percent, below 0 for players who are out). It
 * only moves for a clear lead, so it does not jump to and fro between two who are level; and when
 * nobody leads clearly, as at the start of a match, nobody wears it.
 */
internal fun pickLeader(land: FloatArray, players: Int, current: Int): Int {
    var best = PlayerIds.NONE
    var second = 0f
    for (id in 0 until players) {
        if (land[id] < 0f) continue
        if (best == PlayerIds.NONE || land[id] > land[best]) {
            if (best != PlayerIds.NONE) second = land[best]
            best = id
        } else if (land[id] > second) {
            second = land[id]
        }
    }
    if (best == PlayerIds.NONE || best == current) return best
    val wearsIt = current != PlayerIds.NONE && land[current] >= 0f
    val toBeat = if (wearsIt) land[current] else second
    return when {
        land[best] >= toBeat + Characters.CLEAR_LEAD_PERCENT -> best
        wearsIt -> current
        else -> PlayerIds.NONE
    }
}

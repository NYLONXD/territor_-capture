package com.genoma.territoryconqueror.core.ai

import com.genoma.territoryconqueror.core.engine.Geometry
import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Trail
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Rule-based AI opponent. It only *chooses a heading*. Movement and rules are applied by the
 * [World] exactly as for the human. It thinks ten times a second and keeps its heading in between.
 *
 * States:
 * - [Mode.EXPLORE]: at home, wander briefly, then plan a sortie (or walk towards the border).
 * - [Mode.CAPTURE]: follow a planned loop: out, around a curve, and back.
 * - [Mode.RETURN]:  head home by the [HomeField] (never through its own trail).
 * - [Mode.ESCAPE]:  like RETURN, triggered when an enemy could reach the trail before we get home.
 * - [Mode.ATTACK]:  chase a nearby exposed enemy trail.
 *
 * Before turning it checks that the way ahead does not cross its own trail, and bears off if it does.
 */
class AiController(
    private val playerId: Int,
    private val profile: AiProfile,
    seed: Long,
) : Steering {

    enum class Mode { EXPLORE, CAPTURE, RETURN, ESCAPE, ATTACK }

    var mode: Mode = Mode.EXPLORE
        private set

    private val random = Random(seed)
    private var homeField: HomeField? = null

    private var nextDecisionTick = 0
    private var heading = Heading.NONE

    // Current sortie plan: a curve of waypoints outside the territory.
    private val waypointX = FloatArray(WAYPOINTS)
    private val waypointY = FloatArray(WAYPOINTS)
    private var waypointIndex = 0
    private var plannedLength = 0f
    private var decisionsAtHome = 0
    private var wasOutside = false
    private var restDecisions = 0
    private var victimId = PlayerIds.NONE

    // The closest point of a trail, filled by nearestTrailPoint.
    private var foundX = 0f
    private var foundY = 0f

    override fun desiredHeading(world: World, player: Player): Float {
        if (world.tick >= nextDecisionTick) {
            nextDecisionTick = world.tick + world.config.ticksPerSecond / DECISIONS_PER_SECOND
            val wanted = if (world.grid.ownerAt(player.x, player.y) == playerId) {
                decideAtHome(world, player)
            } else {
                decideOutside(world, player)
            }
            heading = if (wanted.isNaN()) wanted else avoidOwnTrail(player, wanted)
        }
        return heading
    }

    // ---------------------------------------------------------------------------------------------
    // At home
    // ---------------------------------------------------------------------------------------------

    private fun decideAtHome(world: World, me: Player): Float {
        if ((wasOutside && mode != Mode.ATTACK) || mode == Mode.RETURN || mode == Mode.ESCAPE) {
            // A sortie just ended: take a short, random breather before the next one.
            mode = Mode.EXPLORE
            restDecisions = random.nextInt(profile.maxRestDecisions + 1)
        }
        wasOutside = false

        if (mode == Mode.ATTACK && !victimHasTrail(world)) mode = Mode.EXPLORE
        if (mode != Mode.ATTACK) considerAttack(world, me)
        if (mode == Mode.ATTACK) {
            val chase = chase(world, me)
            if (!chase.isNaN()) return chase
            mode = Mode.EXPLORE
        }

        // The plan went stale (it should have left home by now): make a new one.
        if (mode == Mode.CAPTURE && ++decisionsAtHome > MAX_DECISIONS_AT_HOME) mode = Mode.EXPLORE

        if (mode == Mode.EXPLORE) {
            if (restDecisions > 0) {
                restDecisions--
                return wanderInside(world, me)
            }
            val exit = planSortie(world, me)
            if (mode != Mode.CAPTURE) return exit // no good exit nearby: walk towards the border
        }
        val next = followPlan(me)
        if (next.isNaN()) mode = Mode.EXPLORE // every waypoint already lies behind us
        return next
    }

    private fun wanderInside(world: World, me: Player): Float {
        for (attempt in 0 until 6) {
            val h = me.heading + (random.nextFloat() - 0.5f) * (0.6f + attempt * 0.9f)
            if (world.grid.ownerAt(me.x + cos(h) * WANDER_LOOK, me.y + sin(h) * WANDER_LOOK) == playerId) {
                return Heading.normalize(h)
            }
        }
        return Heading.of(world.grid.center - me.x, world.grid.center - me.y)
    }

    /**
     * Picks the best loop to draw, starting from an exit straight ahead in one of twelve
     * directions. The score is the value of the land gained divided by the risk (trail length),
     * reduced near enemies, with a little randomness so the AI does not repeat itself.
     *
     * Switches to [Mode.CAPTURE] if a plan was made. Otherwise returns the heading of the closest
     * exit, for walking towards the border.
     */
    private fun planSortie(world: World, me: Player): Float {
        val grid = world.grid
        var bestScore = 0f
        var closestExit = Float.MAX_VALUE
        var exitHeading = Heading.NONE
        val offset = random.nextFloat() * STEP_ANGLE

        for (k in 0 until EXIT_DIRECTIONS) {
            val h = offset + k * STEP_ANGLE
            val outX = cos(h)
            val outY = sin(h)
            var distance = 0f
            while (grid.ownerAt(me.x + outX * distance, me.y + outY * distance) == playerId) distance += 2f
            val exitX = me.x + outX * distance
            val exitY = me.y + outY * distance
            if (hypot(exitX - grid.center, exitY - grid.center) > world.maxRadius - 4f) continue // the rim
            if (distance < closestExit) {
                closestExit = distance
                exitHeading = h
            }
            if (distance > profile.maxExitDistance) continue

            for (side in -1..1 step 2) {
                val sideX = -outY * side
                val sideY = outX * side
                val depth = between(profile.minDepth, profile.maxDepth)
                val width = between(profile.minWidth, profile.maxWidth)
                val length = depth * 2 + width
                val score = scoreSortie(world, exitX, exitY, outX, outY, sideX, sideY, depth, width, length, distance)
                if (score <= bestScore) continue
                bestScore = score
                // A rounded loop: out, over the top, and back down beside the way out.
                waypoint(world, 0, exitX + outX * depth * 0.6f, exitY + outY * depth * 0.6f)
                waypoint(world, 1, exitX + outX * depth + sideX * width * 0.25f, exitY + outY * depth + sideY * width * 0.25f)
                waypoint(world, 2, exitX + outX * depth + sideX * width * 0.75f, exitY + outY * depth + sideY * width * 0.75f)
                waypoint(world, 3, exitX + outX * depth * 0.6f + sideX * width, exitY + outY * depth * 0.6f + sideY * width)
                plannedLength = length
            }
        }
        if (bestScore <= 0f) return if (exitHeading.isNaN()) wanderInside(world, me) else Heading.normalize(exitHeading)

        waypointIndex = 0
        decisionsAtHome = 0
        mode = Mode.CAPTURE
        return Heading.NONE
    }

    /** Stores a waypoint, pulled back onto the page if it lies beyond the edge. */
    private fun waypoint(world: World, index: Int, x: Float, y: Float) {
        val c = world.grid.center
        val r = hypot(x - c, y - c)
        val pull = min(1f, (world.maxRadius - 1f) / max(r, 1f))
        waypointX[index] = c + (x - c) * pull
        waypointY[index] = c + (y - c) * pull
    }

    private fun scoreSortie(
        world: World,
        exitX: Float, exitY: Float,
        outX: Float, outY: Float,
        sideX: Float, sideY: Float,
        depth: Float, width: Float,
        length: Float, exitDistance: Float,
    ): Float {
        val enemyValue = if (world.config.captureEnemyTerritory) profile.stealLandValue else 0f
        var value = 0f
        var a = SAMPLE / 2
        while (a < depth) {
            var b = SAMPLE / 2
            while (b < width) {
                val owner = world.grid.ownerAt(exitX + outX * a + sideX * b, exitY + outY * a + sideY * b)
                if (owner == PlayerIds.NEUTRAL) value += 1f else if (owner >= 0 && owner != playerId) value += enemyValue
                b += SAMPLE
            }
            a += SAMPLE
        }
        if (value <= 0f) return 0f
        var score = value * SAMPLE * SAMPLE / (length + exitDistance * 0.5f)

        val midX = exitX + outX * depth / 2 + sideX * width / 2
        val midY = exitY + outY * depth / 2 + sideY * width / 2
        var threat = Float.MAX_VALUE
        for (e in world.players) {
            if (e.id != playerId && e.alive) threat = min(threat, hypot(e.x - midX, e.y - midY))
        }
        if (threat < length) score *= max(0.15f, threat / length)
        return score * (0.8f + random.nextFloat() * 0.4f)
    }

    // ---------------------------------------------------------------------------------------------
    // Outside
    // ---------------------------------------------------------------------------------------------

    private fun decideOutside(world: World, me: Player): Float {
        wasOutside = true
        val home = homeField ?: HomeField(world.grid).also { homeField = it }
        home.compute(me)
        val drawn = me.trail.size * World.TRAIL_STEP

        if (mode != Mode.ESCAPE && random.nextFloat() < profile.threatAwareness) {
            if (nearestThreat(world, me) <= home.distance(me.x, me.y) + profile.safetyMargin) mode = Mode.ESCAPE
        }
        if (mode == Mode.EXPLORE) mode = Mode.RETURN // e.g. the land under us was stolen
        if ((mode == Mode.CAPTURE || mode == Mode.ATTACK) && drawn >= profile.maxTrailLength) mode = Mode.RETURN
        if (mode == Mode.CAPTURE && drawn > plannedLength * 1.4f + 10f) mode = Mode.RETURN
        if (mode == Mode.CAPTURE && drawn <= 10f) considerAttack(world, me)

        if (mode == Mode.CAPTURE) {
            val next = followPlan(me)
            if (!next.isNaN()) return next
            mode = Mode.RETURN
        }
        if (mode == Mode.ATTACK) {
            val chase = chase(world, me)
            if (!chase.isNaN()) return chase
            mode = Mode.RETURN
        }
        val way = home.heading(me.x, me.y)
        return if (way.isNaN()) Heading.of(world.grid.center - me.x, world.grid.center - me.y) else way
    }

    private fun followPlan(me: Player): Float {
        while (waypointIndex < WAYPOINTS) {
            val dx = waypointX[waypointIndex] - me.x
            val dy = waypointY[waypointIndex] - me.y
            if (hypot(dx, dy) > WAYPOINT_REACHED) return Heading.of(dx, dy)
            waypointIndex++
        }
        return Heading.NONE
    }

    /** Smallest (speed-adjusted) distance from any enemy to our exposed trail. */
    private fun nearestThreat(world: World, me: Player): Float {
        var best = Float.MAX_VALUE
        for (e in world.players) {
            if (e.id == playerId || !e.alive || e.speed <= 0f) continue
            best = min(best, nearestTrailPoint(me.trail, e.x, e.y) * me.speed / e.speed)
        }
        return best
    }

    // ---------------------------------------------------------------------------------------------
    // Attack
    // ---------------------------------------------------------------------------------------------

    private fun considerAttack(world: World, me: Player) {
        if (profile.attackRange <= 0f || random.nextFloat() >= profile.aggression) return
        var bestDistance = profile.attackRange
        var victim = PlayerIds.NONE
        for (e in world.players) {
            if (e.id == playerId || !e.alive || !e.hasTrail) continue
            val d = nearestTrailPoint(e.trail, me.x, me.y)
            if (d < bestDistance) {
                bestDistance = d
                victim = e.id
            }
        }
        if (victim != PlayerIds.NONE) {
            mode = Mode.ATTACK
            victimId = victim
        }
    }

    private fun victimHasTrail(world: World): Boolean {
        if (victimId == PlayerIds.NONE) return false
        val v = world.players[victimId]
        return v.alive && v.hasTrail
    }

    /** The heading to the victim's trail, or NONE if it got away. */
    private fun chase(world: World, me: Player): Float {
        if (!victimHasTrail(world)) return Heading.NONE
        val distance = nearestTrailPoint(world.players[victimId].trail, me.x, me.y)
        if (distance > profile.attackRange * 2) return Heading.NONE
        return Heading.of(foundX - me.x, foundY - me.y)
    }

    private fun nearestTrailPoint(trail: Trail, x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        for (k in 0 until trail.size) {
            val d = hypot(trail.x(k) - x, trail.y(k) - y)
            if (d < best) {
                best = d
                foundX = trail.x(k)
                foundY = trail.y(k)
            }
        }
        return best
    }

    // ---------------------------------------------------------------------------------------------
    // Staying clear of our own trail
    // ---------------------------------------------------------------------------------------------

    /** The heading closest to [wanted] whose next stretch does not cross our own trail. */
    private fun avoidOwnTrail(me: Player, wanted: Float): Float {
        if (me.trail.size < 6) return wanted
        for (offset in AVOID_OFFSETS) {
            if (!crossesOwnTrail(me, wanted + offset)) return Heading.normalize(wanted + offset)
        }
        return wanted
    }

    private fun crossesOwnTrail(me: Player, h: Float): Boolean {
        val trail = me.trail
        if (!trail.mayBeNear(me.x, me.y, AVOID_LOOK)) return false
        val endX = me.x + cos(h) * AVOID_LOOK
        val endY = me.y + sin(h) * AVOID_LOOK
        for (k in 1..trail.size - 4) { // the newest pieces always touch us
            if (Geometry.segmentsCross(me.x, me.y, endX, endY, trail.x(k - 1), trail.y(k - 1), trail.x(k), trail.y(k))) return true
        }
        return false
    }

    private fun between(from: Float, to: Float): Float = from + random.nextFloat() * (to - from)

    private companion object {
        const val DECISIONS_PER_SECOND = 10
        const val MAX_DECISIONS_AT_HOME = 45
        const val WAYPOINTS = 4
        const val WAYPOINT_REACHED = 4.5f
        const val WANDER_LOOK = 7f
        const val SAMPLE = 4f
        const val EXIT_DIRECTIONS = 12
        const val STEP_ANGLE = (2 * PI / EXIT_DIRECTIONS).toFloat()
        const val AVOID_LOOK = 9f
        val AVOID_OFFSETS = floatArrayOf(0f, 0.35f, -0.35f, 0.7f, -0.7f, 1.1f, -1.1f, 1.6f, -1.6f, 2.2f, -2.2f, 2.8f, -2.8f)
    }
}

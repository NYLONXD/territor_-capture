package com.territoryconqueror.core.ai

import com.territoryconqueror.core.engine.Steering
import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.Player
import com.territoryconqueror.core.model.PlayerIds
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Rule-based AI opponent. It only *chooses a direction*. Movement and rules are applied by the
 * [World] exactly as for the human. A decision is made once per cell and cached until the next one.
 *
 * States:
 * - [Mode.EXPLORE]: at home, wander briefly, then plan a sortie (or walk towards the border).
 * - [Mode.CAPTURE]: follow a planned rectangular loop: exit → outward corner → sideways corner.
 * - [Mode.RETURN]:  head home along the BFS "home field" (never through its own trail).
 * - [Mode.ESCAPE]:  like RETURN, triggered when an enemy could reach the trail before we get home.
 * - [Mode.ATTACK]:  chase a nearby exposed enemy trail.
 *
 * Every move is filtered for safety: in bounds, not onto its own trail, no reversal while
 * trailing, never into a pocket with no way home, and head-on cells are penalised.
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
    private var field: DistanceField? = null

    private var lastDecisionCell = -1
    private var cachedDecision: Direction? = null

    // Current sortie plan: two corner waypoints outside the territory.
    private val waypoints = IntArray(2)
    private var waypointCount = 0
    private var waypointIndex = 0
    private var plannedTrailLength = 0
    private var homeSteps = 0
    private var leftTerritory = false
    private var restCells = 0
    private var victimId = PlayerIds.NONE

    override fun desiredDirection(world: World, player: Player): Direction? {
        val cell = world.grid.index(player.x, player.y)
        // Decide once per cell. A player blocked by the board edge re-decides until it moves again.
        if (cell == lastDecisionCell && player.isMoving) return cachedDecision
        lastDecisionCell = cell
        cachedDecision = decide(world, player, cell)
        return cachedDecision
    }

    private fun decide(world: World, me: Player, cell: Int): Direction? {
        val f = field ?: DistanceField(world.grid).also { field = it }
        return if (world.grid.owner[cell] == playerId) {
            decideAtHome(world, me, f)
        } else {
            decideOutside(world, me, cell, f)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // At home
    // ---------------------------------------------------------------------------------------------

    private fun decideAtHome(world: World, me: Player, f: DistanceField): Direction? {
        if (leftTerritory || mode == Mode.RETURN || mode == Mode.ESCAPE) {
            // A sortie just ended: take a short, random breather before the next one.
            leftTerritory = false
            waypointCount = 0
            mode = Mode.EXPLORE
            restCells = random.nextInt(profile.maxRestCells + 1)
        }

        if (mode == Mode.ATTACK && !victimHasTrail(world)) mode = Mode.EXPLORE
        if (mode != Mode.ATTACK) considerAttack(world, me)
        if (mode == Mode.ATTACK) {
            chase(world, me, f, useHomeSafety = false)?.let { return it }
            mode = Mode.EXPLORE
        }

        if (mode == Mode.CAPTURE && ++homeSteps > profile.maxExitDistance + 8) {
            mode = Mode.EXPLORE // the plan went stale (pushed around at home): make a new one
        }

        if (mode == Mode.EXPLORE) {
            if (restCells > 0) {
                restCells--
                wanderInside(world, me)?.let { return it }
            }
            if (!planSortie(world, me)) {
                // No good exit nearby: walk towards the closest border of the territory.
                f.computeFrontier(playerId)
                return descend(world, me, f)
            }
        }
        return steerToward(world, me, waypoints[waypointIndex], f, useHomeSafety = false)
    }

    private fun wanderInside(world: World, me: Player): Direction? {
        if (random.nextFloat() < 0.65f && staysHome(world.grid, me, me.direction)) return me.direction
        val start = random.nextInt(4)
        for (k in 0 until 4) {
            val d = Direction.entries[(start + k) % 4]
            if (d != me.direction.opposite && staysHome(world.grid, me, d)) return d
        }
        return null
    }

    private fun staysHome(grid: Grid, me: Player, d: Direction): Boolean {
        val nx = me.x + d.dx
        val ny = me.y + d.dy
        return grid.inBounds(nx, ny) && grid.owner[grid.index(nx, ny)] == playerId
    }

    /**
     * Picks the best rectangular loop starting from an exit straight ahead in one of the four
     * directions. The score is the value of the area gained divided by the risk (trail length),
     * reduced near enemy heads, with a little randomness so the AI does not repeat itself.
     */
    private fun planSortie(world: World, me: Player): Boolean {
        val grid = world.grid
        var bestScore = 0f
        var bestCorner = -1
        var bestEnd = -1
        var bestLength = 0
        val offset = random.nextInt(4)

        for (k in 0 until 4) {
            val d = Direction.entries[(offset + k) % 4]
            var x = me.x
            var y = me.y
            var steps = 0
            while (grid.inBounds(x, y) && grid.owner[grid.index(x, y)] == playerId) {
                x += d.dx
                y += d.dy
                steps++
            }
            if (!grid.inBounds(x, y) || steps > profile.maxExitDistance) continue

            val roomOut = cellsAhead(grid, x, y, d)
            for (side in 0..1) {
                val lateral = if (side == 0) d.turnLeft() else d.turnRight()
                val depth = min(random.nextInt(profile.minDepth, profile.maxDepth + 1), roomOut)
                if (depth < 2) continue
                val cornerX = x + d.dx * (depth - 1)
                val cornerY = y + d.dy * (depth - 1)
                val width = min(
                    random.nextInt(profile.minWidth, profile.maxWidth + 1),
                    cellsAhead(grid, cornerX, cornerY, lateral) - 1,
                )
                if (width < 2) continue
                val endX = cornerX + lateral.dx * width
                val endY = cornerY + lateral.dy * width
                val length = depth * 2 + width
                val score = scoreSortie(world, x, y, endX, endY, length, steps)
                if (score > bestScore) {
                    bestScore = score
                    bestCorner = grid.index(cornerX, cornerY)
                    bestEnd = grid.index(endX, endY)
                    bestLength = length
                }
            }
        }
        if (bestCorner < 0) return false

        waypoints[0] = bestCorner
        waypoints[1] = bestEnd
        waypointCount = 2
        waypointIndex = 0
        plannedTrailLength = bestLength
        homeSteps = 0
        leftTerritory = false
        mode = Mode.CAPTURE
        return true
    }

    private fun scoreSortie(world: World, sx: Int, sy: Int, ex: Int, ey: Int, length: Int, exitSteps: Int): Float {
        val grid = world.grid
        val minX = min(sx, ex)
        val maxX = max(sx, ex)
        val minY = min(sy, ey)
        val maxY = max(sy, ey)
        val enemyValue = if (world.config.captureEnemyTerritory) profile.stealCellValue else profile.enemyCellValue
        var value = 0f
        for (yy in minY..maxY) {
            for (xx in minX..maxX) {
                val owner = grid.owner[grid.index(xx, yy)]
                if (owner == PlayerIds.NEUTRAL) value += 1f else if (owner != playerId) value += enemyValue
            }
        }
        if (value <= 0f) return 0f
        var score = value / (length + exitSteps * 0.5f)
        val threat = nearestEnemyToRect(world, minX, minY, maxX, maxY)
        if (threat < length) score *= max(0.15f, threat.toFloat() / length)
        return score * (0.8f + random.nextFloat() * 0.4f)
    }

    // ---------------------------------------------------------------------------------------------
    // Outside
    // ---------------------------------------------------------------------------------------------

    private fun decideOutside(world: World, me: Player, cell: Int, f: DistanceField): Direction? {
        leftTerritory = true
        f.computeHome(playerId)
        val homeDistance = min(distanceHome(world.grid, me, f), MAX_REASONABLE_DISTANCE)

        if (mode != Mode.ESCAPE && random.nextFloat() < profile.threatAwareness) {
            if (nearestThreat(world, me) <= homeDistance + profile.safetyMargin) mode = Mode.ESCAPE
        }
        if (mode == Mode.EXPLORE) mode = Mode.RETURN // e.g. the cell under us was stolen
        if ((mode == Mode.CAPTURE || mode == Mode.ATTACK) && me.trailLength >= profile.maxTrailLength) {
            mode = Mode.RETURN
        }
        if (mode == Mode.CAPTURE && me.trailLength > plannedTrailLength + 6) mode = Mode.RETURN
        if (mode == Mode.CAPTURE && me.trailLength <= 3) considerAttack(world, me)

        when (mode) {
            Mode.CAPTURE -> {
                while (waypointIndex < waypointCount && waypoints[waypointIndex] == cell) waypointIndex++
                if (waypointIndex < waypointCount) {
                    return steerToward(world, me, waypoints[waypointIndex], f, useHomeSafety = true)
                }
                mode = Mode.RETURN
            }

            Mode.ATTACK -> {
                chase(world, me, f, useHomeSafety = true)?.let { return it }
                mode = Mode.RETURN
            }

            else -> Unit
        }
        return descend(world, me, f)
    }

    /** Steps home from the current cell: 1 + the best neighbour that is not our own trail. */
    private fun distanceHome(grid: Grid, me: Player, f: DistanceField): Int {
        var best = DistanceField.UNREACHABLE
        for (d in Direction.entries) {
            val nx = me.x + d.dx
            val ny = me.y + d.dy
            if (!grid.inBounds(nx, ny)) continue
            val n = grid.index(nx, ny)
            if (grid.trail[n] == playerId) continue
            val v = f.distance[n]
            if (v != DistanceField.UNREACHABLE && v + 1 < best) best = v + 1
        }
        return best
    }

    /** Smallest (speed-adjusted) distance from any enemy head to our exposed trail. */
    private fun nearestThreat(world: World, me: Player): Int {
        val grid = world.grid
        var best = Int.MAX_VALUE
        for (e in world.players) {
            if (e.id == playerId || !e.alive) continue
            var d = Int.MAX_VALUE
            for (k in 0 until me.trailLength) {
                val c = me.trail[k]
                val md = abs(e.x - grid.xOf(c)) + abs(e.y - grid.yOf(c))
                if (md < d) d = md
            }
            if (d == Int.MAX_VALUE) continue
            val scaled = (d * me.speed / max(e.speed, 0.1f)).toInt()
            if (scaled < best) best = scaled
        }
        return best
    }

    private fun nearestEnemyToRect(world: World, minX: Int, minY: Int, maxX: Int, maxY: Int): Int {
        var best = Int.MAX_VALUE
        for (e in world.players) {
            if (e.id == playerId || !e.alive) continue
            val dx = max(0, max(minX - e.x, e.x - maxX))
            val dy = max(0, max(minY - e.y, e.y - maxY))
            best = min(best, dx + dy)
        }
        return best
    }

    // ---------------------------------------------------------------------------------------------
    // Attack
    // ---------------------------------------------------------------------------------------------

    private fun considerAttack(world: World, me: Player) {
        if (profile.attackRange <= 0 || random.nextFloat() >= profile.aggression) return
        var bestDistance = profile.attackRange + 1
        var victim = PlayerIds.NONE
        for (e in world.players) {
            if (e.id == playerId || !e.alive || e.trailLength == 0) continue
            val d = nearestTrailCell(world.grid, me, e).second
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
        return v.alive && v.trailLength > 0
    }

    private fun chase(world: World, me: Player, f: DistanceField, useHomeSafety: Boolean): Direction? {
        if (!victimHasTrail(world)) return null
        val (target, distance) = nearestTrailCell(world.grid, me, world.players[victimId])
        if (distance > profile.attackRange * 2) return null // it got away
        return steerToward(world, me, target, f, useHomeSafety && me.trailLength > 0)
    }

    private fun nearestTrailCell(grid: Grid, me: Player, other: Player): Pair<Int, Int> {
        var bestCell = -1
        var bestDistance = Int.MAX_VALUE
        for (k in 0 until other.trailLength) {
            val c = other.trail[k]
            val d = abs(me.x - grid.xOf(c)) + abs(me.y - grid.yOf(c))
            if (d < bestDistance) {
                bestDistance = d
                bestCell = c
            }
        }
        return bestCell to bestDistance
    }

    // ---------------------------------------------------------------------------------------------
    // Move selection
    // ---------------------------------------------------------------------------------------------

    private fun steerToward(world: World, me: Player, target: Int, f: DistanceField, useHomeSafety: Boolean): Direction? {
        val grid = world.grid
        val tx = grid.xOf(target)
        val ty = grid.yOf(target)
        var best: Direction? = null
        var bestScore = Float.MAX_VALUE
        for (d in Direction.entries) {
            if (!isSafeMove(world, me, d, f, useHomeSafety)) continue
            val nx = me.x + d.dx
            val ny = me.y + d.dy
            val score = (abs(tx - nx) + abs(ty - ny)) + turnCost(me, d) + dangerCost(world, nx, ny) +
                random.nextFloat() * 0.05f
            if (score < bestScore) {
                bestScore = score
                best = d
            }
        }
        return best ?: fallback(world, me)
    }

    /** Moves to the neighbour with the smallest value in [f] (home or frontier field). */
    private fun descend(world: World, me: Player, f: DistanceField): Direction? {
        val grid = world.grid
        var best: Direction? = null
        var bestScore = Float.MAX_VALUE
        for (d in Direction.entries) {
            if (!isSafeMove(world, me, d, f, useHomeSafety = false)) continue
            val nx = me.x + d.dx
            val ny = me.y + d.dy
            val value = f.distance[grid.index(nx, ny)]
            if (value == DistanceField.UNREACHABLE) continue
            val score = value + turnCost(me, d) + dangerCost(world, nx, ny) + random.nextFloat() * 0.05f
            if (score < bestScore) {
                bestScore = score
                best = d
            }
        }
        return best ?: fallback(world, me)
    }

    private fun isSafeMove(world: World, me: Player, d: Direction, f: DistanceField, useHomeSafety: Boolean): Boolean {
        val grid = world.grid
        val nx = me.x + d.dx
        val ny = me.y + d.dy
        if (!grid.inBounds(nx, ny)) return false
        if (me.trailLength > 0 && d == me.direction.opposite) return false
        val n = grid.index(nx, ny)
        if (grid.trail[n] == playerId) return false
        // Never step into a pocket from which home cannot be reached.
        if (useHomeSafety && grid.owner[n] != playerId && f.distance[n] == DistanceField.UNREACHABLE) return false
        return true
    }

    private fun turnCost(me: Player, d: Direction): Float = when (d) {
        me.direction -> 0f
        me.direction.opposite -> 2f
        else -> 0.35f
    }

    private fun dangerCost(world: World, nx: Int, ny: Int): Float {
        val grid = world.grid
        val n = grid.index(nx, ny)
        var cost = 0f
        if (grid.owner[n] != playerId) {
            for (e in world.players) {
                if (e.id == playerId || !e.alive) continue
                if (abs(e.x - nx) + abs(e.y - ny) <= 1) cost += 4f // head-on risk
            }
        }
        val trailOwner = grid.trail[n]
        if (trailOwner != PlayerIds.NONE && trailOwner != playerId) cost -= 6f * profile.aggression
        return cost
    }

    private fun fallback(world: World, me: Player): Direction? {
        val grid = world.grid
        var anyLegal: Direction? = null
        for (d in Direction.entries) {
            val nx = me.x + d.dx
            val ny = me.y + d.dy
            if (!grid.inBounds(nx, ny)) continue
            if (me.trailLength > 0 && d == me.direction.opposite) continue
            if (grid.trail[grid.index(nx, ny)] != playerId) return d
            if (anyLegal == null) anyLegal = d
        }
        return anyLegal
    }

    private fun cellsAhead(grid: Grid, x: Int, y: Int, d: Direction): Int {
        var n = 0
        while (grid.inBounds(x + d.dx * n, y + d.dy * n)) n++
        return n
    }

    private companion object {
        const val MAX_REASONABLE_DISTANCE = 10_000
    }
}

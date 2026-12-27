package com.genoma.territoryconqueror.tutorial

import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Trail
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import com.genoma.territoryconqueror.game.render.Guides
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Look
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Works out where the tutorial's arrows and its way home go. A place once chosen is kept while it still
 * makes sense: a hint that hops about is harder to follow than one that is a little longer.
 */
internal class GuidePlanner(private val guides: Guides) {
    private var hasExit = false
    private var exitX = 0f
    private var exitY = 0f

    private var hasLanding = false
    private var landingX = 0f
    private var landingY = 0f

    private var hasMark = false

    fun reset() {
        guides.clear()
        hasExit = false
        hasLanding = false
        hasMark = false
    }

    /** An arrow over the border of the player's land, where they can walk out. None once they are out. */
    fun leave(world: World, me: Player) {
        guides.showPath = false
        if (world.grid.ownerAt(me.x, me.y) != me.id) {
            guides.arrow = Guides.Arrow.NONE
            hasExit = false
            return
        }
        if (!hasExit || (world.tick % Look.RETHINK_TICKS == 0 && !stillAnExit(world.grid, me))) hasExit = findExit(world.grid, me)
        guides.arrow = if (hasExit) Guides.Arrow.OUT else Guides.Arrow.NONE
        guides.arrowX = exitX
        guides.arrowY = exitY
    }

    private fun stillAnExit(grid: Grid, me: Player): Boolean {
        val c = cos(guides.arrowAngle)
        val s = sin(guides.arrowAngle)
        return grid.ownerAt(exitX - c * 2f, exitY - s * 2f) == me.id && grid.ownerAt(exitX + c * 2f, exitY + s * 2f) != me.id &&
            hypot(exitX - me.x, exitY - me.y) < Look.FAR_EXIT
    }

    private fun findExit(grid: Grid, me: Player): Boolean {
        var bestCost = Float.MAX_VALUE
        for (k in 0 until ANGLES) {
            val angle = Heading.normalize(me.heading + k * TAU / ANGLES)
            val c = cos(angle)
            val s = sin(angle)
            var r = 0f
            while (grid.ownerAt(me.x + c * r, me.y + s * r) == me.id) r += 1f
            // There has to be some page left behind the border.
            val beyond = grid.ownerAt(me.x + c * (r + ROOM_OUTSIDE), me.y + s * (r + ROOM_OUTSIDE))
            if (beyond == PlayerIds.OUTSIDE || beyond == me.id) continue
            // Near, more or less ahead, and in sight: a phone shows less above and below.
            val cost = r + 14f * (1f - cos(angle - me.heading)) + (abs(s) * r - IN_SIGHT).coerceAtLeast(0f) * 2f
            if (cost < bestCost) {
                bestCost = cost
                exitX = me.x + c * r
                exitY = me.y + s * r
                guides.arrowAngle = angle
            }
        }
        return bestCost < Float.MAX_VALUE
    }

    /** The dotted way home: on ahead, around, and back in somewhere else than where they came out. */
    fun comeHome(world: World, me: Player) {
        guides.arrow = Guides.Arrow.NONE
        if (!hasLanding || world.tick % Look.RETHINK_TICKS == 0) hasLanding = findLanding(world.grid, me)
        val dx = landingX - me.x
        val dy = landingY - me.y
        val distance = hypot(dx, dy)
        guides.showPath = hasLanding && distance > Characters.SIZE
        if (!guides.showPath) return
        val ahead = Look.CURVE * distance
        val p = guides.path
        p[0] = me.x
        p[1] = me.y
        p[2] = me.x + cos(me.heading) * ahead
        p[3] = me.y + sin(me.heading) * ahead
        p[4] = landingX - dx / distance * ahead
        p[5] = landingY - dy / distance * ahead
        // The arrow's tip reaches onto the land.
        p[6] = landingX + dx / distance * INSIDE
        p[7] = landingY + dy / distance * INSIDE
    }

    private fun findLanding(grid: Grid, me: Player): Boolean {
        var bestCost = Float.MAX_VALUE
        var x = 0f
        var y = 0f
        for (k in -1 until ANGLES) {
            // First the way they were shown last time: another has to be clearly better.
            if (k == -1 && !hasLanding) continue
            val angle = if (k == -1) Heading.of(landingX - me.x, landingY - me.y) else k * TAU / ANGLES
            val c = cos(angle)
            val s = sin(angle)
            var r = 0f
            var owner = grid.ownerAt(me.x, me.y)
            var crossings = 0
            while (owner != me.id && owner != PlayerIds.OUTSIDE) {
                r += 1f
                owner = grid.ownerAt(me.x + c * r, me.y + s * r)
                if (r > CLEAR_OF_HEAD && touches(me.trail, me.x + c * r, me.y + s * r)) crossings++
            }
            if (owner != me.id) continue
            val hitX = me.x + c * r
            val hitY = me.y + s * r
            val fromExit = if (me.hasTrail) hypot(hitX - me.trail.x(0), hitY - me.trail.y(0)) else SPREAD
            val cost = r + 8f * (1f - cos(angle - me.heading)) + 3f * crossings + 1.5f * (SPREAD - fromExit).coerceAtLeast(0f) -
                if (k == -1) KEEP else 0f
            if (cost < bestCost) {
                bestCost = cost
                x = hitX
                y = hitY
            }
        }
        if (bestCost == Float.MAX_VALUE) return false
        landingX = x
        landingY = y
        return true
    }

    private fun touches(trail: Trail, x: Float, y: Float): Boolean {
        if (!trail.mayBeNear(x, y, NEAR_LINE)) return false
        var k = 0
        while (k < trail.size - CLEAR_OF_HEAD.toInt()) {
            if (abs(trail.x(k) - x) < NEAR_LINE && abs(trail.y(k) - y) < NEAR_LINE) return true
            k += 2
        }
        return false
    }

    /** An arrow on the rival's line, where it is easiest to reach; on the rival until there is a line. */
    fun mark(me: Player, rival: Player) {
        guides.showPath = false
        guides.arrow = if (rival.alive) Guides.Arrow.AT else Guides.Arrow.NONE
        if (!rival.alive) {
            hasMark = false
            return
        }
        var x = rival.x
        var y = rival.y
        val line = rival.trail
        if (line.size > SHORT_LINE) {
            var best = Float.MAX_VALUE
            // Neither right behind the rival nor at its door.
            for (k in line.size / 6..line.size * 5 / 6) {
                val dx = line.x(k) - me.x
                val dy = line.y(k) - me.y
                val d = dx * dx + dy * dy
                if (d < best) {
                    best = d
                    x = line.x(k)
                    y = line.y(k)
                }
            }
        }
        val glide = if (hasMark) Look.GLIDE else 1f
        guides.arrowX += (x - guides.arrowX) * glide
        guides.arrowY += (y - guides.arrowY) * glide
        hasMark = true
    }

    private companion object {
        const val ANGLES = 32
        const val TAU = (2 * PI).toFloat()

        const val ROOM_OUTSIDE = 14f
        const val IN_SIGHT = 32f

        /** How far into the land the way home leads. */
        const val INSIDE = 5f

        /** The best loop comes back at least this far from where it went out. */
        const val SPREAD = 24f
        const val KEEP = 10f
        const val NEAR_LINE = 3f
        const val CLEAR_OF_HEAD = 8f
        const val SHORT_LINE = 12
    }
}

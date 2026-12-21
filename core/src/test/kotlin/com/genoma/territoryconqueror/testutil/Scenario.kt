package com.genoma.territoryconqueror.testutil

import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.Perk
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.SelfTrailRule
import com.genoma.territoryconqueror.core.model.Trail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import kotlin.math.ceil
import kotlin.math.hypot

/** 30 cells/s at 60 ticks/s = exactly half a cell per tick. */
const val TICKS_PER_CELL = 2

/**
 * Steering controlled by the test: set [next] to steer (NONE keeps the heading), give it a [route]
 * of points to visit, or plug in a real [delegate] such as an AI controller.
 */
class ScriptedSteering : Steering {
    var next: Float = Heading.NONE
    var route: ArrayDeque<Pair<Float, Float>> = ArrayDeque()
    var delegate: Steering? = null

    override fun desiredHeading(world: World, player: Player): Float {
        delegate?.let { return it.desiredHeading(world, player) }
        while (route.isNotEmpty()) {
            val (x, y) = route.first()
            if (hypot(x - player.x, y - player.y) > 1.5f) return Heading.of(x - player.x, y - player.y)
            route.removeFirst()
        }
        return next
    }
}

/**
 * Builds hand-made situations on an empty page without spawn territories or countdown. The default
 * page is 100 cells across, with its centre at (50, 50).
 * Unused players should be [park]ed so that they never interfere.
 */
class Scenario(
    size: Int = 100,
    selfTrailRule: SelfTrailRule = SelfTrailRule.INVALIDATE_CAPTURE,
    earlyVictory: Boolean = false,
    durationSeconds: Int = 600,
    players: Int = PlayerIds.COUNT,
    humans: Int = 1,
    rules: MatchRules = MatchRules.SOLO,
    captureEnemy: Boolean = false,
    perks: List<Perk> = emptyList(),
) {
    val steer = Array(players) { ScriptedSteering() }
    val config = GameConfig(
        boardSize = size,
        countdownSeconds = 0,
        matchDurationSeconds = durationSeconds,
        humanSpeed = 30f,
        aiSpeed = 30f,
        selfTrailRule = selfTrailRule,
        earlyVictory = earlyVictory,
        playerCount = players,
        humanCount = humans,
        rules = rules,
        captureEnemyTerritory = captureEnemy,
    )
    val world = World(config, steer, spawnTerritories = false, perks = perks)
    val grid: Grid get() = world.grid

    fun player(id: Int): Player = world.players[id]

    fun own(id: Int, x0: Int, y0: Int, x1: Int, y1: Int) = grid.own(id, x0, y0, x1, y1)

    fun place(id: Int, x: Float, y: Float, heading: Float) = world.placePlayer(id, x, y, heading)

    /** Gives the player a small home (7 x 7 cells around the spot) and stops them from moving. */
    fun park(id: Int, x: Int, y: Int) {
        own(id, x - 3, y - 3, x + 3, y + 3)
        place(id, x + 0.5f, y + 0.5f, Heading.UP)
        freeze(id)
    }

    fun freeze(id: Int) {
        player(id).speed = 0f
    }

    /** Gives a player an exposed trail along these corners and puts them at the end of it. */
    fun trail(id: Int, vararg corners: Pair<Float, Float>) {
        player(id).trail.drawLine(*corners)
        place(id, corners.last().first, corners.last().second, player(id).heading)
    }

    fun steps(n: Int) = repeat(n) { world.step() }

    /** Enough ticks to move [n] cells. */
    fun cells(n: Int) = steps(n * TICKS_PER_CELL)

    fun events(): List<GameEvent> = mutableListOf<GameEvent>().also { world.drainEventsTo(it) }
}

fun Grid.own(id: Int, x0: Int, y0: Int, x1: Int, y1: Int) {
    for (y in y0..y1) for (x in x0..x1) setOwner(index(x, y), id)
}

/** Adds points every cell along the line through these corners. */
fun Trail.drawLine(vararg corners: Pair<Float, Float>) {
    add(corners[0].first, corners[0].second)
    for (k in 1 until corners.size) {
        val (ax, ay) = corners[k - 1]
        val (bx, by) = corners[k]
        val pieces = ceil(hypot(bx - ax, by - ay)).toInt()
        for (i in 1..pieces) add(ax + (bx - ax) * i / pieces, ay + (by - ay) * i / pieces)
    }
}

fun Trail.points(): List<Pair<Float, Float>> = List(size) { x(it) to y(it) }

/** Structural invariants that must hold after every tick of any match. */
fun assertConsistent(world: World) {
    val grid = world.grid
    for (id in world.players.indices) {
        assertEquals("owned counter of player $id", grid.recount(id), grid.ownedCount(id))
    }
    for (p in world.players) {
        if (!p.alive) {
            assertEquals("eliminated player ${p.id} keeps no trail", 0, p.trail.size)
            continue
        }
        assertNotEquals("player ${p.id} is on the page", PlayerIds.OUTSIDE, grid.ownerAt(p.x, p.y))
        assertTrue("player ${p.id} has a heading", p.heading in -3.1416f..3.1416f)
        val atHome = grid.ownerAt(p.x, p.y) == p.id
        // (Someone else's capture can give you land under your feet's trail only by eliminating you.)
        if (atHome) assertEquals("player ${p.id} at home has no trail", 0, p.trail.size)
        for (k in 1 until p.trail.size) {
            val gap = hypot(p.trail.x(k) - p.trail.x(k - 1), p.trail.y(k) - p.trail.y(k - 1))
            assertTrue("trail of ${p.id} has no holes ($gap)", gap < World.TRAIL_STEP + 1f)
        }
    }
}

package com.territoryconqueror.testutil

import com.territoryconqueror.core.engine.Steering
import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.MatchRules
import com.territoryconqueror.core.model.Player
import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.core.model.SelfTrailRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue

/** 7.5 cells/s at 60 ticks/s = exactly 0.125 cells per tick = 8 ticks per cell. */
const val TICKS_PER_CELL = 8

/**
 * Steering controlled by the test: set [next] to steer (null keeps the heading), or plug in a
 * real [delegate] such as an AI controller.
 */
class ScriptedSteering : Steering {
    var next: Direction? = null
    var delegate: Steering? = null
    override fun desiredDirection(world: World, player: Player): Direction? =
        delegate?.desiredDirection(world, player) ?: next
}

/**
 * Builds hand-made situations on an empty board without spawn territories or countdown.
 * Unused players should be [park]ed so that they never interfere.
 */
class Scenario(
    width: Int = 20,
    height: Int = 20,
    selfTrailRule: SelfTrailRule = SelfTrailRule.INVALIDATE_CAPTURE,
    earlyVictory: Boolean = false,
    durationSeconds: Int = 600,
    players: Int = PlayerIds.COUNT,
    humans: Int = 1,
    rules: MatchRules = MatchRules.SOLO,
    captureEnemy: Boolean = false,
) {
    val steer = Array(players) { ScriptedSteering() }
    val config = GameConfig(
        boardWidth = width,
        boardHeight = height,
        countdownSeconds = 0,
        matchDurationSeconds = durationSeconds,
        humanSpeed = 7.5f,
        aiSpeed = 7.5f,
        selfTrailRule = selfTrailRule,
        earlyVictory = earlyVictory,
        playerCount = players,
        humanCount = humans,
        rules = rules,
        captureEnemyTerritory = captureEnemy,
    )
    val world = World(config, steer, spawnTerritories = false)
    val grid: Grid get() = world.grid

    fun player(id: Int): Player = world.players[id]

    fun own(id: Int, x0: Int, y0: Int, x1: Int = x0, y1: Int = y0) {
        for (y in y0..y1) for (x in x0..x1) grid.setOwner(grid.index(x, y), id, 0)
    }

    fun place(id: Int, x: Int, y: Int, facing: Direction) = world.placePlayer(id, x, y, facing)

    /** Gives the player one home cell and stops them from moving. */
    fun park(id: Int, x: Int, y: Int) {
        own(id, x, y)
        place(id, x, y, Direction.UP)
        player(id).speed = 0f
    }

    fun freeze(id: Int) {
        player(id).speed = 0f
    }

    /** Adds trail cells (in order) to a player. */
    fun trail(id: Int, vararg cells: Pair<Int, Int>) {
        val p = player(id)
        for ((x, y) in cells) {
            val i = grid.index(x, y)
            p.trail[p.trailLength++] = i
            grid.setTrail(i, id)
        }
    }

    fun steps(n: Int) = repeat(n) { world.step() }
    fun cells(n: Int) = steps(n * TICKS_PER_CELL)

    fun events(): List<GameEvent> = mutableListOf<GameEvent>().also { world.drainEventsTo(it) }
}

/** Structural invariants that must hold after every tick of any match. */
fun assertConsistent(world: World) {
    val grid = world.grid
    for (id in world.players.indices) {
        assertEquals("owned counter of player $id", grid.recount(id), grid.ownedCount(id))
    }
    val trailCells = HashSet<Int>()
    for (p in world.players) {
        if (!p.alive) assertEquals("dead player ${p.id} keeps no trail", 0, p.trailLength)
        if (p.alive) assertTrue("player ${p.id} in bounds", grid.inBounds(p.x, p.y))
        for (k in 0 until p.trailLength) {
            val cell = p.trail[k]
            assertTrue("trail cell $cell of ${p.id} is unique", trailCells.add(cell))
            assertEquals("grid marks trail of ${p.id}", p.id, grid.trail[cell])
            assertNotEquals("trail of ${p.id} never covers own territory", p.id, grid.owner[cell])
        }
    }
    for (cell in 0 until grid.cellCount) {
        val t = grid.trail[cell]
        if (t != PlayerIds.NONE) {
            assertTrue("trail owner $t alive", world.players[t].alive)
            assertTrue("grid trail cell $cell belongs to a player trail list", cell in trailCells)
        }
    }
}

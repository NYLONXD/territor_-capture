package com.genoma.territoryconqueror.tutorial

import com.genoma.territoryconqueror.core.engine.HumanSteering
import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import kotlin.math.hypot

/**
 * The tutorial's small page: a real [World] with the real rules and the player's real steering, plus
 * what a lesson needs on top. The player stands still until they first touch the controls, the rival
 * comes and goes as told, and after a knockout everything starts over with the land kept.
 */
internal class PracticeArena(private val input: HeadingInput, characters: List<String>) {

    private val config = GameConfig(
        boardSize = TutorialConfig.PAGE_CELLS,
        playerCount = 2,
        countdownSeconds = 0,
        // Nobody should run out of time here; if someone does put the phone away for an hour, they start the step again.
        matchDurationSeconds = 3600,
        startTerritoryRadius = TutorialConfig.HOME_RADIUS,
        earlyVictory = false, // knocking the rival out is a step, not the end
        captureEnemyTerritory = false, // the rival's rounds never cost the player land
    )
    private val perks = characters.map(CharacterPerks::of)
    private val rivalScript = RivalScript()

    /** The player's land, as it was when they were last alive. */
    private val land = BooleanArray(config.boardSize * config.boardSize)
    private var landVersion = -1

    /** The middle of the rival's home while it is on the page, and how far it reaches. */
    var rivalHomeX = 0f
        private set
    var rivalHomeY = 0f
        private set
    private var rivalRadius = 0

    var world: World = newWorld()
        private set

    val me: Player get() = world.players[PlayerIds.HUMAN]
    val rival: Player get() = world.players[PlayerIds.AI_ONE]

    /** The middle of the player's home: where they start, and return to after a knockout. */
    val homeX: Float get() = world.grid.center
    val homeY: Float get() = world.grid.center

    private var walkingSpeed = me.speed

    /** The player hasn't touched the controls yet: they stand still. */
    var waiting = true
        private set

    /** The rival has finished the round it was sent on. */
    val rivalIsBack: Boolean get() = rivalScript.arrived

    init {
        val grid = world.grid
        val r = (TutorialConfig.HOME_RADIUS + perks[PlayerIds.HUMAN].homeRadius).toFloat()
        for (cell in 0 until grid.cellCount) land[cell] = distance(grid, cell, homeX, homeY) <= r
        settle()
    }

    private fun newWorld() = World(config, arrayOf<Steering>(HumanSteering(input), rivalScript), spawnTerritories = false, perks = perks)

    /** Puts the player and their land on a new page. */
    private fun settle() {
        val grid = world.grid
        for (cell in 0 until grid.cellCount) if (land[cell]) grid.setOwner(cell, PlayerIds.HUMAN)
        landVersion = grid.version
        world.placePlayer(PlayerIds.HUMAN, homeX, homeY, Heading.RIGHT)
        world.placePlayer(PlayerIds.AI_ONE, homeX, homeY, Heading.RIGHT)
        rival.alive = false
        awaitTouch()
    }

    /** One tick of the match. */
    fun step() {
        if (waiting && !input.currentHeading().isNaN()) {
            waiting = false
            me.speed = walkingSpeed
        }
        world.step()
        if (me.alive && world.grid.version != landVersion) {
            landVersion = world.grid.version
            for (cell in land.indices) land[cell] = world.grid.owner[cell] == PlayerIds.HUMAN
        }
    }

    /** The player stands still until the next touch. */
    private fun awaitTouch() {
        waiting = true
        me.speed = 0f
    }

    /** The lesson is over: the player stands still, whatever the thumb does. */
    fun stop() {
        waiting = false
        me.speed = 0f
    }

    /** A fresh match on the same land, with the player back at home. */
    fun restart() {
        world = newWorld()
        walkingSpeed = me.speed
        settle()
    }

    /** A rival appears at home, standing, ready to walk [route]. */
    fun sendOnRound(route: RivalRoute) {
        appear(route.homeX, route.homeY, TutorialConfig.Target.HOME_RADIUS)
        rivalScript.walk(route)
        rival.speed = 0f
    }

    /** The rival, standing at home, sets off. */
    fun setOff() {
        rival.speed = TutorialConfig.Target.SPEED
    }

    /** The rival is back: it gives up what it captured and stands at home, ready for [route] from there. */
    fun sendAgain(route: RivalRoute) {
        val grid = world.grid
        rival.trail.clear()
        for (cell in 0 until grid.cellCount) {
            if (grid.owner[cell] == rival.id && distance(grid, cell, rivalHomeX, rivalHomeY) > rivalRadius) grid.setOwner(cell, PlayerIds.NEUTRAL)
        }
        rivalScript.walk(route)
        rival.speed = 0f
    }

    /** A rival appears at (x, y) and comes for the player's line, at [speed] cells a second. */
    fun sendHunter(x: Float, y: Float, speed: Float) {
        appear(x, y, TutorialConfig.Hunter.HOME_RADIUS)
        rivalScript.hunt()
        rival.speed = speed
    }

    /** The rival leaves the page, without anyone having knocked it out. */
    fun hideRival() {
        rivalScript.rest()
        if (!rival.alive) return
        rival.alive = false
        rival.trail.clear()
        rival.eliminatedAtTick = Grid.NEVER // no paint splash for it
        val grid = world.grid
        for (cell in 0 until grid.cellCount) if (grid.owner[cell] == rival.id) grid.setOwner(cell, PlayerIds.NEUTRAL)
    }

    private fun appear(x: Float, y: Float, radius: Int) {
        hideRival()
        rivalHomeX = x
        rivalHomeY = y
        rivalRadius = radius
        val grid = world.grid
        for (cell in 0 until grid.cellCount) {
            if (grid.owner[cell] == PlayerIds.NEUTRAL && distance(grid, cell, x, y) <= radius) grid.setOwner(cell, rival.id)
        }
        world.placePlayer(rival.id, x, y, Heading.of(me.x - x, me.y - y))
        rival.eliminatedBy = PlayerIds.NONE
        rival.alive = true
    }

    private fun distance(grid: Grid, cell: Int, x: Float, y: Float): Float =
        hypot(grid.xOf(cell) + 0.5f - x, grid.yOf(cell) + 0.5f - y)
}

/** Steers the tutorial's rival: along a planned round, or towards the nearest point of the player's line. */
internal class RivalScript : Steering {
    private var route: RivalRoute? = null
    private var corner = 0
    private var hunting = false

    var arrived = false
        private set

    fun rest() {
        route = null
        hunting = false
        arrived = false
    }

    fun walk(route: RivalRoute) {
        rest()
        this.route = route
        corner = 0
    }

    fun hunt() {
        rest()
        hunting = true
    }

    override fun desiredHeading(world: World, player: Player): Float {
        if (hunting) return towardsLine(world, player)
        val path = route ?: return Heading.NONE
        if (arrived) return Heading.NONE
        if (hypot(path.xs[corner] - player.x, path.ys[corner] - player.y) < CLOSE) {
            if (corner == path.size - 1) {
                arrived = true
                return Heading.NONE
            }
            corner++
        }
        return Heading.of(path.xs[corner] - player.x, path.ys[corner] - player.y)
    }

    private fun towardsLine(world: World, hunter: Player): Float {
        val prey = world.players[PlayerIds.HUMAN]
        var x = prey.x
        var y = prey.y
        var nearest = Float.MAX_VALUE
        for (k in 0 until prey.trail.size) {
            val dx = prey.trail.x(k) - hunter.x
            val dy = prey.trail.y(k) - hunter.y
            val d = dx * dx + dy * dy
            if (d < nearest) {
                nearest = d
                x = prey.trail.x(k)
                y = prey.trail.y(k)
            }
        }
        return Heading.of(x - hunter.x, y - hunter.y)
    }

    private companion object {
        /** Close enough to a corner to turn for the next one. */
        const val CLOSE = 1.5f
    }
}

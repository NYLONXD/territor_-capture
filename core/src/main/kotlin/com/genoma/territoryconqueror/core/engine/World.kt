package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.EliminationReason
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.Perk
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerStanding
import com.genoma.territoryconqueror.core.model.SelfTrailRule
import com.genoma.territoryconqueror.core.model.Trail
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * The complete simulation of one match. Pure Kotlin, single-threaded, deterministic.
 *
 * Call [step] exactly once per fixed timestep (1 / [GameConfig.ticksPerSecond] seconds).
 * Every tick runs this pipeline, processing players in id order:
 *
 * 1. **Steering + movement**: each living player asks its [Steering] for a heading, turns towards
 *    it and moves on. At the edge of the page players glide along it.
 * 2. **Collisions**, resolved simultaneously against the trails as they were at the start of the tick.
 *    Speeds are below one cell per tick, far less than the width of a trail, so nobody can jump over one.
 * 3. **Trails + captures** for the survivors.
 * 4. **Match end** checks.
 *
 * Rendering and UI only *read* this object, on the same thread, between steps.
 *
 * @param perks each player's character perk, by player id (see CharacterPerks); missing ones are none.
 */
class World(
    val config: GameConfig,
    private val steerings: Array<out Steering>,
    spawnTerritories: Boolean = true,
    perks: List<Perk> = emptyList(),
) {
    val grid = Grid(config.boardSize)

    private val perkOf: Array<Perk> = Array(config.playerCount) { perks.getOrNull(it) ?: Perk.NONE }

    /** Players `0 until config.humanCount` are human; the rest are bots. */
    val players: Array<Player> = Array(config.playerCount) { id ->
        val human = id < config.humanCount
        Player(id = id, isHuman = human).apply {
            speed = (if (human) config.humanSpeed else config.aiSpeed) * perkOf[id].speed
        }
    }

    /** The perk of player [id]'s character. */
    fun perk(id: Int): Perk = perkOf[id]

    // Setters are internal so that a client can mirror a server's world (core.net.SnapshotCodec).
    var tick: Int = 0
        internal set
    var phase: MatchPhase = MatchPhase.COUNTDOWN
        internal set
    var countdownTicksLeft: Int = config.countdownSeconds * config.ticksPerSecond
        internal set
    var remainingTicks: Int = config.matchTicks
        internal set
    var playingTicks: Int = 0
        internal set
    var finishedAtTick: Int = Grid.NEVER
        internal set
    var result: MatchResult? = null
        internal set

    /** Players stay this far from the centre of the page at most. */
    val maxRadius: Float = grid.radius - EDGE_MARGIN

    private val captureEngine = CaptureEngine(grid, config.captureEnemyTerritory)
    private val pendingEvents = ArrayList<GameEvent>()

    private val eliminationMarked = BooleanArray(config.playerCount)
    private val eliminationBy = IntArray(config.playerCount)
    private val eliminationReason = arrayOfNulls<EliminationReason>(config.playerCount)

    init {
        require(steerings.size == config.playerCount) { "Exactly ${config.playerCount} steerings are required" }
        for (p in players) {
            require(p.speed * perkOf[p.id].rimSpeed < config.ticksPerSecond) { "Player ${p.id} would move more than a cell per tick" }
        }
        if (spawnTerritories) spawnDefaultLayout()
        if (countdownTicksLeft <= 0) {
            phase = MatchPhase.PLAYING
        } else {
            emit(GameEvent.CountdownTick(config.countdownSeconds))
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Setup
    // ---------------------------------------------------------------------------------------------

    /**
     * Starting positions, different from match to match but always fair: everyone is spread evenly on
     * one ring, facing the middle. [GameConfig.seed] decides how far the ring is turned, which way
     * round the players go and how far from the middle they all are, so the same seed always gives
     * the same start. With four players, 0 and 1 start opposite each other.
     */
    private fun spawnDefaultLayout() {
        val n = config.playerCount
        val random = Random(config.seed)
        val turned = random.nextDouble(2 * PI)
        val direction = if (random.nextBoolean()) 1 else -1
        val ring = grid.radius * (SPAWN_RING_MIN + random.nextFloat() * (SPAWN_RING_MAX - SPAWN_RING_MIN))
        for (id in 0 until n) {
            val slot = if (n == 4) FOUR_PLAYER_SLOTS[id] else id
            val angle = (turned + direction * slot * 2 * PI / n).toFloat()
            val x = grid.center + cos(angle) * ring
            val y = grid.center + sin(angle) * ring
            spawn(id, x, y, Heading.of(-cos(angle), -sin(angle)))
        }
    }

    /** Gives [playerId] a round starting territory centred on (cx, cy) and places them there. */
    fun spawn(playerId: Int, cx: Float, cy: Float, heading: Float) {
        val r = config.startTerritoryRadius + perkOf[playerId].homeRadius
        for (y in (cy - r).toInt()..(cy + r).toInt()) {
            for (x in (cx - r).toInt()..(cx + r).toInt()) {
                if (grid.isInside(x, y) && hypot(x + 0.5f - cx, y + 0.5f - cy) <= r) {
                    grid.setOwner(grid.index(x, y), playerId)
                }
            }
        }
        placePlayer(playerId, cx, cy, heading)
    }

    /** Puts a player somewhere on the page (also used by tests to build scenarios). */
    fun placePlayer(playerId: Int, x: Float, y: Float, heading: Float) {
        require(grid.ownerAt(x, y) != PlayerIds.OUTSIDE) { "Player placed outside the page" }
        players[playerId].apply {
            this.x = x
            this.y = y
            this.heading = heading
            prevX = x
            prevY = y
            prevHeading = heading
            peakCells = max(peakCells, grid.ownedCount(playerId))
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Simulation
    // ---------------------------------------------------------------------------------------------

    /** Advances the match by one fixed timestep. */
    fun step() {
        tick++
        for (p in players) {
            p.prevX = p.x
            p.prevY = p.y
            p.prevHeading = p.heading
        }
        when (phase) {
            MatchPhase.COUNTDOWN -> {
                countdownTicksLeft--
                if (countdownTicksLeft <= 0) {
                    phase = MatchPhase.PLAYING
                    emit(GameEvent.MatchStarted)
                } else if (countdownTicksLeft % config.ticksPerSecond == 0) {
                    emit(GameEvent.CountdownTick(countdownTicksLeft / config.ticksPerSecond))
                }
            }

            MatchPhase.PLAYING -> {
                simulateTick()
                playingTicks++
                remainingTicks--
                checkForMatchEnd()
            }

            // Ticks keep counting so the renderer can finish its animations.
            MatchPhase.FINISHED -> Unit
        }
    }

    private fun simulateTick() {
        // 1. Steering + movement
        for (p in players) {
            if (p.alive) movePlayer(p, steerings[p.id].desiredHeading(this, p))
        }

        // 2. Collisions (simultaneous)
        resolveCollisions()

        // 3. Trails and captures (deterministic id order)
        for (p in players) {
            if (p.alive) updateTrail(p)
        }

        // 4. Bookkeeping
        for (p in players) {
            if (!p.alive) continue
            val owned = grid.ownedCount(p.id)
            if (owned > p.peakCells) p.peakCells = owned
        }
    }

    private fun movePlayer(p: Player, desired: Float) {
        var target = if (desired.isNaN()) p.heading else desired

        // At the edge of the page, heading outwards: glide along the edge instead of stopping.
        val fromCenterX = p.x - grid.center
        val fromCenterY = p.y - grid.center
        val distance = hypot(fromCenterX, fromCenterY)
        val perk = perkOf[p.id]
        val onRim = distance >= maxRadius - 0.05f
        if (onRim) {
            val outX = fromCenterX / distance
            val outY = fromCenterY / distance
            if (cos(target) * outX + sin(target) * outY > 0f) {
                val clockwise = outX * sin(p.heading) - outY * cos(p.heading) >= 0f
                target = if (clockwise) Heading.of(-outY, outX) else Heading.of(outY, -outX)
            }
        }

        p.heading = Heading.turn(p.heading, target, config.turnRate * perk.turnRate / config.ticksPerSecond)
        val step = p.speed * (if (onRim) perk.rimSpeed else 1f) / config.ticksPerSecond
        p.x += cos(p.heading) * step
        p.y += sin(p.heading) * step

        val r = hypot(p.x - grid.center, p.y - grid.center)
        if (r > maxRadius) {
            p.x = grid.center + (p.x - grid.center) * maxRadius / r
            p.y = grid.center + (p.y - grid.center) * maxRadius / r
        }
    }

    private fun resolveCollisions() {
        eliminationMarked.fill(false)

        // Trail contacts, judged against trails as they were before this tick.
        for (p in players) {
            p.hitOwnTrail = false
            if (!p.alive) continue
            if (crossesOwnTrail(p)) {
                p.hitOwnTrail = true
                if (config.selfTrailRule == SelfTrailRule.ELIMINATE) mark(p.id, p.id, EliminationReason.OWN_TRAIL)
            }
            for (other in players) {
                if (other.id != p.id && other.alive && touchesTrail(p, other)) {
                    mark(other.id, p.id, EliminationReason.TRAIL_CUT)
                }
            }
        }

        // Head-on: two players running into each other. Standing in your own territory protects
        // you; anyone else is eliminated.
        for (i in players.indices) {
            val a = players[i]
            if (!a.alive) continue
            for (j in i + 1 until players.size) {
                val b = players[j]
                if (!b.alive || hypot(a.x - b.x, a.y - b.y) > HEAD_ON_DISTANCE) continue
                if (grid.ownerAt(a.x, a.y) != a.id) mark(a.id, b.id, EliminationReason.HEAD_ON)
                if (grid.ownerAt(b.x, b.y) != b.id) mark(b.id, a.id, EliminationReason.HEAD_ON)
            }
        }

        for (id in players.indices) {
            if (eliminationMarked[id]) eliminate(id, eliminationBy[id], eliminationReason[id]!!)
        }
    }

    private fun mark(victim: Int, by: Int, reason: EliminationReason) {
        if (eliminationMarked[victim]) return
        eliminationMarked[victim] = true
        eliminationBy[victim] = by
        eliminationReason[victim] = reason
    }

    /**
     * True if [p] is touching the trail of [other] (up to where [other] was before this tick). Perks
     * move the distance: [p]'s reach adds to it, [other]'s trail guard takes from it.
     */
    private fun touchesTrail(p: Player, other: Player): Boolean {
        val trail = other.trail
        if (trail.size == 0) return false
        val touch = TRAIL_TOUCH_DISTANCE + perkOf[p.id].reach - perkOf[other.id].trailGuard
        val near = trail.mayBeNear(p.x, p.y, touch + TRAIL_STEP * 2)
        if (!near) return false
        var ax = trail.x(0)
        var ay = trail.y(0)
        for (k in 1..trail.size) {
            val bx = if (k < trail.size) trail.x(k) else other.prevX
            val by = if (k < trail.size) trail.y(k) else other.prevY
            if (Geometry.distanceSquaredToSegment(p.x, p.y, ax, ay, bx, by) < touch * touch) return true
            ax = bx
            ay = by
        }
        return false
    }

    /**
     * True if this tick's movement crossed the player's own line. Crossing is what counts, not
     * coming close: a tight curve runs right beside its own trail. The first steps from home are
     * forgiven, because a loop often comes back in over the spot where it went out.
     */
    private fun crossesOwnTrail(p: Player): Boolean {
        val trail = p.trail
        if (!trail.mayBeNear(p.x, p.y, TRAIL_STEP * 2)) return false
        for (k in FORGIVEN_TRAIL_POINTS..trail.size - 2) { // the newest piece always touches the player
            if (Geometry.segmentsCross(p.prevX, p.prevY, p.x, p.y, trail.x(k - 1), trail.y(k - 1), trail.x(k), trail.y(k))) return true
        }
        return false
    }

    private fun updateTrail(p: Player) {
        if (p.hitOwnTrail) breakTrail(p)

        if (grid.ownerAt(p.x, p.y) == p.id) {
            if (p.hasTrail) completeTrail(p)
            return
        }

        // Outside own territory: start the line where home ended, then keep drawing.
        val trail = p.trail
        if (!p.hasTrail) {
            p.trailAnnounced = false
            trail.add(p.prevX, p.prevY)
        }
        val last = trail.size - 1
        if (hypot(p.x - trail.x(last), p.y - trail.y(last)) >= TRAIL_STEP) trail.add(p.x, p.y)
        // Running along the border leaves and re-enters all the time: only real trips count.
        if (!p.trailAnnounced && trail.size >= ANNOUNCED_TRAIL_POINTS) {
            p.trailAnnounced = true
            emit(GameEvent.TrailStarted(p.id))
        }
    }

    /** Invalidates the current capture attempt: the trail disappears, nothing is captured. */
    private fun breakTrail(p: Player) {
        p.trail.clear()
        p.lastTrailBreakTick = tick
        emit(GameEvent.TrailBroken(p.id))
    }

    private fun completeTrail(p: Player) {
        p.trail.add(p.x, p.y)
        val capture = captureEngine.closeTrail(p.id, p.trail, CaptureEngine.LINE_RADIUS * perkOf[p.id].lineWidth)
        p.trail.clear()
        p.capturedCells += capture.cellsGained

        if (p.trailAnnounced) emit(GameEvent.TrailCompleted(p.id))
        if (capture.cellsGained > 0) {
            emit(GameEvent.TerritoryCaptured(p.id, capture.cellsGained, capture.enclosedCells))
        }

        for (other in players) {
            if (other.id == p.id || !other.alive) continue
            when {
                trailEnclosed(other.trail, capture) -> eliminate(other.id, p.id, EliminationReason.ENCLOSED)

                // A few stray specks are not a home (and are too small to see).
                grid.ownedCount(other.id) < MIN_TERRITORY_CELLS && capture.cellsGained > 0 ->
                    eliminate(other.id, p.id, EliminationReason.LOST_TERRITORY)
            }
        }
    }

    private fun trailEnclosed(trail: Trail, capture: CaptureEngine.Result): Boolean {
        for (k in 0 until trail.size) if (capture.encloses(trail.x(k), trail.y(k))) return true
        return false
    }

    private fun eliminate(id: Int, by: Int, reason: EliminationReason) {
        val p = players[id]
        if (!p.alive) return
        p.alive = false
        p.eliminatedBy = by
        p.eliminatedAtTick = tick
        p.cellsAtElimination = grid.ownedCount(id)
        p.trail.clear()

        if (config.releaseTerritoryOnElimination) {
            // Whoever took them out takes all their land. With nobody to take it (their own trail,
            // or a crash that also took out the other player) it is free again.
            val heir = if (by >= 0 && by != id && players[by].alive && !eliminationMarked[by]) by else PlayerIds.NEUTRAL
            var taken = 0
            for (cell in 0 until grid.cellCount) {
                if (grid.owner[cell] == id) {
                    grid.setOwner(cell, heir)
                    taken++
                }
            }
            // It counts as captured: the "+x%" over the heir's head, their record and missions.
            if (heir != PlayerIds.NEUTRAL) players[heir].capturedCells += taken
        }
        if (by >= 0 && by != id) players[by].eliminations++
        emit(GameEvent.PlayerEliminated(id, by, reason))
    }

    // ---------------------------------------------------------------------------------------------
    // Match end
    // ---------------------------------------------------------------------------------------------

    private fun checkForMatchEnd() {
        val reason = when (config.rules) {
            MatchRules.SOLO -> when {
                !players[PlayerIds.HUMAN].alive -> EndReason.HUMAN_ELIMINATED
                config.earlyVictory && players.none { !it.isHuman && it.alive } -> EndReason.ALL_OPPONENTS_ELIMINATED
                remainingTicks <= 0 -> EndReason.TIME_UP
                else -> return
            }

            MatchRules.ROOM -> when {
                players.count { it.alive } <= 1 -> EndReason.LAST_STANDING
                config.humanCount > 0 && players.none { it.isHuman && it.alive } -> EndReason.ALL_HUMANS_ELIMINATED
                remainingTicks <= 0 -> EndReason.TIME_UP
                else -> return
            }
        }
        finish(reason)
    }

    private fun finish(reason: EndReason) {
        phase = MatchPhase.FINISHED
        finishedAtTick = tick

        val total = grid.playableCells
        val standings = players.map { p ->
            val cells = if (p.alive) grid.ownedCount(p.id) else p.cellsAtElimination
            PlayerStanding(
                playerId = p.id,
                cells = cells,
                percent = cells * 100f / total,
                alive = p.alive,
                capturedCells = p.capturedCells,
                eliminations = p.eliminations,
                eliminatedBy = p.eliminatedBy,
                peakPercent = p.peakCells * 100f / total,
            )
        }

        val finalResult = MatchResult(
            reason = reason,
            standings = standings,
            winners = winners(),
            totalCells = total,
            elapsedSeconds = playingTicks / config.ticksPerSecond,
            difficulty = config.difficulty,
        )
        result = finalResult
        emit(GameEvent.MatchFinished(finalResult))
    }

    /**
     * The surviving player(s) with the most territory. If nobody survived (everyone went out on the
     * same tick) the players eliminated last share the result, ranked by territory at elimination.
     */
    private fun winners(): List<Int> {
        val alive = players.filter { it.alive }
        if (alive.isNotEmpty()) {
            val best = alive.maxOf { grid.ownedCount(it.id) }
            return alive.filter { grid.ownedCount(it.id) == best }.map { it.id }
        }
        val lastTick = players.maxOf { it.eliminatedAtTick }
        val finalists = players.filter { it.eliminatedAtTick == lastTick }
        val best = finalists.maxOf { it.cellsAtElimination }
        return finalists.filter { it.cellsAtElimination == best }.map { it.id }
    }

    // ---------------------------------------------------------------------------------------------
    // Events
    // ---------------------------------------------------------------------------------------------

    private fun emit(event: GameEvent) {
        pendingEvents.add(event)
    }

    /** Moves all pending events into [out] (called by the game loop once per frame). */
    fun drainEventsTo(out: MutableList<GameEvent>) {
        if (pendingEvents.isEmpty()) return
        out.addAll(pendingEvents)
        pendingEvents.clear()
    }

    companion object {
        /** Distance between the points of a trail, in cells. */
        const val TRAIL_STEP = 1f

        /** How close to a rival's line (its centre) you have to get to cut it. */
        const val TRAIL_TOUCH_DISTANCE = 2f

        /** Players closer than this run into each other. */
        const val HEAD_ON_DISTANCE = 4f

        /** Fewer cells than this is not a territory any more. */
        const val MIN_TERRITORY_CELLS = 12

        private const val EDGE_MARGIN = 1.6f

        /** The starting ring's distance from the middle, as a share of the page's radius. */
        private const val SPAWN_RING_MIN = 0.50f
        private const val SPAWN_RING_MAX = 0.66f

        private const val ANNOUNCED_TRAIL_POINTS = 6
        private const val FORGIVEN_TRAIL_POINTS = 8
        private val FOUR_PLAYER_SLOTS = intArrayOf(0, 2, 1, 3)
    }
}

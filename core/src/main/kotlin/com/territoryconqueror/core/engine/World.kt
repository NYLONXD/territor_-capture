package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.EliminationReason
import com.territoryconqueror.core.model.EndReason
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.Grid
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.core.model.MatchResult
import com.territoryconqueror.core.model.MatchRules
import com.territoryconqueror.core.model.Player
import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.core.model.PlayerStanding
import com.territoryconqueror.core.model.SelfTrailRule
import kotlin.math.abs
import kotlin.math.max

/**
 * The complete simulation of one match. Pure Kotlin, single-threaded, deterministic.
 *
 * Call [step] exactly once per fixed timestep (1 / [GameConfig.ticksPerSecond] seconds).
 * Every tick runs this pipeline, processing players in id order:
 *
 * 1. **Steering + movement**: each living player asks its [Steering] for a direction, turns if legal
 *    and advances. Speeds are below one cell per tick, so every crossed cell is processed (swept).
 * 2. **Collisions**, resolved simultaneously against the trails as they were at the start of the tick.
 * 3. **Trails + captures** for the survivors.
 * 4. **Match end** checks.
 *
 * Rendering and UI only *read* this object, on the same thread, between steps.
 */
class World(
    val config: GameConfig,
    private val steerings: Array<out Steering>,
    spawnTerritories: Boolean = true,
) {
    val grid = Grid(config.boardWidth, config.boardHeight)

    /** Players `0 until config.humanCount` are human; the rest are bots. */
    val players: Array<Player> = Array(config.playerCount) { id ->
        val human = id < config.humanCount
        Player(id = id, isHuman = human, cellCapacity = grid.cellCount).apply {
            speed = if (human) config.humanSpeed else config.aiSpeed
        }
    }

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

    private val captureEngine = CaptureEngine(grid, config.captureEnemyTerritory)
    private val pendingEvents = ArrayList<GameEvent>()

    private val eliminationMarked = BooleanArray(config.playerCount)
    private val eliminationBy = IntArray(config.playerCount)
    private val eliminationReason = arrayOfNulls<EliminationReason>(config.playerCount)

    init {
        require(steerings.size == config.playerCount) { "Exactly ${config.playerCount} steerings are required" }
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

    /** Starting positions spread evenly for 2, 3 or 4 players. */
    private fun spawnDefaultLayout() {
        val w = config.boardWidth
        val h = config.boardHeight
        fun col(f: Float) = (w * f).toInt()
        fun row(f: Float) = (h * f).toInt()
        when (config.playerCount) {
            2 -> {
                spawn(0, col(0.22f), h / 2, Direction.RIGHT)
                spawn(1, col(0.78f), h / 2, Direction.LEFT)
            }

            3 -> {
                spawn(0, col(0.2f), h / 2, Direction.RIGHT)
                spawn(1, col(0.78f), row(0.22f), Direction.LEFT)
                spawn(2, col(0.78f), row(0.78f), Direction.LEFT)
            }

            else -> {
                // Opposite corners first, so a 4-seat layout never puts players 0 and 1 side by side.
                spawn(0, col(0.22f), row(0.22f), Direction.RIGHT)
                spawn(1, col(0.78f), row(0.78f), Direction.LEFT)
                spawn(2, col(0.78f), row(0.22f), Direction.LEFT)
                spawn(3, col(0.22f), row(0.78f), Direction.RIGHT)
            }
        }
    }

    /** Gives [playerId] a rounded-square starting territory centred on (cx, cy) and places them there. */
    fun spawn(playerId: Int, cx: Int, cy: Int, facing: Direction) {
        val r = config.startTerritoryRadius
        for (dy in -r..r) {
            for (dx in -r..r) {
                if (abs(dx) == r && abs(dy) == r) continue
                val x = cx + dx
                val y = cy + dy
                if (!grid.inBounds(x, y)) continue
                // Small staggered delay so territories "grow in" during the countdown.
                grid.setOwner(grid.index(x, y), playerId, tick + 12 + (abs(dx) + abs(dy)) * 4)
            }
        }
        placePlayer(playerId, cx, cy, facing)
    }

    /** Puts a player on a cell centre (also used by tests to build scenarios). */
    fun placePlayer(playerId: Int, x: Int, y: Int, facing: Direction) {
        require(grid.inBounds(x, y)) { "Player placed outside the board" }
        players[playerId].apply {
            this.x = x
            this.y = y
            direction = facing
            progress = 0f
            isMoving = true
            prevRenderX = x.toFloat()
            prevRenderY = y.toFloat()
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
            p.prevRenderX = p.renderX
            p.prevRenderY = p.renderY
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
        for (p in players) {
            p.enteredCell = false
            p.hitOwnTrail = false
        }

        // 1. Steering + movement
        for (p in players) {
            if (!p.alive) continue
            movePlayer(p, steerings[p.id].desiredDirection(this, p))
        }

        // 2. Collisions (simultaneous)
        resolveCollisions()

        // 3. Trails and captures (deterministic id order)
        for (p in players) {
            if (p.alive && p.enteredCell) processCellEntry(p)
        }

        // 4. Bookkeeping
        for (p in players) {
            if (!p.alive) continue
            val owned = grid.ownedCount(p.id)
            if (owned > p.peakCells) p.peakCells = owned
        }
    }

    private fun movePlayer(p: Player, desired: Direction?) {
        if (desired != null && desired != p.direction) tryTurn(p, desired)

        val nextX = p.x + p.direction.dx
        val nextY = p.y + p.direction.dy
        if (!grid.inBounds(nextX, nextY)) {
            // Board edge ahead: wait on the edge cell until steered elsewhere.
            p.progress = 0f
            p.isMoving = false
            return
        }
        p.isMoving = true
        p.progress += p.speed / config.ticksPerSecond
        if (p.progress >= 1f) {
            p.progress -= 1f
            p.x = nextX
            p.y = nextY
            p.enteredCell = true
        }
    }

    private fun tryTurn(p: Player, desired: Direction) {
        if (!grid.inBounds(p.x + desired.dx, p.y + desired.dy)) return
        if (desired == p.direction.opposite) {
            // Reversing onto your own trail would be instant self-collision, so it is only
            // allowed while safe at home. Negating progress keeps the on-screen position continuous.
            if (p.trailLength > 0) return
            p.direction = desired
            p.progress = -p.progress
        } else {
            // Perpendicular turn: accepted near the cell centre (snap back to it), otherwise
            // the steering keeps asking and the turn happens at the next cell.
            if (p.progress > config.turnWindow) return
            p.direction = desired
            p.progress = 0f
        }
        if (p.isHuman) emit(GameEvent.TurnTaken(p.id))
    }

    private fun resolveCollisions() {
        eliminationMarked.fill(false)

        // Trail contacts, judged against trails as they were before this tick.
        for (p in players) {
            if (!p.alive || !p.enteredCell) continue
            val trailOwner = grid.trail[grid.index(p.x, p.y)]
            if (trailOwner == PlayerIds.NONE) continue
            if (trailOwner == p.id) {
                p.hitOwnTrail = true
                if (config.selfTrailRule == SelfTrailRule.ELIMINATE) {
                    mark(p.id, p.id, EliminationReason.OWN_TRAIL)
                }
            } else if (players[trailOwner].alive) {
                mark(trailOwner, p.id, EliminationReason.TRAIL_CUT)
            }
        }

        // Head-on: two players entering the same cell during the same tick. Standing in your
        // own territory protects you; anyone else in that cell is eliminated.
        for (i in players.indices) {
            val a = players[i]
            if (!a.alive || !a.enteredCell) continue
            for (j in i + 1 until players.size) {
                val b = players[j]
                if (!b.alive || !b.enteredCell) continue
                if (a.x != b.x || a.y != b.y) continue
                val cellOwner = grid.owner[grid.index(a.x, a.y)]
                if (cellOwner != a.id) mark(a.id, b.id, EliminationReason.HEAD_ON)
                if (cellOwner != b.id) mark(b.id, a.id, EliminationReason.HEAD_ON)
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

    private fun processCellEntry(p: Player) {
        val cell = grid.index(p.x, p.y)
        if (p.hitOwnTrail) breakTrail(p)

        if (grid.owner[cell] == p.id) {
            if (p.trailLength > 0) completeTrail(p, cell)
            return
        }

        // Outside own territory: extend (or start) the exposed trail.
        if (p.trailLength == 0) {
            val fromX = p.x - p.direction.dx
            val fromY = p.y - p.direction.dy
            p.trailAnchor = if (grid.inBounds(fromX, fromY) && grid.ownerAt(fromX, fromY) == p.id) {
                grid.index(fromX, fromY)
            } else {
                -1
            }
            emit(GameEvent.TrailStarted(p.id))
        }
        // Duplicates are impossible: entering an own-trail cell is handled above as a self-hit.
        p.trail[p.trailLength++] = cell
        grid.setTrail(cell, p.id)
    }

    /** Invalidates the current capture attempt: the trail disappears, nothing is captured. */
    private fun breakTrail(p: Player) {
        clearTrail(p)
        p.lastTrailBreakTick = tick
        emit(GameEvent.TrailBroken(p.id))
    }

    private fun clearTrail(p: Player) {
        for (k in 0 until p.trailLength) {
            val cell = p.trail[k]
            if (grid.trail[cell] == p.id) grid.setTrail(cell, PlayerIds.NONE)
        }
        p.trailLength = 0
        p.trailAnchor = -1
    }

    private fun completeTrail(p: Player, closingCell: Int) {
        val trailCells = p.trailLength
        val capture = captureEngine.closeTrail(p.id, p.trail, p.trailLength, closingCell, tick)
        p.trailLength = 0
        p.trailAnchor = -1
        p.capturedCells += capture.cellsGained
        val gained = capture.cellsGained
        val enclosed = capture.enclosedCells

        // Read everything we need from the shared result before anything else can reuse it.
        var swallowedMask = 0
        for (id in players.indices) if (capture.swallowedTrail[id]) swallowedMask = swallowedMask or (1 shl id)

        emit(GameEvent.TrailCompleted(p.id, trailCells))
        if (gained > 0) emit(GameEvent.TerritoryCaptured(p.id, gained, enclosed))

        for (other in players) {
            if (other.id == p.id || !other.alive) continue
            when {
                swallowedMask and (1 shl other.id) != 0 ->
                    eliminate(other.id, p.id, EliminationReason.ENCLOSED)

                grid.ownedCount(other.id) == 0 ->
                    eliminate(other.id, p.id, EliminationReason.LOST_TERRITORY)
            }
        }
    }

    private fun eliminate(id: Int, by: Int, reason: EliminationReason) {
        val p = players[id]
        if (!p.alive) return
        p.alive = false
        p.isMoving = false
        p.eliminatedBy = by
        p.eliminatedAtTick = tick
        p.cellsAtElimination = grid.ownedCount(id)
        clearTrail(p)

        if (config.releaseTerritoryOnElimination) {
            for (cell in 0 until grid.cellCount) {
                if (grid.owner[cell] == id) {
                    grid.setOwner(cell, PlayerIds.NEUTRAL, Reveal.tickFor(tick, cell, p.x, p.y, grid.width))
                }
            }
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

        val total = grid.cellCount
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
}

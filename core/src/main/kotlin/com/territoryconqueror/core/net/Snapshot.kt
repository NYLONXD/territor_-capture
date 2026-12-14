package com.territoryconqueror.core.net

import com.territoryconqueror.core.engine.Steering
import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.core.model.MatchResult
import com.territoryconqueror.core.model.PlayerIds

/** One player's state inside a [SnapshotFrame]. */
class PlayerFrame(
    val x: Int,
    val y: Int,
    val direction: Direction,
    val progress: Float,
    val isMoving: Boolean,
    val alive: Boolean,
    val trailAnchor: Int,
    /** Keep this many cells of the trail the client already has, then append [trailAppend]. */
    val trailKeep: Int,
    val trailAppend: IntArray,
    val capturedCells: Int,
    val peakCells: Int,
    val eliminations: Int,
    val eliminatedBy: Int,
    val eliminatedAtTick: Int,
    val cellsAtElimination: Int,
    val lastTrailBreakTick: Int,
)

/**
 * A decoded snapshot. A delta frame lists only the cells whose owner changed since the previous
 * snapshot; a [full] frame lists every owned cell and replaces the client's board.
 */
class SnapshotFrame(
    val full: Boolean,
    val tick: Int,
    val phase: MatchPhase,
    val countdownTicksLeft: Int,
    val remainingTicks: Int,
    val playingTicks: Int,
    val finishedAtTick: Int,
    val players: List<PlayerFrame>,
    val cellCount: Int,
    val cellIndex: IntArray,
    val cellOwner: IntArray,
    val cellChangeTick: IntArray,
    val events: List<GameEvent>,
    /** Present in full frames once the match is over (delta frames carry it as an event). */
    val result: MatchResult?,
)

/**
 * Server side: turns the authoritative [World] into snapshot messages.
 *
 * It remembers what it last sent (cell owners and trails), so a delta carries only changes. Every
 * client in a room receives the same delta bytes. A client that joins late or fell behind gets
 * one [encodeFull] and then continues with the shared deltas.
 */
class SnapshotEncoder(private val world: World) {
    private val grid = world.grid
    private val sentOwner = IntArray(grid.cellCount) { PlayerIds.NEUTRAL } // a fresh client board
    private val sentTrail = Array(world.players.size) { IntArray(grid.cellCount) }
    private val sentTrailLength = IntArray(world.players.size)
    private val events = ArrayList<GameEvent>()
    private val writer = ByteWriter(4096)
    private val changed = IntArray(grid.cellCount)

    /** Queue events produced by the world since the last snapshot. */
    fun addEvents(newEvents: List<GameEvent>) {
        events.addAll(newEvents)
    }

    /** The next delta, shared by every synced client. Advances the baseline. */
    fun encodeDelta(): ByteArray {
        var changes = 0
        val owner = grid.owner
        for (i in 0 until grid.cellCount) {
            if (owner[i] != sentOwner[i]) {
                changed[changes++] = i
                sentOwner[i] = owner[i]
            }
        }
        val w = writer
        w.reset()
        writeHeader(w, full = false, hasResult = false)
        for (p in world.players) {
            val previous = sentTrail[p.id]
            val previousLength = sentTrailLength[p.id]
            var keep = 0
            val max = minOf(previousLength, p.trailLength)
            while (keep < max && previous[keep] == p.trail[keep]) keep++
            writePlayer(w, p.id, keep)
            p.trail.copyInto(previous, 0, 0, p.trailLength)
            sentTrailLength[p.id] = p.trailLength
        }
        writeCells(w, changed, changes)
        w.varInt(events.size)
        for (e in events) Protocol.writeEvent(w, e)
        events.clear()
        return w.toByteArray()
    }

    /**
     * The complete state, for a client that has nothing (or stale data). Call it right after
     * [encodeDelta] in the same tick, so it matches the baseline the next delta builds on.
     */
    fun encodeFull(): ByteArray {
        var count = 0
        val owner = grid.owner
        for (i in 0 until grid.cellCount) if (owner[i] != PlayerIds.NEUTRAL) changed[count++] = i
        val w = ByteWriter(1024 + count * 4)
        val result = world.result
        writeHeader(w, full = true, hasResult = result != null)
        for (p in world.players) writePlayer(w, p.id, keep = 0)
        writeCells(w, changed, count)
        w.varInt(0) // events are not replayed
        if (result != null) Protocol.writeResult(w, result)
        return w.toByteArray()
    }

    private fun writeHeader(w: ByteWriter, full: Boolean, hasResult: Boolean) {
        w.byte(Protocol.S_SNAPSHOT)
        w.byte((if (full) 1 else 0) or (if (hasResult) 2 else 0))
        w.varInt(world.tick)
        w.enum(world.phase)
        w.varInt(world.countdownTicksLeft.coerceAtLeast(0))
        w.varInt(world.remainingTicks.coerceAtLeast(0))
        w.varInt(world.playingTicks)
        w.zigZag(world.finishedAtTick - world.tick)
        w.byte(world.players.size)
    }

    private fun writePlayer(w: ByteWriter, id: Int, keep: Int) {
        val p = world.players[id]
        val tick = world.tick
        w.byte(p.x)
        w.byte(p.y)
        w.byte(p.direction.ordinal or (if (p.isMoving) 4 else 0) or (if (p.alive) 8 else 0))
        w.u16((p.progress.coerceIn(0f, 1f) * 65535f).toInt())
        w.varInt(p.trailAnchor + 1)
        w.varInt(keep)
        w.varInt(p.trailLength - keep)
        for (k in keep until p.trailLength) w.u16(p.trail[k])
        w.varInt(p.capturedCells)
        w.varInt(p.peakCells)
        w.varInt(p.eliminations)
        w.byte(p.eliminatedBy)
        w.zigZag(p.eliminatedAtTick - tick)
        w.varInt(p.cellsAtElimination)
        w.zigZag(p.lastTrailBreakTick - tick)
    }

    private fun writeCells(w: ByteWriter, cells: IntArray, count: Int) {
        val tick = world.tick
        w.varInt(count)
        for (k in 0 until count) {
            val i = cells[k]
            w.u16(i)
            w.byte(grid.owner[i])
            w.zigZag(grid.changeTick[i] - tick)
        }
    }
}

internal object SnapshotCodec {
    fun decode(r: ByteReader): SnapshotFrame {
        val flags = r.uByte()
        if (flags and 3.inv() != 0) throw ProtocolException("Unknown snapshot flags")
        val full = flags and 1 != 0
        val hasResult = flags and 2 != 0
        val tick = r.varInt()
        val phase = r.enum(MatchPhase.entries.toTypedArray())
        val countdown = r.varInt()
        val remaining = r.varInt()
        val playing = r.varInt()
        val finishedAt = r.zigZag() + tick
        val playerCount = r.uByte()
        if (playerCount !in 2..PlayerIds.MAX) throw ProtocolException("Bad player count")
        val players = List(playerCount) {
            val x = r.uByte()
            val y = r.uByte()
            val bits = r.uByte()
            if (bits and 0xF0 != 0) throw ProtocolException("Bad player flags")
            val progress = r.u16() / 65535f
            val anchor = r.varInt() - 1
            val keep = r.varInt()
            val append = IntArray(r.count(MAX_CELLS)) { r.u16() }
            PlayerFrame(
                x = x, y = y,
                direction = Direction.entries[bits and 3],
                progress = progress,
                isMoving = bits and 4 != 0,
                alive = bits and 8 != 0,
                trailAnchor = anchor,
                trailKeep = keep,
                trailAppend = append,
                capturedCells = r.varInt(),
                peakCells = r.varInt(),
                eliminations = r.varInt(),
                eliminatedBy = r.byte(),
                eliminatedAtTick = r.zigZag() + tick,
                cellsAtElimination = r.varInt(),
                lastTrailBreakTick = r.zigZag() + tick,
            )
        }
        val cellCount = r.count(MAX_CELLS)
        val index = IntArray(cellCount)
        val owner = IntArray(cellCount)
        val changeTick = IntArray(cellCount)
        for (k in 0 until cellCount) {
            index[k] = r.u16()
            owner[k] = r.byte()
            if (owner[k] < PlayerIds.NEUTRAL || owner[k] >= playerCount) throw ProtocolException("Bad owner")
            changeTick[k] = r.zigZag() + tick
        }
        val eventCount = r.count(MAX_EVENTS)
        val events = List(eventCount) { Protocol.readEvent(r, playerCount) }
        val result = if (hasResult) Protocol.readResult(r, playerCount) else null
        r.requireEnd()
        return SnapshotFrame(
            full, tick, phase, countdown, remaining, playing, finishedAt, players,
            cellCount, index, owner, changeTick, events, result,
        )
    }

    private const val MAX_CELLS = 255 * 255
    private const val MAX_EVENTS = 4096
}

/**
 * Client side: a [World] that is never stepped locally. It mirrors the server by applying
 * snapshots, so the regular renderer and HUD can draw it unchanged.
 */
class SnapshotApplier(val config: GameConfig) {

    val world = World(config, Array(config.playerCount) { NO_STEERING }, spawnTerritories = false)

    /** Tick of the snapshot applied before the current one (for interpolation). */
    var previousTick: Int = 0
        private set

    private var hasState = false

    /**
     * Applies [frame] to [world]. Events in the frame are added to [events].
     * @throws ProtocolException if the frame does not fit this match (wrong size, unsynced delta).
     */
    fun apply(frame: SnapshotFrame, events: MutableList<GameEvent>) {
        val grid = world.grid
        if (frame.players.size != world.players.size) throw ProtocolException("Snapshot is for another match")
        if (!frame.full && !hasState && frame.tick > 0) throw ProtocolException("Delta before any full state")
        val snap = !hasState || frame.full // nothing to interpolate from

        previousTick = if (snap) frame.tick else world.tick

        // 1. Players (positions; interpolation runs from the previous snapshot to this one).
        for ((id, f) in frame.players.withIndex()) {
            val p = world.players[id]
            if (snap) {
                p.prevRenderX = f.x + f.direction.dx * f.progress
                p.prevRenderY = f.y + f.direction.dy * f.progress
            } else {
                p.prevRenderX = p.renderX
                p.prevRenderY = p.renderY
            }
            if (f.x >= grid.width || f.y >= grid.height) throw ProtocolException("Player off the board")
            p.x = f.x
            p.y = f.y
            p.direction = f.direction
            p.progress = f.progress
            p.isMoving = f.isMoving
            p.alive = f.alive
            p.trailAnchor = f.trailAnchor
            p.capturedCells = f.capturedCells
            p.peakCells = f.peakCells
            p.eliminations = f.eliminations
            p.eliminatedBy = f.eliminatedBy
            p.eliminatedAtTick = f.eliminatedAtTick
            p.cellsAtElimination = f.cellsAtElimination
            p.lastTrailBreakTick = f.lastTrailBreakTick
        }

        // 2. Board.
        if (frame.full) {
            grid.clear()
            for (p in world.players) p.trailLength = 0
        }
        for (k in 0 until frame.cellCount) {
            val i = frame.cellIndex[k]
            if (i >= grid.cellCount) throw ProtocolException("Cell off the board")
            grid.setOwner(i, frame.cellOwner[k], frame.cellChangeTick[k])
        }

        // 3. Trails: remove everyone's dropped cells first, then append (a cell can change hands).
        for ((id, f) in frame.players.withIndex()) {
            val p = world.players[id]
            if (f.trailKeep > p.trailLength) throw ProtocolException("Trail out of sync")
            for (k in f.trailKeep until p.trailLength) {
                val c = p.trail[k]
                if (grid.trail[c] == id) grid.setTrail(c, PlayerIds.NONE)
            }
            p.trailLength = f.trailKeep
        }
        for ((id, f) in frame.players.withIndex()) {
            val p = world.players[id]
            if (p.trailLength + f.trailAppend.size > p.trail.size) throw ProtocolException("Trail too long")
            for (c in f.trailAppend) {
                if (c >= grid.cellCount) throw ProtocolException("Trail off the board")
                p.trail[p.trailLength++] = c
                grid.setTrail(c, id)
            }
        }

        // 4. Match state.
        world.tick = frame.tick
        world.phase = frame.phase
        world.countdownTicksLeft = frame.countdownTicksLeft
        world.remainingTicks = frame.remainingTicks
        world.playingTicks = frame.playingTicks
        world.finishedAtTick = frame.finishedAtTick
        if (frame.result != null) world.result = frame.result
        for (e in frame.events) {
            if (e is GameEvent.MatchFinished) world.result = e.result
            events += e
        }
        hasState = true
    }

    private companion object {
        val NO_STEERING = Steering { _, _ -> null }
    }
}

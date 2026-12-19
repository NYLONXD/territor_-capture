package com.genoma.territoryconqueror.core.net

import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Trail
import kotlin.math.PI
import kotlin.math.roundToInt

/** One player's state inside a [SnapshotFrame]. */
class PlayerFrame(
    val x: Float,
    val y: Float,
    val heading: Float,
    val alive: Boolean,
    /** Keep this many points of the trail the client already has, then append the new ones. */
    val trailKeep: Int,
    val trailX: FloatArray,
    val trailY: FloatArray,
    val capturedCells: Int,
    val peakCells: Int,
    val eliminations: Int,
    val eliminatedBy: Int,
    val eliminatedAtTick: Int,
    val cellsAtElimination: Int,
    val lastTrailBreakTick: Int,
)

/**
 * Land that changed hands, as runs of neighbouring cells with the same new owner. A capture of
 * thousands of cells is only a few runs per row.
 */
class CellRuns(val start: IntArray, val length: IntArray, val owner: IntArray) {
    val count: Int get() = start.size
}

/**
 * A decoded snapshot. A delta frame lists only the land whose owner changed since the previous
 * snapshot; a [full] frame lists all owned land and replaces the client's page.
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
    val land: CellRuns,
    val events: List<GameEvent>,
    /** Present in full frames once the match is over (delta frames carry it as an event). */
    val result: MatchResult?,
)

/**
 * Server side: turns the authoritative [World] into snapshot messages.
 *
 * It remembers what it last sent (owners and trails), so a delta carries only changes. Every
 * client in a room receives the same delta bytes. A client that joins late or fell behind gets
 * one [encodeFull] and then continues with the shared deltas.
 */
class SnapshotEncoder(private val world: World) {
    private val grid = world.grid
    private val sentOwner = world.grid.owner.copyOf().also { owner -> // a fresh client page
        for (i in owner.indices) if (owner[i] != PlayerIds.OUTSIDE) owner[i] = PlayerIds.NEUTRAL
    }
    private val sentTrail = Array(world.players.size) { Trail() }
    private val events = ArrayList<GameEvent>()
    private val writer = ByteWriter(4096)
    private val runStart = IntArray(grid.cellCount)
    private val runLength = IntArray(grid.cellCount)

    /** Queue events produced by the world since the last snapshot. */
    fun addEvents(newEvents: List<GameEvent>) {
        events.addAll(newEvents)
    }

    /** The next delta, shared by every synced client. Advances the baseline. */
    fun encodeDelta(): ByteArray {
        val w = writer
        w.reset()
        writeHeader(w, full = false, hasResult = false)
        for (p in world.players) {
            val previous = sentTrail[p.id]
            val keep = commonPoints(previous, p.trail)
            writePlayer(w, p.id, keep)
            previous.truncate(keep)
            for (k in keep until p.trail.size) previous.add(p.trail.x(k), p.trail.y(k))
        }
        val owner = grid.owner
        writeRuns(w) { owner[it] != sentOwner[it] }
        owner.copyInto(sentOwner)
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
        val w = ByteWriter(4096)
        val result = world.result
        writeHeader(w, full = true, hasResult = result != null)
        for (p in world.players) writePlayer(w, p.id, keep = 0)
        val owner = grid.owner
        writeRuns(w) { owner[it] >= 0 }
        w.varInt(0) // events are not replayed
        if (result != null) Protocol.writeResult(w, result)
        return w.toByteArray()
    }

    /** How many points at the start of both trails are the same. */
    private fun commonPoints(a: Trail, b: Trail): Int {
        val max = minOf(a.size, b.size)
        var k = 0
        while (k < max && a.x(k) == b.x(k) && a.y(k) == b.y(k)) k++
        return k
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
        w.position(p.x)
        w.position(p.y)
        w.u16((p.heading / (2 * PI) * 65536).roundToInt().mod(65536))
        w.bool(p.alive)
        w.varInt(keep)
        w.varInt(p.trail.size - keep)
        for (k in keep until p.trail.size) {
            w.position(p.trail.x(k))
            w.position(p.trail.y(k))
        }
        w.varInt(p.capturedCells)
        w.varInt(p.peakCells)
        w.varInt(p.eliminations)
        w.byte(p.eliminatedBy)
        w.zigZag(p.eliminatedAtTick - tick)
        w.varInt(p.cellsAtElimination)
        w.zigZag(p.lastTrailBreakTick - tick)
    }

    /** Writes the owners of all cells that are [included], as runs: gap, length, owner. */
    private inline fun writeRuns(w: ByteWriter, included: (Int) -> Boolean) {
        val owner = grid.owner
        var runs = 0
        var i = 0
        while (i < grid.cellCount) {
            if (!included(i)) {
                i++
                continue
            }
            val start = i
            while (i < grid.cellCount && owner[i] == owner[start] && included(i)) i++
            runStart[runs] = start
            runLength[runs++] = i - start
        }
        w.varInt(runs)
        var end = 0
        for (k in 0 until runs) {
            w.varInt(runStart[k] - end)
            w.varInt(runLength[k])
            w.byte(owner[runStart[k]])
            end = runStart[k] + runLength[k]
        }
    }
}

private fun ByteWriter.position(value: Float) = u16((value * Trail.PRECISION).roundToInt().coerceIn(0, 0xFFFF))
private fun ByteReader.position(): Float = u16() / Trail.PRECISION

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
            val x = r.position()
            val y = r.position()
            val heading = Heading.normalize((r.u16() * 2 * PI / 65536).toFloat())
            val alive = r.bool()
            val keep = r.varInt()
            val points = r.count(MAX_TRAIL_POINTS)
            if (points * 4 > r.remaining) throw ProtocolException("Message truncated")
            val trailX = FloatArray(points)
            val trailY = FloatArray(points)
            for (k in 0 until points) {
                trailX[k] = r.position()
                trailY[k] = r.position()
            }
            PlayerFrame(
                x = x, y = y,
                heading = heading,
                alive = alive,
                trailKeep = keep,
                trailX = trailX,
                trailY = trailY,
                capturedCells = r.varInt(),
                peakCells = r.varInt(),
                eliminations = r.varInt(),
                eliminatedBy = r.byte(),
                eliminatedAtTick = r.zigZag() + tick,
                cellsAtElimination = r.varInt(),
                lastTrailBreakTick = r.zigZag() + tick,
            )
        }
        val land = readRuns(r, playerCount)
        val eventCount = r.count(MAX_EVENTS)
        val events = List(eventCount) { Protocol.readEvent(r, playerCount) }
        val result = if (hasResult) Protocol.readResult(r, playerCount) else null
        r.requireEnd()
        return SnapshotFrame(full, tick, phase, countdown, remaining, playing, finishedAt, players, land, events, result)
    }

    private fun readRuns(r: ByteReader, playerCount: Int): CellRuns {
        val runs = r.count(MAX_CELLS)
        if (runs * 3 > r.remaining) throw ProtocolException("Message truncated") // at least 3 bytes each
        val start = IntArray(runs)
        val length = IntArray(runs)
        val owner = IntArray(runs)
        var end = 0
        for (k in 0 until runs) {
            start[k] = end + r.count(MAX_CELLS)
            length[k] = r.count(MAX_CELLS)
            owner[k] = r.byte()
            end = start[k] + length[k]
            if (end > MAX_CELLS) throw ProtocolException("Land off the page")
            if (owner[k] < PlayerIds.NEUTRAL || owner[k] >= playerCount) throw ProtocolException("Bad owner")
        }
        return CellRuns(start, length, owner)
    }

    private const val MAX_CELLS = 255 * 255
    private const val MAX_TRAIL_POINTS = 20_000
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

        // 1. Players (drawing interpolates from the previous snapshot to this one).
        for ((id, f) in frame.players.withIndex()) {
            val p = world.players[id]
            if (f.x > grid.size || f.y > grid.size) throw ProtocolException("Player off the page")
            p.prevX = if (snap) f.x else p.x
            p.prevY = if (snap) f.y else p.y
            p.prevHeading = if (snap) f.heading else p.heading
            p.x = f.x
            p.y = f.y
            p.heading = f.heading
            p.alive = f.alive
            p.capturedCells = f.capturedCells
            p.peakCells = f.peakCells
            p.eliminations = f.eliminations
            p.eliminatedBy = f.eliminatedBy
            p.eliminatedAtTick = f.eliminatedAtTick
            p.cellsAtElimination = f.cellsAtElimination
            p.lastTrailBreakTick = f.lastTrailBreakTick

            if (frame.full) p.trail.clear()
            if (f.trailKeep > p.trail.size) throw ProtocolException("Trail out of sync")
            p.trail.truncate(f.trailKeep)
            for (k in f.trailX.indices) p.trail.add(f.trailX[k], f.trailY[k])
        }

        // 2. Land.
        if (frame.full) grid.clear()
        val land = frame.land
        for (k in 0 until land.count) {
            if (land.start[k] + land.length[k] > grid.cellCount) throw ProtocolException("Land off the page")
            for (i in land.start[k] until land.start[k] + land.length[k]) grid.setOwner(i, land.owner[k])
        }

        // 3. Match state.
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
        val NO_STEERING = Steering { _, _ -> Heading.NONE }
    }
}

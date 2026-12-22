package com.genoma.territoryconqueror.server

import com.genoma.territoryconqueror.core.engine.HumanSteering
import com.genoma.territoryconqueror.core.engine.MatchFactory
import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.net.ClientMessage
import com.genoma.territoryconqueror.core.net.ErrorCode
import com.genoma.territoryconqueror.core.net.Member
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.net.RemoteInput
import com.genoma.territoryconqueror.core.net.RoomInfo
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.core.net.RoomState
import com.genoma.territoryconqueror.core.net.SeatSteering
import com.genoma.territoryconqueror.core.net.ServerMessage
import com.genoma.territoryconqueror.core.net.SnapshotEncoder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import org.slf4j.LoggerFactory

internal sealed interface RoomCommand {
    class Join(
        val connection: ClientConnection,
        val name: String,
        val character: String,
        val rejoinToken: String?,
        /** Set by the creator: the room's initial settings. */
        val settings: RoomSettings?,
        /** Completed with null on success, or the error to send. */
        val reply: CompletableDeferred<ServerMessage.Error?>,
    ) : RoomCommand

    class Leave(val connection: ClientConnection) : RoomCommand
    class Disconnected(val connection: ClientConnection) : RoomCommand
    class FromClient(val connection: ClientConnection, val message: ClientMessage) : RoomCommand
    data object Housekeeping : RoomCommand
}

/**
 * A room of up to four players. Runs as an actor: one coroutine owns all of the room's state and
 * processes commands one by one, so nothing here needs locks. During a match the same coroutine
 * steps the authoritative [World] at a fixed rate and streams snapshots to every member.
 */
class Room internal constructor(
    val code: String,
    private val manager: RoomManager,
) {
    private class Seat(val index: Int, var name: String, val character: String, val token: String) {
        var connection: ClientConnection? = null
        var disconnectedAt = 0L
        /** Player id in the current match, or -1. */
        var playerId = -1
        /** Needs a full snapshot before it can follow the shared deltas. */
        var needsFull = false
    }

    private class Match(
        val world: World,
        val encoder: SnapshotEncoder,
        val names: List<String>,
        val characters: List<String>,
        val inputs: Array<RemoteInput?>,
        val seats: Array<SeatSteering?>,
        var nextTickAt: Long,
    )

    private val log = LoggerFactory.getLogger(Room::class.java)
    private val commands = Channel<RoomCommand>(
        capacity = 1024,
        onUndeliveredElement = { command ->
            if (command is RoomCommand.Join) command.reply.complete(ServerMessage.Error(ErrorCode.ROOM_NOT_FOUND, "That room has closed"))
        },
    )
    private val seats = arrayOfNulls<Seat>(RoomInfo.SEATS)
    private var hostSeat = 0
    private var settings = RoomSettings()
    private var match: Match? = null
    private var emptySince = 0L
    private var closed = false
    private lateinit var job: Job

    internal fun start(scope: CoroutineScope) {
        job = scope.launch { run(scope) }
    }

    /** Queues a command for the room. False if the room has closed. */
    internal fun post(command: RoomCommand): Boolean = commands.trySend(command).isSuccess

    // ---------------------------------------------------------------------------------------------
    // Actor loop
    // ---------------------------------------------------------------------------------------------

    private suspend fun run(scope: CoroutineScope) {
        val heartbeat = scope.launch {
            while (true) {
                delay(HOUSEKEEPING_MS)
                commands.trySend(RoomCommand.Housekeeping)
            }
        }
        try {
            while (!closed) {
                val m = match
                if (m == null) {
                    handle(commands.receive())
                    continue
                }
                while (!closed) handle(commands.tryReceive().getOrNull() ?: break)
                if (match !== m) continue

                val now = manager.clock()
                var steps = 0
                while (match === m && now - m.nextTickAt >= 0 && steps < MAX_CATCH_UP_TICKS) {
                    stepMatch(m)
                    m.nextTickAt += manager.tickNanos
                    steps++
                }
                if (steps == MAX_CATCH_UP_TICKS) m.nextTickAt = now + manager.tickNanos // overloaded: skip time

                val wait = m.nextTickAt - manager.clock()
                if (match === m && wait > 0) delay((wait + 999_999) / 1_000_000) else yield()
            }
        } catch (e: Exception) {
            log.error("Room {} crashed", code, e)
        } finally {
            closed = true
            heartbeat.cancel()
            commands.cancel()
            for (seat in seats) seat?.connection?.let {
                it.send(ServerMessage.Error(ErrorCode.ROOM_NOT_FOUND, "The room has closed"))
                it.close()
            }
            manager.remove(this)
        }
    }

    private fun handle(command: RoomCommand) {
        when (command) {
            is RoomCommand.Join -> command.reply.complete(join(command))
            is RoomCommand.Leave -> leave(command.connection)
            is RoomCommand.Disconnected -> disconnected(command.connection)
            is RoomCommand.FromClient -> fromClient(command.connection, command.message)
            RoomCommand.Housekeeping -> housekeeping()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Membership
    // ---------------------------------------------------------------------------------------------

    private fun join(command: RoomCommand.Join): ServerMessage.Error? {
        val connection = command.connection

        // Reclaiming a seat after a dropped connection.
        val token = command.rejoinToken
        val returning = if (token != null) seats.firstOrNull { it?.token == token } else null
        if (returning != null) {
            val old = returning.connection
            returning.connection = connection
            if (old != null && old !== connection) old.close()
            val m = match
            if (m != null && returning.playerId >= 0) {
                m.inputs[returning.playerId]?.clear()
                m.seats[returning.playerId]?.useHuman()
                connection.send(ServerMessage.MatchStart(m.world.config, m.names, m.characters, returning.playerId))
                returning.needsFull = true
            }
            if (returning.index != hostSeat && hostAway(manager.clock())) hostSeat = returning.index
            log.info("Room {}: seat {} reconnected", code, returning.index)
            broadcastRoom()
            return null
        }

        if (match != null) return ServerMessage.Error(ErrorCode.MATCH_IN_PROGRESS, "A match is in progress. Try again when it ends.")
        val free = seats.indexOfFirst { it == null }
        if (free < 0) return ServerMessage.Error(ErrorCode.ROOM_FULL, "That room is full")

        val firstMember = seats.all { it == null }
        if (firstMember && command.settings != null) settings = command.settings
        val seat = Seat(free, uniqueName(command.name), Protocol.cleanCharacter(command.character), manager.newToken())
        seat.connection = connection
        seats[free] = seat
        if (firstMember || hostAway(manager.clock())) hostSeat = free
        log.info("Room {}: seat {} joined ({} members)", code, free, seats.count { it != null })
        broadcastRoom()
        return null
    }

    private fun uniqueName(name: String): String {
        val taken = seats.mapNotNull { it?.name }.toSet()
        if (name !in taken) return name
        var n = 2
        while (true) {
            val candidate = "${name.take(13)} $n"
            if (candidate !in taken) return candidate
            n++
        }
    }

    private fun leave(connection: ClientConnection) {
        val seat = seatOf(connection) ?: return
        seat.connection = null
        handOverToBot(seat)
        seats[seat.index] = null
        log.info("Room {}: seat {} left", code, seat.index)
        afterMembershipChange()
    }

    private fun disconnected(connection: ClientConnection) {
        val seat = seatOf(connection) ?: return // already replaced by a rejoin, or left
        seat.connection = null
        seat.disconnectedAt = manager.clock()
        handOverToBot(seat)
        log.info("Room {}: seat {} disconnected", code, seat.index)
        afterMembershipChange()
    }

    private fun handOverToBot(seat: Seat) {
        val m = match ?: return
        if (seat.playerId >= 0) {
            m.inputs[seat.playerId]?.clear()
            m.seats[seat.playerId]?.useBot()
        }
    }

    private fun afterMembershipChange() {
        // A host who left for good is replaced at once; one who dropped keeps the role for
        // HOST_GRACE_NANOS (see housekeeping), so a network blip does not cost them the room.
        if (seats[hostSeat] == null) passHostOn()
        if (seats.all { it == null }) {
            closed = true
            return
        }
        broadcastRoom()
    }

    /** The host has left, or has been disconnected for longer than [HOST_GRACE_NANOS]. */
    private fun hostAway(now: Long): Boolean {
        val host = seats[hostSeat] ?: return true
        return host.connection == null && now - host.disconnectedAt > HOST_GRACE_NANOS
    }

    private fun passHostOn() {
        seats.firstOrNull { it?.connection != null }?.let { hostSeat = it.index }
    }

    private fun housekeeping() {
        val now = manager.clock()
        var changed = false
        for (seat in seats) {
            if (seat != null && seat.connection == null && now - seat.disconnectedAt > REJOIN_GRACE_NANOS) {
                seats[seat.index] = null
                changed = true
            }
        }
        if (hostAway(now)) {
            val before = hostSeat
            passHostOn()
            if (hostSeat != before) changed = true
        }
        val anyoneConnected = seats.any { it?.connection != null }
        if (anyoneConnected) {
            emptySince = 0L
        } else {
            if (emptySince == 0L) emptySince = now
            if (now - emptySince > EMPTY_ROOM_GRACE_NANOS || seats.all { it == null }) closed = true
        }
        if (changed && !closed) afterMembershipChange()
    }

    private fun seatOf(connection: ClientConnection): Seat? = seats.firstOrNull { it?.connection === connection }

    // ---------------------------------------------------------------------------------------------
    // Messages from members
    // ---------------------------------------------------------------------------------------------

    private fun fromClient(connection: ClientConnection, message: ClientMessage) {
        val seat = seatOf(connection) ?: return
        when (message) {
            is ClientMessage.Input -> {
                val m = match ?: return
                if (seat.playerId >= 0) m.inputs[seat.playerId]?.onInput(message.heading)
            }

            is ClientMessage.UpdateSettings -> {
                if (seat.index != hostSeat) return notHost(connection)
                if (match != null) return
                settings = message.settings
                broadcastRoom()
            }

            ClientMessage.StartMatch -> {
                if (seat.index != hostSeat) return notHost(connection)
                if (match == null) startMatch(connection)
            }

            else -> connection.send(ServerMessage.Error(ErrorCode.BAD_REQUEST, "Unexpected message"))
        }
    }

    private fun notHost(connection: ClientConnection) {
        connection.send(ServerMessage.Error(ErrorCode.NOT_HOST, "Only the host can do that"))
    }

    // ---------------------------------------------------------------------------------------------
    // Match
    // ---------------------------------------------------------------------------------------------

    private fun startMatch(requester: ClientConnection) {
        val players = seats.filterNotNull().filter { it.connection != null }.sortedBy { it.index }
        val humans = players.size
        val playerCount = settings.playerCount(humans)
        if (playerCount < 2) {
            requester.send(ServerMessage.Error(ErrorCode.NOT_ENOUGH_PLAYERS, "You need a friend in the room, or turn on bots"))
            return
        }

        val config = GameConfig(
            boardSize = settings.mapSize.cells,
            difficulty = settings.difficulty,
            matchDurationSeconds = settings.matchDurationSeconds,
            captureEnemyTerritory = settings.captureEnemyTerritory,
            playerCount = playerCount,
            humanCount = humans,
            rules = MatchRules.ROOM,
            seed = manager.nextSeed(),
        )
        for (seat in seats) seat?.playerId = -1
        players.forEachIndexed { id, seat -> seat.playerId = id }

        val inputs = arrayOfNulls<RemoteInput>(playerCount)
        val seatSteerings = arrayOfNulls<SeatSteering>(playerCount)
        val steerings = Array<Steering>(playerCount) { id ->
            if (id < humans) {
                val input = RemoteInput().also { inputs[id] = it }
                SeatSteering(HumanSteering(input)) { MatchFactory.bot(config, id) }.also { seatSteerings[id] = it }
            } else {
                MatchFactory.bot(config, id)
            }
        }
        val names = List(playerCount) { id -> if (id < humans) players[id].name else Protocol.BOT_NAMES[id] }
        val characters = List(playerCount) { id -> if (id < humans) players[id].character else Protocol.BOT_CHARACTERS[id] }
        // Every character's perk applies here, on the server, the same as in a solo match.
        val world = World(config, steerings, perks = characters.map(CharacterPerks::of))
        val m = Match(world, SnapshotEncoder(world), names, characters, inputs, seatSteerings, manager.clock() + manager.tickNanos)
        match = m
        log.info("Room {}: match started ({} humans, {} players, capture enemy {})", code, humans, playerCount, settings.captureEnemyTerritory)

        broadcastRoom()
        for (seat in players) {
            seat.needsFull = false
            seat.connection?.send(ServerMessage.MatchStart(config, names, characters, seat.playerId))
        }
        broadcastSnapshot(m) // tick 0: the starting territories, so the board shows during the countdown
    }

    private val tickEvents = ArrayList<GameEvent>()

    private fun stepMatch(m: Match) {
        val world = m.world
        world.step()
        world.drainEventsTo(tickEvents)
        m.encoder.addEvents(tickEvents)
        val finished = tickEvents.any { it is GameEvent.MatchFinished }
        tickEvents.clear()

        val over = finished || world.phase == MatchPhase.FINISHED
        if (over || world.tick % SNAPSHOT_INTERVAL_TICKS == 0) broadcastSnapshot(m, final = over)
        if (over) endMatch()
    }

    /**
     * Sends this tick's delta to every member who is in sync. A member who fell behind gets a
     * full snapshot instead once their queue has room. The final snapshot of a match always
     * arrives (it carries the result), so it is sent reliably.
     */
    private fun broadcastSnapshot(m: Match, final: Boolean = false) {
        val delta = m.encoder.encodeDelta()
        var full: ByteArray? = null
        fun full(): ByteArray = full ?: m.encoder.encodeFull().also { full = it }
        for (seat in seats) {
            if (seat == null || seat.playerId < 0) continue
            val connection = seat.connection ?: continue
            if (!seat.needsFull && connection.trySendSnapshot(delta)) continue
            seat.needsFull = !(if (final) connection.sendReliable(full()) else connection.trySendSnapshot(full()))
        }
    }

    private fun endMatch() {
        val m = match ?: return
        log.info("Room {}: match finished ({})", code, m.world.result?.reason)
        match = null
        for (seat in seats) seat?.playerId = -1
        broadcastRoom()
    }

    // ---------------------------------------------------------------------------------------------

    private fun roomInfo(): RoomInfo = RoomInfo(
        code = code,
        state = if (match != null) RoomState.PLAYING else RoomState.LOBBY,
        hostSeat = hostSeat,
        settings = settings,
        members = seats.filterNotNull().map { Member(it.index, it.name, it.connection != null, it.character) },
    )

    private fun broadcastRoom() {
        val info = roomInfo()
        for (seat in seats) {
            seat?.connection?.send(ServerMessage.RoomUpdate(info, seat.index, seat.token))
        }
    }

    internal companion object {
        const val SNAPSHOT_INTERVAL_TICKS = 2
        const val MAX_CATCH_UP_TICKS = 8
        const val HOUSEKEEPING_MS = 1000L
        const val REJOIN_GRACE_NANOS = 90_000_000_000L
        const val HOST_GRACE_NANOS = 15_000_000_000L
        const val EMPTY_ROOM_GRACE_NANOS = 60_000_000_000L
    }
}

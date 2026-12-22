package com.genoma.territoryconqueror.core.net

import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.EliminationReason
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerStanding
import com.genoma.territoryconqueror.core.model.SelfTrailRule
import kotlin.math.PI
import kotlin.math.roundToInt

/**
 * Online rooms protocol: binary messages, one per WebSocket frame. The first byte is the message type.
 *
 * Flow:
 * 1. The client sends [ClientMessage.CreateRoom] or [ClientMessage.JoinRoom].
 * 2. The server answers with [ServerMessage.RoomUpdate] (and again whenever the room changes) or
 *    [ServerMessage.Error].
 * 3. The host sends [ClientMessage.StartMatch]. Every member gets [ServerMessage.MatchStart], then a
 *    stream of [ServerMessage.Snapshot]s from the server's authoritative simulation. Clients send
 *    [ClientMessage.Input] whenever their joystick moves.
 * 4. After the match the room returns to the lobby (a RoomUpdate) and the host can start again.
 */
object Protocol {
    /**
     * Bump on any incompatible change. Version 3 added the page size and the number of bots to
     * [RoomSettings].
     */
    const val VERSION = 3

    /**
     * The oldest app version the server still serves. Version 2 apps know bots only as on (3) or off
     * and nothing about page sizes, but they can play any match: its config says how large it is.
     */
    const val OLDEST_VERSION = 2

    const val MAX_NAME_LENGTH = 16
    const val ROOM_CODE_LENGTH = 5

    /** Room codes avoid look-alike characters (0/O, 1/I/L). */
    const val ROOM_CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** Largest frame a client may send. Client messages are tiny. */
    const val MAX_CLIENT_FRAME = 512

    private const val MAX_STRING_BYTES = 256
    private const val TOKEN_BYTES = 64

    // Client -> server
    private const val C_CREATE = 1
    private const val C_JOIN = 2
    private const val C_LEAVE = 3
    private const val C_SETTINGS = 4
    private const val C_START = 5
    private const val C_INPUT = 6
    private const val C_PING = 7

    // Server -> client
    private const val S_ERROR = 64
    private const val S_ROOM = 65
    private const val S_MATCH_START = 66
    internal const val S_SNAPSHOT = 67
    private const val S_PONG = 68

    /** Bots in rooms are named after their colour (player ids 0-3: glacier, ember, saffron, iris). */
    val BOT_NAMES = listOf("Glacier bot", "Ember bot", "Saffron bot", "Iris bot")

    /** The characters bots play as in rooms, by player id (see GameCharacters in the app). */
    val BOT_CHARACTERS = listOf("robot", "ghost", "beetle", "octopus")

    private const val MAX_CHARACTER_LENGTH = 16

    /**
     * A character id as sent by a client, or "" if it cannot be one. The server does not know the
     * characters; an app that does not know an id shows its default character.
     */
    fun cleanCharacter(raw: String): String =
        raw.takeIf { it.length <= MAX_CHARACTER_LENGTH && it.all { c -> c in 'a'..'z' || c in '0'..'9' || c == '-' } }.orEmpty()

    /** Trims and validates a player name. Returns null if nothing usable is left. */
    fun cleanName(raw: String): String? {
        val cleaned = raw.filter { !it.isISOControl() }.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        return cleaned.take(MAX_NAME_LENGTH)
    }

    /** Normalises user-typed room codes ("ab cd3" -> "ABCD3"). Returns null if it cannot be a code. */
    fun cleanRoomCode(raw: String): String? {
        val code = raw.uppercase().filter { !it.isWhitespace() && it != '-' }
        return code.takeIf { it.length == ROOM_CODE_LENGTH && it.all { c -> c in ROOM_CODE_ALPHABET } }
    }

    // ---------------------------------------------------------------------------------------------
    // Client messages
    // ---------------------------------------------------------------------------------------------

    /** @param version the protocol version of the sending app. */
    fun encode(message: ClientMessage, version: Int = VERSION): ByteArray {
        val w = ByteWriter(64)
        when (message) {
            is ClientMessage.CreateRoom -> {
                w.byte(C_CREATE)
                w.varInt(message.protocolVersion)
                w.string(message.name, MAX_STRING_BYTES)
                w.string(message.character, MAX_STRING_BYTES)
                writeSettings(w, message.settings, message.protocolVersion)
            }

            is ClientMessage.JoinRoom -> {
                w.byte(C_JOIN)
                w.varInt(message.protocolVersion)
                w.string(message.name, MAX_STRING_BYTES)
                w.string(message.character, MAX_STRING_BYTES)
                w.string(message.code, MAX_STRING_BYTES)
                w.string(message.rejoinToken ?: "", TOKEN_BYTES)
            }

            ClientMessage.LeaveRoom -> w.byte(C_LEAVE)
            is ClientMessage.UpdateSettings -> {
                w.byte(C_SETTINGS)
                writeSettings(w, message.settings, version)
            }

            ClientMessage.StartMatch -> w.byte(C_START)
            is ClientMessage.Input -> {
                w.byte(C_INPUT)
                w.byte(headingStep(message.heading))
            }

            is ClientMessage.Ping -> {
                w.byte(C_PING)
                w.int(message.nonce)
            }
        }
        return w.toByteArray()
    }

    /** @param version what the client said it speaks when it created or joined its room. */
    fun decodeClient(bytes: ByteArray, version: Int = VERSION): ClientMessage {
        if (bytes.size > MAX_CLIENT_FRAME) throw ProtocolException("Frame too large")
        val r = ByteReader(bytes)
        val message = when (val type = r.uByte()) {
            C_CREATE -> {
                val spoken = r.varInt()
                ClientMessage.CreateRoom(spoken, r.string(MAX_STRING_BYTES), r.string(MAX_STRING_BYTES), readSettings(r, spoken))
            }
            C_JOIN -> ClientMessage.JoinRoom(
                protocolVersion = r.varInt(),
                name = r.string(MAX_STRING_BYTES),
                character = r.string(MAX_STRING_BYTES),
                code = r.string(MAX_STRING_BYTES),
                rejoinToken = r.string(TOKEN_BYTES).ifEmpty { null },
            )

            C_LEAVE -> ClientMessage.LeaveRoom
            C_SETTINGS -> ClientMessage.UpdateSettings(readSettings(r, version))
            C_START -> ClientMessage.StartMatch
            C_INPUT -> {
                val step = r.uByte()
                if (step >= HEADING_STEPS && step != NO_HEADING) throw ProtocolException("Bad heading")
                ClientMessage.Input(headingOf(step))
            }

            C_PING -> ClientMessage.Ping(r.int())
            else -> throw ProtocolException("Unknown client message $type")
        }
        r.requireEnd()
        return message
    }

    // ---------------------------------------------------------------------------------------------
    // Server messages
    // ---------------------------------------------------------------------------------------------

    /** @param version the protocol version of the client this goes to. */
    fun encode(message: ServerMessage, version: Int = VERSION): ByteArray {
        if (message is ServerMessage.Snapshot) return message.encoded
        val w = ByteWriter(128)
        when (message) {
            is ServerMessage.Error -> {
                w.byte(S_ERROR)
                w.enum(message.code)
                w.string(message.message.take(200), MAX_STRING_BYTES * 4)
            }

            is ServerMessage.RoomUpdate -> {
                w.byte(S_ROOM)
                writeRoom(w, message.room, version)
                w.byte(message.yourSeat)
                w.string(message.rejoinToken, TOKEN_BYTES)
            }

            is ServerMessage.MatchStart -> {
                w.byte(S_MATCH_START)
                writeConfig(w, message.config)
                w.byte(message.names.size)
                for (name in message.names) w.string(name, MAX_STRING_BYTES)
                for (character in message.characters) w.string(character, MAX_STRING_BYTES)
                w.byte(message.yourPlayerId)
            }

            is ServerMessage.Pong -> {
                w.byte(S_PONG)
                w.int(message.nonce)
            }

            is ServerMessage.Snapshot -> error("unreachable")
        }
        return w.toByteArray()
    }

    fun decodeServer(bytes: ByteArray): ServerMessage {
        val r = ByteReader(bytes)
        val message = when (val type = r.uByte()) {
            S_ERROR -> ServerMessage.Error(r.enum(ErrorCode.entries.toTypedArray()), r.string(MAX_STRING_BYTES * 4))
            S_ROOM -> ServerMessage.RoomUpdate(readRoom(r), r.uByte(), r.string(TOKEN_BYTES))
            S_MATCH_START -> {
                val config = readConfig(r)
                val count = r.uByte()
                if (count != config.playerCount) throw ProtocolException("Name count does not match players")
                val names = List(count) { r.string(MAX_STRING_BYTES) }
                val characters = List(count) { r.string(MAX_STRING_BYTES) }
                val you = r.uByte()
                if (you >= config.playerCount) throw ProtocolException("Bad player id")
                ServerMessage.MatchStart(config, names, characters, you)
            }

            S_SNAPSHOT -> return ServerMessage.Snapshot(SnapshotCodec.decode(r), bytes)
            S_PONG -> ServerMessage.Pong(r.int())
            else -> throw ProtocolException("Unknown server message $type")
        }
        r.requireEnd()
        return message
    }

    // ---------------------------------------------------------------------------------------------
    // Shared structures
    // ---------------------------------------------------------------------------------------------

    private const val HEADING_STEPS = 240
    private const val NO_HEADING = 255

    /**
     * A held heading as it travels to the server: one byte, in steps of 1.5 degrees (finer than a
     * thumb). Clients compare these to see whether there is anything new to send.
     */
    fun headingStep(heading: Float): Int {
        if (heading.isNaN()) return NO_HEADING
        return (heading / (2 * PI) * HEADING_STEPS).roundToInt().mod(HEADING_STEPS)
    }

    /** The heading a step stands for. The inverse of [headingStep], up to rounding. */
    fun headingOf(step: Int): Float =
        if (step == NO_HEADING) Heading.NONE else Heading.normalize((step * 2 * PI / HEADING_STEPS).toFloat())

    private fun writeSettings(w: ByteWriter, s: RoomSettings, version: Int) {
        if (version >= 3) w.byte(s.bots) else w.bool(s.bots > 0)
        w.enum(s.difficulty)
        w.varInt(s.matchDurationSeconds)
        w.bool(s.captureEnemyTerritory)
        if (version >= 3) w.enum(s.mapSize)
    }

    private fun readSettings(r: ByteReader, version: Int): RoomSettings {
        val bots = if (version >= 3) r.uByte() else if (r.bool()) RoomSettings.MAX_BOTS else 0
        val difficulty = r.enum(Difficulty.entries.toTypedArray())
        val duration = r.varInt()
        val capture = r.bool()
        val size = if (version >= 3) r.enum(MapSize.entries.toTypedArray()) else MapSize.MEDIUM
        if (duration !in RoomSettings.MATCH_DURATIONS) throw ProtocolException("Unsupported match duration")
        if (bots > RoomSettings.MAX_BOTS) throw ProtocolException("Too many bots")
        return RoomSettings(bots, difficulty, duration, capture, size)
    }

    private fun writeRoom(w: ByteWriter, room: RoomInfo, version: Int) {
        w.string(room.code, MAX_STRING_BYTES)
        w.enum(room.state)
        w.byte(room.hostSeat)
        writeSettings(w, room.settings, version)
        w.byte(room.members.size)
        for (m in room.members) {
            w.byte(m.seat)
            w.string(m.name, MAX_STRING_BYTES)
            w.bool(m.connected)
            w.string(m.character, MAX_STRING_BYTES)
        }
    }

    private fun readRoom(r: ByteReader): RoomInfo {
        val code = r.string(MAX_STRING_BYTES)
        val state = r.enum(RoomState.entries.toTypedArray())
        val host = r.uByte()
        val settings = readSettings(r, VERSION)
        val count = r.uByte()
        if (count > RoomInfo.SEATS) throw ProtocolException("Too many members")
        val members = List(count) {
            val seat = r.uByte()
            if (seat >= RoomInfo.SEATS) throw ProtocolException("Bad seat")
            Member(seat, r.string(MAX_STRING_BYTES), r.bool(), r.string(MAX_STRING_BYTES))
        }
        return RoomInfo(code, state, host, settings, members)
    }

    private fun writeConfig(w: ByteWriter, c: GameConfig) {
        w.byte(c.boardSize)
        w.varInt(c.ticksPerSecond)
        w.varInt(c.matchDurationSeconds)
        w.varInt(c.countdownSeconds)
        w.enum(c.difficulty)
        w.float(c.humanSpeed)
        w.float(c.aiSpeed)
        w.float(c.turnRate)
        w.varInt(c.startTerritoryRadius)
        w.enum(c.selfTrailRule)
        w.bool(c.releaseTerritoryOnElimination)
        w.bool(c.earlyVictory)
        w.int((c.seed ushr 32).toInt())
        w.int(c.seed.toInt())
        w.byte(c.playerCount)
        w.byte(c.humanCount)
        w.enum(c.rules)
        w.bool(c.captureEnemyTerritory)
    }

    private fun readConfig(r: ByteReader): GameConfig {
        val boardSize = r.uByte()
        val tps = r.varInt()
        val duration = r.varInt()
        val countdown = r.varInt()
        val difficulty = r.enum(Difficulty.entries.toTypedArray())
        val humanSpeed = r.float()
        val aiSpeed = r.float()
        val turnRate = r.float()
        val radius = r.varInt()
        val selfTrail = r.enum(SelfTrailRule.entries.toTypedArray())
        val release = r.bool()
        val early = r.bool()
        val seed = (r.int().toLong() shl 32) or (r.int().toLong() and 0xFFFFFFFFL)
        val players = r.uByte()
        val humans = r.uByte()
        val rules = r.enum(MatchRules.entries.toTypedArray())
        val capture = r.bool()
        if (tps > 240 || duration > 3600 || countdown > 10 || turnRate > 100f) throw ProtocolException("Config out of range")
        return try {
            GameConfig(
                boardSize = boardSize, ticksPerSecond = tps,
                matchDurationSeconds = duration, countdownSeconds = countdown, difficulty = difficulty,
                humanSpeed = humanSpeed, aiSpeed = aiSpeed, turnRate = turnRate,
                startTerritoryRadius = radius, selfTrailRule = selfTrail, releaseTerritoryOnElimination = release,
                earlyVictory = early, seed = seed, playerCount = players, humanCount = humans,
                rules = rules, captureEnemyTerritory = capture,
            )
        } catch (e: IllegalArgumentException) {
            throw ProtocolException("Invalid config: ${e.message}")
        }
    }

    internal fun writeEvent(w: ByteWriter, e: GameEvent) {
        when (e) {
            is GameEvent.CountdownTick -> { w.byte(0); w.varInt(e.secondsLeft) }
            GameEvent.MatchStarted -> w.byte(1)
            is GameEvent.TrailStarted -> { w.byte(2); w.byte(e.playerId) }
            is GameEvent.TrailCompleted -> { w.byte(3); w.byte(e.playerId) }
            is GameEvent.TerritoryCaptured -> {
                w.byte(4); w.byte(e.playerId); w.varInt(e.cellsGained); w.varInt(e.enclosedCells)
            }

            is GameEvent.TrailBroken -> { w.byte(5); w.byte(e.playerId) }
            is GameEvent.PlayerEliminated -> {
                w.byte(6); w.byte(e.playerId); w.byte(e.byPlayerId); w.enum(e.reason)
            }

            is GameEvent.MatchFinished -> { w.byte(7); writeResult(w, e.result) }
        }
    }

    internal fun readEvent(r: ByteReader, players: Int): GameEvent {
        fun id(): Int = r.uByte().also { if (it >= players) throw ProtocolException("Bad player id") }
        fun idOrNone(): Int = r.byte().also { if (it < PlayerIds.NONE || it >= players) throw ProtocolException("Bad player id") }
        return when (val type = r.uByte()) {
            0 -> GameEvent.CountdownTick(r.varInt())
            1 -> GameEvent.MatchStarted
            2 -> GameEvent.TrailStarted(id())
            3 -> GameEvent.TrailCompleted(id())
            4 -> GameEvent.TerritoryCaptured(id(), r.varInt(), r.varInt())
            5 -> GameEvent.TrailBroken(id())
            6 -> GameEvent.PlayerEliminated(id(), idOrNone(), r.enum(EliminationReason.entries.toTypedArray()))
            7 -> GameEvent.MatchFinished(readResult(r, players))
            else -> throw ProtocolException("Unknown event $type")
        }
    }

    internal fun writeResult(w: ByteWriter, result: MatchResult) {
        w.enum(result.reason)
        w.varInt(result.totalCells)
        w.varInt(result.elapsedSeconds)
        w.enum(result.difficulty)
        w.byte(result.winners.size)
        for (id in result.winners) w.byte(id)
        w.byte(result.standings.size)
        for (s in result.standings) {
            w.byte(s.playerId)
            w.varInt(s.cells)
            w.float(s.percent)
            w.bool(s.alive)
            w.varInt(s.capturedCells)
            w.varInt(s.eliminations)
            w.byte(s.eliminatedBy)
            w.float(s.peakPercent)
        }
    }

    internal fun readResult(r: ByteReader, players: Int): MatchResult {
        val reason = r.enum(EndReason.entries.toTypedArray())
        val total = r.varInt()
        val elapsed = r.varInt()
        val difficulty = r.enum(Difficulty.entries.toTypedArray())
        val winnerCount = r.uByte()
        if (winnerCount > players) throw ProtocolException("Too many winners")
        val winners = List(winnerCount) { r.uByte().also { if (it >= players) throw ProtocolException("Bad winner") } }
        val standingCount = r.uByte()
        if (standingCount != players) throw ProtocolException("Standings do not match players")
        val standings = List(standingCount) { index ->
            val id = r.uByte()
            if (id != index) throw ProtocolException("Standings out of order")
            PlayerStanding(
                playerId = id,
                cells = r.varInt(),
                percent = r.float(),
                alive = r.bool(),
                capturedCells = r.varInt(),
                eliminations = r.varInt(),
                eliminatedBy = r.byte(),
                peakPercent = r.float(),
            )
        }
        return MatchResult(reason, standings, winners, total, elapsed, difficulty)
    }
}

// -------------------------------------------------------------------------------------------------
// Messages
// -------------------------------------------------------------------------------------------------

sealed interface ClientMessage {
    data class CreateRoom(
        val protocolVersion: Int,
        val name: String,
        /** Id of the character this player has chosen. */
        val character: String,
        val settings: RoomSettings,
    ) : ClientMessage

    /** [rejoinToken] reclaims a seat after a dropped connection (from an earlier RoomUpdate). */
    data class JoinRoom(
        val protocolVersion: Int,
        val name: String,
        val character: String,
        val code: String,
        val rejoinToken: String? = null,
    ) : ClientMessage

    data object LeaveRoom : ClientMessage

    /** Host only. */
    data class UpdateSettings(val settings: RoomSettings) : ClientMessage

    /** Host only. */
    data object StartMatch : ClientMessage

    /** The heading held right now ([Heading.NONE] = released). Sent only when it changes. */
    data class Input(val heading: Float) : ClientMessage

    data class Ping(val nonce: Int) : ClientMessage
}

sealed interface ServerMessage {
    data class Error(val code: ErrorCode, val message: String) : ServerMessage

    /** The room as it is now. [rejoinToken] lets this client reclaim [yourSeat] after a disconnect. */
    data class RoomUpdate(val room: RoomInfo, val yourSeat: Int, val rejoinToken: String) : ServerMessage

    /** A match begins (or is in progress, for someone rejoining). The lists are indexed by player id. */
    data class MatchStart(
        val config: GameConfig,
        val names: List<String>,
        val characters: List<String>,
        val yourPlayerId: Int,
    ) : ServerMessage

    /** World state from the server. [encoded] is the wire form (the server encodes once per room). */
    class Snapshot(val frame: SnapshotFrame, val encoded: ByteArray) : ServerMessage

    data class Pong(val nonce: Int) : ServerMessage
}

enum class ErrorCode {
    VERSION_MISMATCH,
    ROOM_NOT_FOUND,
    ROOM_FULL,
    MATCH_IN_PROGRESS,
    NOT_HOST,
    NOT_ENOUGH_PLAYERS,
    BAD_NAME,
    SERVER_FULL,
    BAD_REQUEST,
}

enum class RoomState { LOBBY, PLAYING }

/** What the host can change in the lobby. */
data class RoomSettings(
    /** Bots to add, as far as there are empty seats. 0: humans only, at least 2. */
    val bots: Int = MAX_BOTS,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val matchDurationSeconds: Int = 180,
    val captureEnemyTerritory: Boolean = true,
    val mapSize: MapSize = MapSize.MEDIUM,
) {
    init {
        require(bots in 0..MAX_BOTS) { "bots must be 0..$MAX_BOTS" }
        require(matchDurationSeconds in MATCH_DURATIONS) { "Unsupported match duration" }
    }

    /** How many play when [humans] people start the match: bots only take seats that are free. */
    fun playerCount(humans: Int): Int = minOf(RoomInfo.SEATS, humans + bots)

    companion object {
        val MATCH_DURATIONS = listOf(120, 180, 300)

        /** There is always at least one human. */
        const val MAX_BOTS = RoomInfo.SEATS - 1
    }
}

data class Member(val seat: Int, val name: String, val connected: Boolean, val character: String)

data class RoomInfo(
    val code: String,
    val state: RoomState,
    val hostSeat: Int,
    val settings: RoomSettings,
    /** Ordered by seat. */
    val members: List<Member>,
) {
    companion object {
        const val SEATS = PlayerIds.MAX
    }
}

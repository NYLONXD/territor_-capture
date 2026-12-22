package com.genoma.territoryconqueror.server

import com.genoma.territoryconqueror.core.net.ClientMessage
import com.genoma.territoryconqueror.core.net.ErrorCode
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.net.ProtocolException
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.core.net.ServerMessage
import io.ktor.websocket.CloseReason
import io.ktor.websocket.DefaultWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicLong

/**
 * One WebSocket client. Reads and validates its messages and forwards them to its room.
 *
 * Outgoing messages wait in one ordered queue drained by a writer coroutine, so a slow phone can
 * never stall a room. Only snapshots may be refused when the queue backs up (the room then
 * resyncs that client with a full snapshot later); control messages are always queued, in order.
 */
class ClientConnection(
    private val session: DefaultWebSocketSession,
    private val rooms: RoomManager,
) {
    val id: Long = nextId.incrementAndGet()

    private class Outgoing(val bytes: ByteArray, val isSnapshot: Boolean)

    private val lock = Any()
    private val queue = ArrayDeque<Outgoing>()
    private var queuedSnapshots = 0
    private var closing = false
    private val wakeUp = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var room: Room? = null

    /** The protocol version this app speaks: older ones get room messages they can read. */
    @Volatile
    private var version = Protocol.VERSION

    /** Queues a snapshot unless the client is behind. Never suspends. */
    fun trySendSnapshot(bytes: ByteArray): Boolean {
        synchronized(lock) {
            if (closing || queuedSnapshots >= MAX_QUEUED_SNAPSHOTS) return false
            queue.addLast(Outgoing(bytes, isSnapshot = true))
            queuedSnapshots++
        }
        wakeUp.trySend(Unit)
        return true
    }

    /** Queues a message that must arrive (in order). A client too far behind is disconnected. */
    fun sendReliable(bytes: ByteArray): Boolean {
        synchronized(lock) {
            if (closing) return false
            if (queue.size >= MAX_QUEUED_MESSAGES) {
                log.info("Client {} is not reading; dropping the connection", id)
                queue.clear()
                closing = true
            } else {
                queue.addLast(Outgoing(bytes, isSnapshot = false))
            }
        }
        wakeUp.trySend(Unit)
        return !closing
    }

    fun send(message: ServerMessage): Boolean = sendReliable(Protocol.encode(message, version))

    /** Ends the connection once the queued messages are written (e.g. replaced by a rejoin). */
    fun close() {
        synchronized(lock) { closing = true }
        wakeUp.trySend(Unit)
    }

    private fun poll(): Outgoing? = synchronized(lock) {
        queue.removeFirstOrNull()?.also { if (it.isSnapshot) queuedSnapshots-- }
    }

    private fun isClosing(): Boolean = synchronized(lock) { closing }

    suspend fun run() {
        val writer = session.launch {
            try {
                while (true) {
                    val next = poll()
                    if (next == null) {
                        if (isClosing()) break
                        wakeUp.receive()
                        continue
                    }
                    session.send(Frame.Binary(true, next.bytes))
                }
                session.close(CloseReason(CloseReason.Codes.NORMAL, "bye"))
            } catch (_: Exception) {
                // The socket is gone: the reader notices too.
            }
        }
        var windowStart = rooms.clock()
        var messagesInWindow = 0
        try {
            for (frame in session.incoming) {
                if (frame !is Frame.Binary) continue

                val now = rooms.clock()
                if (now - windowStart > 1_000_000_000L) {
                    windowStart = now
                    messagesInWindow = 0
                }
                if (++messagesInWindow > MAX_MESSAGES_PER_SECOND) {
                    session.close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "too many messages"))
                    break
                }

                val message = try {
                    Protocol.decodeClient(frame.data, version)
                } catch (e: ProtocolException) {
                    log.debug("Client {} sent a bad message: {}", id, e.message)
                    session.close(CloseReason(CloseReason.Codes.PROTOCOL_ERROR, "bad message"))
                    break
                }
                handle(message)
            }
        } finally {
            room?.post(RoomCommand.Disconnected(this))
            room = null
            close()
            writer.join()
        }
    }

    private suspend fun handle(message: ClientMessage) {
        val current = room
        when (message) {
            is ClientMessage.Ping -> send(ServerMessage.Pong(message.nonce))

            is ClientMessage.CreateRoom -> {
                if (current != null) return error(ErrorCode.BAD_REQUEST, "Already in a room")
                if (!accept(message.protocolVersion)) return versionMismatch()
                val name = Protocol.cleanName(message.name) ?: return error(ErrorCode.BAD_NAME, "Choose a name first")
                val created = rooms.create() ?: return error(ErrorCode.SERVER_FULL, "The server is full, try again later")
                enter(created, name, message.character, rejoinToken = null, settings = message.settings)
            }

            is ClientMessage.JoinRoom -> {
                if (current != null) return error(ErrorCode.BAD_REQUEST, "Already in a room")
                if (!accept(message.protocolVersion)) return versionMismatch()
                val name = Protocol.cleanName(message.name) ?: return error(ErrorCode.BAD_NAME, "Choose a name first")
                val code = Protocol.cleanRoomCode(message.code)
                val target = code?.let(rooms::find) ?: return error(ErrorCode.ROOM_NOT_FOUND, "No room with that code")
                enter(target, name, message.character, message.rejoinToken, settings = null)
            }

            ClientMessage.LeaveRoom -> {
                current?.post(RoomCommand.Leave(this))
                room = null
            }

            else -> {
                if (current == null) return error(ErrorCode.BAD_REQUEST, "Join a room first")
                current.post(RoomCommand.FromClient(this, message))
            }
        }
    }

    private suspend fun enter(target: Room, name: String, character: String, rejoinToken: String?, settings: RoomSettings?) {
        val reply = CompletableDeferred<ServerMessage.Error?>()
        if (!target.post(RoomCommand.Join(this, name, character, rejoinToken, settings, reply))) {
            return error(ErrorCode.ROOM_NOT_FOUND, "That room has closed")
        }
        val failure = reply.await()
        if (failure == null) room = target else send(failure)
    }

    private fun accept(spoken: Int): Boolean {
        if (spoken !in Protocol.OLDEST_VERSION..Protocol.VERSION) return false
        version = spoken
        return true
    }

    private fun versionMismatch() =
        error(ErrorCode.VERSION_MISMATCH, "This server runs a different version of the game. Update the app.")

    private fun error(code: ErrorCode, text: String) {
        send(ServerMessage.Error(code, text))
    }

    private companion object {
        val nextId = AtomicLong()
        val log = LoggerFactory.getLogger(ClientConnection::class.java)

        /** About two seconds of snapshots. */
        const val MAX_QUEUED_SNAPSHOTS = 64
        const val MAX_QUEUED_MESSAGES = 512
        const val MAX_MESSAGES_PER_SECOND = 120
    }
}

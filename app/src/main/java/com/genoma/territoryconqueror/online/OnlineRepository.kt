package com.genoma.territoryconqueror.online

import com.genoma.territoryconqueror.core.net.ClientMessage
import com.genoma.territoryconqueror.core.net.ErrorCode
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.net.ProtocolException
import com.genoma.territoryconqueror.core.net.RoomInfo
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.core.net.ServerMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.net.UnknownServiceException
import java.util.concurrent.TimeUnit

/**
 * The phone's side of online rooms: one WebSocket to the server, the room as a [StateFlow], and
 * the current match's snapshot stream ([match]).
 *
 * If the connection drops while in a room it reconnects by itself with the seat's rejoin token
 * (the server keeps the seat for 90 s and lets a bot steer meanwhile).
 *
 * Thread-safety: public methods may be called from any thread. OkHttp delivers messages on its own
 * thread; socket bookkeeping is guarded by [lock], and every callback carries the generation of
 * the socket it belongs to so that late callbacks from an old socket are ignored.
 */
class OnlineRepository(private val scope: CoroutineScope) {

    enum class Status { IDLE, CONNECTING, IN_ROOM, RECONNECTING }

    data class State(
        val status: Status = Status.IDLE,
        val room: RoomInfo? = null,
        val mySeat: Int = -1,
        val pingMs: Int? = null,
        /** Why we are not in a room (failed to connect, room closed, ...), or null. */
        val error: String? = null,
        /** Short message inside the room (e.g. "You need a friend in the room"), or null. */
        val notice: String? = null,
    ) {
        val isHost: Boolean get() = room != null && room.hostSeat == mySeat
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .pingInterval(10, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val _match = MutableStateFlow<NetworkMatch?>(null)

    /** The match being played (or last played) in the current room. */
    val match: StateFlow<NetworkMatch?> = _match.asStateFlow()

    private val lock = Any()
    private var socket: WebSocket? = null

    @Volatile
    private var generation = 0
    private var url = ""
    private var name = ""
    private var character = ""
    private var roomCode: String? = null
    private var token: String? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempt = 0
    private var pingJob: Job? = null

    fun createRoom(serverUrl: String, playerName: String, characterId: String, settings: RoomSettings) = synchronized(lock) {
        resetRoomLocked()
        url = serverUrl
        name = playerName
        character = characterId
        _match.value = null
        open(ClientMessage.CreateRoom(Protocol.VERSION, playerName, characterId, settings), Status.CONNECTING)
    }

    fun joinRoom(serverUrl: String, playerName: String, characterId: String, code: String) = synchronized(lock) {
        resetRoomLocked()
        url = serverUrl
        name = playerName
        character = characterId
        _match.value = null
        open(ClientMessage.JoinRoom(Protocol.VERSION, playerName, characterId, code), Status.CONNECTING)
    }

    fun leaveRoom() {
        synchronized(lock) {
            socket?.send(Protocol.encode(ClientMessage.LeaveRoom).toByteString())
            closeSocketLocked(graceful = true)
            resetRoomLocked()
        }
        _match.value = null
        _state.value = State()
    }

    fun updateSettings(settings: RoomSettings) = send(ClientMessage.UpdateSettings(settings))
    fun startMatch() = send(ClientMessage.StartMatch)
    fun sendInput(heading: Float) = send(ClientMessage.Input(heading))

    fun clearError() = _state.update { it.copy(error = null) }
    fun clearNotice() = _state.update { it.copy(notice = null) }

    /** The snapshot stream broke: reconnect, which brings the match back with a full snapshot. */
    fun resync() = synchronized(lock) {
        if (roomCode != null && token != null) {
            closeSocketLocked(graceful = false)
            _state.update { it.copy(status = Status.RECONNECTING) }
            scheduleReconnectLocked(immediately = true)
        }
    }

    private fun send(message: ClientMessage) {
        synchronized(lock) { socket }?.send(Protocol.encode(message).toByteString())
    }

    // ---------------------------------------------------------------------------------------------
    // Socket lifecycle (callers hold the lock)
    // ---------------------------------------------------------------------------------------------

    private fun open(hello: ClientMessage, status: Status) {
        closeSocketLocked(graceful = false)
        val request = try {
            Request.Builder().url(url).build()
        } catch (e: IllegalArgumentException) {
            _state.value = State(error = "That server address is not valid")
            return
        }
        val gen = ++generation
        _state.update { it.copy(status = status, error = null, notice = null) }
        socket = http.newWebSocket(request, Listener(gen, hello))
    }

    private fun closeSocketLocked(graceful: Boolean) {
        socket?.let { if (graceful) it.close(1000, "bye") else it.cancel() }
        socket = null
        generation++
        pingJob?.cancel()
        pingJob = null
    }

    private fun resetRoomLocked() {
        reconnectJob?.cancel()
        reconnectJob = null
        reconnectAttempt = 0
        roomCode = null
        token = null
    }

    private fun scheduleReconnectLocked(immediately: Boolean = false) {
        reconnectJob?.cancel()
        val wait = if (immediately) 0L else minOf(1000L shl reconnectAttempt, 8000L)
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(wait)
            synchronized(lock) {
                val code = roomCode ?: return@launch
                open(ClientMessage.JoinRoom(Protocol.VERSION, name, character, code, token), Status.RECONNECTING)
            }
        }
    }

    private fun startPing(gen: Int) {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (isActive && gen == generation) {
                send(ClientMessage.Ping(nowMillis()))
                delay(PING_INTERVAL_MS)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Incoming
    // ---------------------------------------------------------------------------------------------

    private fun handle(gen: Int, message: ServerMessage) {
        when (message) {
            is ServerMessage.Snapshot -> _match.value?.frames?.add(message.frame)

            is ServerMessage.RoomUpdate -> {
                synchronized(lock) {
                    if (gen != generation) return
                    roomCode = message.room.code
                    token = message.rejoinToken
                    reconnectAttempt = 0
                }
                _state.update { it.copy(status = Status.IN_ROOM, room = message.room, mySeat = message.yourSeat, error = null) }
            }

            is ServerMessage.MatchStart -> {
                if (gen == generation) _match.value = NetworkMatch(message.config, message.names, message.characters, message.yourPlayerId)
            }

            is ServerMessage.Pong -> _state.update { it.copy(pingMs = (nowMillis() - message.nonce).coerceAtLeast(0)) }

            is ServerMessage.Error -> {
                val joining = _state.value.status.let { it == Status.CONNECTING || it == Status.RECONNECTING }
                if (!joining) {
                    _state.update { it.copy(notice = message.message) }
                    return
                }
                // The server refused our create / join / rejoin.
                synchronized(lock) {
                    if (gen != generation) return
                    closeSocketLocked(graceful = true)
                    resetRoomLocked()
                }
                _match.value = null
                val text = if (message.code == ErrorCode.ROOM_NOT_FOUND && _state.value.room != null) {
                    "The room has closed"
                } else {
                    message.message
                }
                _state.value = State(error = text)
            }
        }
    }

    private fun connectionLost(gen: Int, reason: String) {
        synchronized(lock) {
            if (gen != generation) return
            socket = null
            generation++
            pingJob?.cancel()
            if (roomCode != null && token != null && reconnectAttempt < MAX_RECONNECT_ATTEMPTS) {
                _state.update { it.copy(status = Status.RECONNECTING, pingMs = null) }
                scheduleReconnectLocked()
                return
            }
            resetRoomLocked()
        }
        val wasInRoom = _state.value.room != null
        _match.value = null
        _state.value = State(error = if (wasInRoom) "Lost the connection to the room" else reason)
    }

    private inner class Listener(private val gen: Int, private val hello: ClientMessage) : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            synchronized(lock) {
                if (gen != generation) return
                webSocket.send(Protocol.encode(hello).toByteString())
                startPing(gen)
            }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (gen != generation) return
            val message = try {
                Protocol.decodeServer(bytes.toByteArray())
            } catch (e: ProtocolException) {
                webSocket.cancel()
                connectionLost(gen, "The server speaks a different version of the game")
                return
            }
            handle(gen, message)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
            connectionLost(gen, "The server closed the connection")
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            val reason = if (t is UnknownServiceException && t.message.orEmpty().contains("CLEARTEXT")) {
                // Release builds refuse plain ws:// (see res/xml/network_security_config.xml).
                "This version of the app needs a secure server address (wss://)"
            } else {
                "Can't reach the server. Check the address and your connection."
            }
            connectionLost(gen, reason)
        }
    }

    private companion object {
        const val PING_INTERVAL_MS = 2000L
        const val MAX_RECONNECT_ATTEMPTS = 8

        fun nowMillis(): Int = (System.nanoTime() / 1_000_000).toInt()
    }
}

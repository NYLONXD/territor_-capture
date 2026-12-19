package com.genoma.territoryconqueror.server

import com.genoma.territoryconqueror.core.net.Protocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.slf4j.LoggerFactory
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * All open rooms, by code. Rooms remove themselves when they close.
 *
 * @param tickNanos simulation step length. Production uses real time (60 ticks per second);
 *   tests pass a shorter step to play whole matches in seconds.
 */
class RoomManager(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    val tickNanos: Long = 1_000_000_000L / 60,
    private val maxRooms: Int = DEFAULT_MAX_ROOMS,
    val clock: () -> Long = System::nanoTime,
) {
    private val rooms = ConcurrentHashMap<String, Room>()
    private val random = SecureRandom()
    private val log = LoggerFactory.getLogger(RoomManager::class.java)

    val roomCount: Int get() = rooms.size

    /** Opens a new room with a fresh code, or returns null if the server is full. */
    fun create(): Room? {
        if (rooms.size >= maxRooms) return null
        repeat(20) {
            val code = randomCode()
            val room = Room(code, this)
            if (rooms.putIfAbsent(code, room) == null) {
                room.start(scope)
                log.info("Room {} opened ({} open)", code, rooms.size)
                return room
            }
        }
        return null
    }

    fun find(code: String): Room? = rooms[code]

    internal fun remove(room: Room) {
        if (rooms.remove(room.code, room)) log.info("Room {} closed ({} open)", room.code, rooms.size)
    }

    internal fun newToken(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    internal fun nextSeed(): Long = random.nextLong()

    private fun randomCode(): String {
        val alphabet = Protocol.ROOM_CODE_ALPHABET
        return String(CharArray(Protocol.ROOM_CODE_LENGTH) { alphabet[random.nextInt(alphabet.length)] })
    }

    companion object {
        const val DEFAULT_MAX_ROOMS = 500
    }
}

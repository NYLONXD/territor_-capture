package com.genoma.territoryconqueror.auth

import java.security.MessageDigest

/**
 * A signed-in player's public ID, such as "K7QM-2XPA": 8 characters made from their Firebase uid,
 * so the same account has the same ID on every phone. Short enough to read out to a friend, with
 * no 0/O or 1/I to mix up. The uid itself stays private.
 *
 * It is also saved in the player's Firestore document (`playerId`), so a later "find a player"
 * search can look it up. 40 bits make two players sharing one unlikely until about a million
 * players; a search should treat the stored value as the ID and handle a clash then.
 */
object PlayerId {
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ" // 32 symbols: 5 bits each
    private const val SYMBOLS = 8

    fun fromUid(uid: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        var bits = 0L
        for (i in 0 until SYMBOLS * 5 / 8) bits = (bits shl 8) or (hash[i].toLong() and 0xFF)
        val code = CharArray(SYMBOLS) { i -> ALPHABET[((bits shr (5 * (SYMBOLS - 1 - i))) and 31).toInt()] }
        return String(code, 0, SYMBOLS / 2) + "-" + String(code, SYMBOLS / 2, SYMBOLS / 2)
    }
}

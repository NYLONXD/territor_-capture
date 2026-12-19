package com.genoma.territoryconqueror.core.model

/**
 * Identifiers shared by the grid and the players.
 *
 * Cell ownership stores a player id (0 until [MAX]), [NEUTRAL] or [OUTSIDE].
 */
object PlayerIds {
    const val NEUTRAL = -1

    /** "No player", e.g. for "eliminated by". */
    const val NONE = -1

    /** Not part of the round page: nobody can own or enter it. */
    const val OUTSIDE = -2

    /** In solo matches the local human is always player 0. */
    const val HUMAN = 0
    const val AI_ONE = 1
    const val AI_TWO = 2

    /** Players in a solo match (you + two AI opponents). */
    const val COUNT = 3

    /** Most players any match can hold (online rooms). */
    const val MAX = 4
}

package com.territoryconqueror.core.model

/**
 * Identifiers shared by the grid and the players.
 *
 * Cell ownership stores a player id (0..2) or [NEUTRAL].
 * Trail cells store a player id or [NONE].
 */
object PlayerIds {
    const val NEUTRAL = -1
    const val NONE = -1

    const val HUMAN = 0
    const val AI_ONE = 1
    const val AI_TWO = 2

    /** Number of players in a match (human + two AI opponents). */
    const val COUNT = 3
}

package com.territoryconqueror.core.model

enum class EliminationReason {
    /** Someone touched the player's exposed trail. */
    TRAIL_CUT,

    /** Two players entered the same cell in the same tick. */
    HEAD_ON,

    /** The player's trail was swallowed by an opponent's capture. */
    ENCLOSED,

    /** All of the player's territory was taken. */
    LOST_TERRITORY,

    /** Ran into their own trail (only with [SelfTrailRule.ELIMINATE]). */
    OWN_TRAIL,
}

/**
 * Things that happened during a simulation tick. The game loop drains them once per frame and
 * forwards them to audio, haptics and the UI. They are rare, so allocating them is fine.
 */
sealed interface GameEvent {
    data class CountdownTick(val secondsLeft: Int) : GameEvent
    data object MatchStarted : GameEvent
    data class TurnTaken(val playerId: Int) : GameEvent
    data class TrailStarted(val playerId: Int) : GameEvent
    data class TrailCompleted(val playerId: Int, val trailCells: Int) : GameEvent
    data class TerritoryCaptured(val playerId: Int, val cellsGained: Int, val enclosedCells: Int) : GameEvent
    data class TrailBroken(val playerId: Int) : GameEvent
    data class PlayerEliminated(
        val playerId: Int,
        val byPlayerId: Int,
        val reason: EliminationReason,
    ) : GameEvent

    data class MatchFinished(val result: MatchResult) : GameEvent
}

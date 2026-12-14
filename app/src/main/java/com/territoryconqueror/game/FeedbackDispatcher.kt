package com.territoryconqueror.game

import com.territoryconqueror.audio.SoundEffect
import com.territoryconqueror.audio.SoundEngine
import com.territoryconqueror.core.model.GameEvent
import com.territoryconqueror.core.model.MatchOutcome
import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.feedback.Haptics
import kotlin.math.min

/**
 * Turns game events into sound and haptics. Only events that matter to the human are audible, so
 * the soundscape stays calm. The user's settings are applied inside [SoundEngine] and [Haptics].
 */
class FeedbackDispatcher(
    private val sound: SoundEngine,
    private val haptics: Haptics,
) {
    fun handle(event: GameEvent) {
        when (event) {
            is GameEvent.CountdownTick -> sound.play(SoundEffect.COUNTDOWN, volume = 0.7f)
            GameEvent.MatchStarted -> sound.play(SoundEffect.GO, volume = 0.8f)

            is GameEvent.TurnTaken -> if (isHuman(event.playerId)) sound.play(SoundEffect.TURN, volume = 0.35f)
            is GameEvent.TrailStarted -> if (isHuman(event.playerId)) sound.play(SoundEffect.TRAIL_START, volume = 0.45f)
            is GameEvent.TrailCompleted -> if (isHuman(event.playerId)) sound.play(SoundEffect.TRAIL_COMPLETE, volume = 0.6f)

            is GameEvent.TerritoryCaptured -> if (isHuman(event.playerId) && event.enclosedCells > 0) {
                // Bigger captures ring a little higher.
                val rate = 1f + min(event.cellsGained, 300) / 1000f
                sound.play(SoundEffect.CAPTURE, volume = 0.9f, rate = rate)
                haptics.capture()
            }

            is GameEvent.TrailBroken -> if (isHuman(event.playerId)) {
                sound.play(SoundEffect.TRAIL_BROKEN, volume = 0.8f)
                haptics.collision()
            }

            is GameEvent.PlayerEliminated -> when {
                isHuman(event.playerId) -> {
                    sound.play(SoundEffect.ELIMINATION, volume = 0.9f, rate = 0.75f)
                    haptics.defeat()
                }

                isHuman(event.byPlayerId) -> {
                    sound.play(SoundEffect.ELIMINATION, volume = 1f)
                    haptics.elimination()
                }

                else -> sound.play(SoundEffect.ELIMINATION, volume = 0.35f, rate = 1.2f)
            }

            is GameEvent.MatchFinished -> when (event.result.outcome) {
                MatchOutcome.VICTORY -> sound.play(SoundEffect.VICTORY)
                MatchOutcome.DEFEAT -> sound.play(SoundEffect.DEFEAT)
                MatchOutcome.DRAW -> sound.play(SoundEffect.TRAIL_COMPLETE)
            }
        }
    }

    private fun isHuman(playerId: Int) = playerId == PlayerIds.HUMAN
}

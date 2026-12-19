package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.audio.SoundEngine
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.feedback.Haptics
import kotlin.math.min

/**
 * Turns game events into sound and haptics. Only events that matter to the local player are loud, so
 * the soundscape stays calm. The user's settings are applied inside [SoundEngine] and [Haptics].
 */
class FeedbackDispatcher(
    private val sound: SoundEngine,
    private val haptics: Haptics,
) {
    /** @param localPlayerId the player this phone controls: only their moments are loud. */
    fun handle(event: GameEvent, localPlayerId: Int) {
        fun isLocal(playerId: Int) = playerId == localPlayerId
        when (event) {
            is GameEvent.CountdownTick -> sound.play(SoundEffect.COUNTDOWN, volume = 0.7f)
            GameEvent.MatchStarted -> sound.play(SoundEffect.GO, volume = 0.8f)

            is GameEvent.TrailStarted -> if (isLocal(event.playerId)) sound.play(SoundEffect.TRAIL_START, volume = 0.45f)
            is GameEvent.TrailCompleted -> if (isLocal(event.playerId)) sound.play(SoundEffect.TRAIL_COMPLETE, volume = 0.6f)

            is GameEvent.TerritoryCaptured -> if (isLocal(event.playerId) && event.cellsGained >= MIN_CELLS_HEARD) {
                // Bigger captures ring a little higher.
                val rate = 1f + min(event.cellsGained, 3000) / 10_000f
                sound.play(SoundEffect.CAPTURE, volume = 0.9f, rate = rate)
                haptics.capture()
            }

            is GameEvent.TrailBroken -> if (isLocal(event.playerId)) {
                sound.play(SoundEffect.TRAIL_BROKEN, volume = 0.8f)
                haptics.collision()
            }

            is GameEvent.PlayerEliminated -> when {
                isLocal(event.playerId) -> {
                    sound.play(SoundEffect.ELIMINATION, volume = 0.9f, rate = 0.75f)
                    haptics.defeat()
                }

                isLocal(event.byPlayerId) -> {
                    sound.play(SoundEffect.ELIMINATION, volume = 1f)
                    haptics.elimination()
                }

                else -> sound.play(SoundEffect.ELIMINATION, volume = 0.35f, rate = 1.2f)
            }

            is GameEvent.MatchFinished -> when (event.result.outcomeFor(localPlayerId)) {
                MatchOutcome.VICTORY -> sound.play(SoundEffect.VICTORY)
                MatchOutcome.DEFEAT -> sound.play(SoundEffect.DEFEAT)
                MatchOutcome.DRAW -> sound.play(SoundEffect.TRAIL_COMPLETE)
            }
        }
    }

    private companion object {
        /** Tiny gains from brushing along your own border stay silent. */
        const val MIN_CELLS_HEARD = 60
    }
}

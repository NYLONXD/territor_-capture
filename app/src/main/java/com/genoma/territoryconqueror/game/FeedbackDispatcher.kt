package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.audio.SoundEngine
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.effects.EffectsConfig.Sound
import com.genoma.territoryconqueror.feedback.Haptics

/**
 * Turns game events into sound and haptics. Only events that matter to the local player are loud, so
 * the soundscape stays calm. The user's settings are applied inside [SoundEngine] and [Haptics].
 */
class FeedbackDispatcher(
    private val sound: SoundEngine,
    private val haptics: Haptics,
) {
    /**
     * @param localPlayerId the player this phone controls: only their moments are loud.
     * @param grid the page, to tell how much of it a capture was.
     */
    fun handle(event: GameEvent, localPlayerId: Int, grid: Grid) {
        fun isLocal(playerId: Int) = playerId == localPlayerId
        when (event) {
            is GameEvent.CountdownTick -> sound.play(SoundEffect.COUNTDOWN, volume = 0.7f)
            GameEvent.MatchStarted -> sound.play(SoundEffect.GO, volume = 0.8f)

            is GameEvent.TrailStarted -> if (isLocal(event.playerId)) sound.play(SoundEffect.TRAIL_START, volume = 0.45f)
            is GameEvent.TrailCompleted -> if (isLocal(event.playerId)) sound.play(SoundEffect.TRAIL_COMPLETE, volume = Sound.TRAIL_DONE_VOLUME)

            is GameEvent.TerritoryCaptured -> {
                // Tiny gains from brushing along your own border stay silent.
                val percent = grid.percentOf(event.cellsGained)
                if (isLocal(event.playerId) && percent >= Capture.MIN_PERCENT) captured(Capture.strength(percent))
            }

            is GameEvent.TrailBroken -> if (isLocal(event.playerId)) {
                sound.play(SoundEffect.TRAIL_BROKEN, volume = 0.8f)
                haptics.collision()
            }

            is GameEvent.PlayerEliminated -> when {
                isLocal(event.playerId) -> {
                    knockedOut(Sound.YOU_ARE_OUT_VOLUME, Sound.YOU_ARE_OUT_PITCH)
                    haptics.defeat()
                }

                isLocal(event.byPlayerId) -> {
                    knockedOut(Sound.YOU_GOT_ONE_VOLUME, Sound.YOU_GOT_ONE_PITCH)
                    haptics.elimination()
                }

                else -> knockedOut(Sound.OTHERS_OUT_VOLUME, Sound.OTHERS_OUT_PITCH)
            }

            is GameEvent.MatchFinished -> when (event.result.outcomeFor(localPlayerId)) {
                MatchOutcome.VICTORY -> sound.play(SoundEffect.VICTORY)
                MatchOutcome.DEFEAT -> sound.play(SoundEffect.DEFEAT)
                MatchOutcome.DRAW -> sound.play(SoundEffect.TRAIL_COMPLETE)
            }
        }
    }

    /** One beat of the warning that a rival is close to your line: louder and higher the closer they are. */
    fun danger(strength: Float) = sound.play(
        SoundEffect.DANGER,
        volume = EffectsConfig.between(Sound.DANGER_VOLUME_FAR, Sound.DANGER_VOLUME_NEAR, strength),
        rate = EffectsConfig.between(Sound.DANGER_PITCH_FAR, Sound.DANGER_PITCH_NEAR, strength),
    )

    /** The tutorial's last step is done. */
    fun tutorialFinished() {
        sound.play(SoundEffect.VICTORY)
        haptics.capture(1f)
    }

    /** The clock ticking, with [second] to go. */
    fun tick(second: Int) {
        val final = second <= EffectsConfig.LastSeconds.FINAL
        sound.play(
            SoundEffect.TICK,
            volume = if (final) Sound.FINAL_TICK_VOLUME else Sound.TICK_VOLUME,
            rate = if (final) Sound.FINAL_TICK_PITCH else Sound.TICK_PITCH,
        )
    }

    /** The splat of someone bursting into paint, and a falling tone under it. */
    private fun knockedOut(volume: Float, pitch: Float) {
        sound.play(SoundEffect.SPLAT, volume = volume, rate = pitch)
        sound.play(SoundEffect.ELIMINATION, volume = volume * Sound.FALL_SHARE, rate = pitch)
    }

    /** A pop and a tap for every capture; the bigger it is, the deeper the pop and the more of the chime. */
    private fun captured(strength: Float) {
        sound.play(
            SoundEffect.POP,
            volume = EffectsConfig.between(Sound.POP_VOLUME_SMALL, Sound.POP_VOLUME_BIG, strength),
            rate = EffectsConfig.between(Sound.POP_PITCH_SMALL, Sound.POP_PITCH_BIG, strength),
        )
        sound.play(
            SoundEffect.CAPTURE,
            volume = EffectsConfig.between(Sound.CHIME_VOLUME_SMALL, Sound.CHIME_VOLUME_BIG, strength),
            rate = EffectsConfig.between(Sound.CHIME_PITCH_SMALL, Sound.CHIME_PITCH_BIG, strength),
        )
        haptics.capture(strength)
    }
}

package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Danger as Config

/**
 * The warning that a rival is about to cut your line: a heartbeat that gets quicker and stronger the
 * closer they come. The line glows and swells with it, and every beat can be heard.
 */
internal class Danger {

    /** 0 = safe, 1 = they are almost on it. Moves smoothly, so the glow never jumps. */
    var level = 0f
        private set

    /** 1 on the beat, gone again before the next one. */
    var pulse = 0f
        private set

    private var beating = false
    private var untilBeat = 0f

    fun reset() {
        level = 0f
        pulse = 0f
        beating = false
        untilBeat = 0f
    }

    /**
     * @param distance how far the nearest rival is from your line, in cells.
     * @param seconds since the last frame.
     * @return how strong the beat is that starts now (above 0, up to 1), or 0 when none does.
     */
    fun update(distance: Float, seconds: Float): Float {
        if (seconds <= 0f) return 0f // paused
        level = eased(level, dangerAt(distance), seconds, Config.GLOW_QUICKNESS)
        pulse = (pulse - seconds / Config.PULSE_SECONDS).coerceAtLeast(0f)
        // Counts down while it is calm too: someone crossing the limit to and fro can't rush the beat.
        untilBeat = (untilBeat - seconds).coerceAtLeast(0f)
        beating = distance < if (beating) Config.CALM_AT else Config.BEAT_AT
        if (!beating || untilBeat > 0f) return 0f
        val strength = dangerAt(distance)
        untilBeat = 1f / EffectsConfig.between(Config.BEATS_PER_SECOND_FAR, Config.BEATS_PER_SECOND_NEAR, strength)
        pulse = 1f
        return strength
    }
}

/** 0 with the nearest rival out of range of the line, 1 when they are almost on it. */
internal fun dangerAt(distance: Float): Float = ((Config.RANGE - distance) / (Config.RANGE - Config.WORST_AT)).coerceIn(0f, 1f)

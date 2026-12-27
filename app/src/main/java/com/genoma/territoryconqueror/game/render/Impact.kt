package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Shake
import com.genoma.territoryconqueror.effects.EffectsConfig.SlowMotion
import kotlin.math.sin

/** Shakes the picture for a moment: [x] and [y] say how far it is off right now. */
internal class ScreenShake {
    private var force = 0f
    private var left = 0f
    private var time = 0f

    var x = 0f
        private set
    var y = 0f
        private set

    fun stop() {
        left = 0f
        x = 0f
        y = 0f
    }

    /** Starts a shake of up to [force], unless a stronger one is still going on. */
    fun start(force: Float) {
        if (force <= strength()) return
        this.force = force
        left = Shake.SECONDS
    }

    fun update(seconds: Float) {
        if (left <= 0f) return
        left -= seconds
        if (left <= 0f) {
            stop()
            return
        }
        time += seconds
        val reach = strength()
        x = reach * sin(time * SPEED)
        y = reach * sin(time * SPEED * 1.31f + 1.7f) // out of step, so it never swings along one line
    }

    private fun strength(): Float {
        val t = (left / Shake.SECONDS).coerceIn(0f, 1f)
        return force * t * t
    }

    private companion object {
        const val SPEED = Shake.SWINGS_PER_SECOND * 6.2832f
    }
}

/**
 * How fast effects run with [left] seconds of slow motion to go: slow, then smoothly back to full
 * speed (1). Only effects ever slow down, never the match.
 */
internal fun slowMotionSpeed(left: Float): Float = when {
    left <= 0f -> 1f
    left >= SlowMotion.EASE_OUT_SECONDS -> SlowMotion.SPEED
    else -> EffectsConfig.between(1f, SlowMotion.SPEED, left / SlowMotion.EASE_OUT_SECONDS)
}

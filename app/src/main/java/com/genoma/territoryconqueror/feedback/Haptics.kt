package com.genoma.territoryconqueror.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Vibration

/** Short, purposeful vibrations. Every call is a no-op when disabled or unsupported. */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    @Volatile
    var enabled: Boolean = true

    /** Successful capture: a light tap, a little longer and firmer the bigger it was ([strength], 0..1). */
    fun capture(strength: Float) {
        if (vibrator?.hasAmplitudeControl() == true) {
            oneShot(
                millis = EffectsConfig.between(Vibration.CAPTURE_MS_SMALL.toFloat(), Vibration.CAPTURE_MS_BIG.toFloat(), strength).toLong(),
                amplitude = EffectsConfig.between(Vibration.CAPTURE_FORCE_SMALL.toFloat(), Vibration.CAPTURE_FORCE_BIG.toFloat(), strength).toInt(),
            )
        } else {
            // This phone's motor only knows on and off: use its own light and normal clicks.
            predefinedOr(if (strength < 0.5f) PREDEFINED_TICK else PREDEFINED_CLICK, millis = 18, amplitude = 110)
        }
    }

    /** Collision with your own trail: a firmer bump. */
    fun collision() = oneShot(millis = 45, amplitude = 170)

    /** You eliminated a rival: a heavy click. */
    fun elimination() = predefinedOr(PREDEFINED_HEAVY_CLICK, millis = 35, amplitude = 255)

    /** The lightest tick: a coin landing in the wallet, a tap on your character. */
    fun tick() = predefinedOr(PREDEFINED_TICK, millis = 8, amplitude = 60)

    /** You were eliminated: a short double buzz. */
    fun defeat() = vibrate {
        VibrationEffect.createWaveform(longArrayOf(0, 70, 60, 130), intArrayOf(0, 255, 0, 190), -1)
    }

    private fun oneShot(millis: Long, amplitude: Int) = vibrate { v ->
        VibrationEffect.createOneShot(millis, if (v.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE)
    }

    private fun predefinedOr(predefined: Int, millis: Long, amplitude: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrate { VibrationEffect.createPredefined(predefined) }
        } else {
            oneShot(millis, amplitude)
        }
    }

    private inline fun vibrate(effect: (Vibrator) -> VibrationEffect) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        try {
            v.vibrate(effect(v))
        } catch (_: RuntimeException) {
            // Some OEM builds throw when vibration is restricted. Haptics are optional.
        }
    }

    private companion object {
        // VibrationEffect.EFFECT_CLICK / EFFECT_HEAVY_CLICK (API 29) as plain constants so this class
        // compiles against minSdk 26 without version-guarded field access.
        const val PREDEFINED_CLICK = 0
        const val PREDEFINED_TICK = 2
        const val PREDEFINED_HEAVY_CLICK = 5
    }
}

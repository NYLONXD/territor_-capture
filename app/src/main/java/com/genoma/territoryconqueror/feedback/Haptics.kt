package com.genoma.territoryconqueror.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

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

    /** Successful capture: a light, crisp tick. */
    fun capture() = predefinedOr(PREDEFINED_CLICK, millis = 18, amplitude = 110)

    /** Collision with your own trail: a firmer bump. */
    fun collision() = oneShot(millis = 45, amplitude = 170)

    /** You eliminated a rival: a heavy click. */
    fun elimination() = predefinedOr(PREDEFINED_HEAVY_CLICK, millis = 35, amplitude = 255)

    /** A coin landing in the wallet: the lightest tick. */
    fun coin() = predefinedOr(PREDEFINED_TICK, millis = 8, amplitude = 60)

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

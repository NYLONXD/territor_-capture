package com.genoma.territoryconqueror.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

enum class SoundEffect {
    TRAIL_START,
    TRAIL_COMPLETE,
    CAPTURE,

    /** New land popping up. Played deeper for bigger captures. */
    POP,
    ELIMINATION,

    /** A character bursting into paint. */
    SPLAT,
    TRAIL_BROKEN,
    VICTORY,
    DEFEAT,
    COUNTDOWN,
    GO,

    /** A heartbeat: a rival is close to your line. Played louder and higher the closer they are. */
    DANGER,

    /** The clock in the last seconds of a match. */
    TICK,
    CLICK,

    /** A coin landing in the wallet. Played a little higher for each coin of a run. */
    COIN,
}

/**
 * Procedural sound design: every effect and the ambient music loop are synthesised from sine
 * partials, glides, filtered noise and envelopes. There are no audio assets, so the game works fully offline
 * and the APK stays tiny. Pure Kotlin (unit-testable). Output is 16-bit mono PCM at [SAMPLE_RATE].
 */
object SoundSynth {
    const val SAMPLE_RATE = 22050
    private const val TWO_PI = 2.0 * PI

    fun generate(effect: SoundEffect): ShortArray = when (effect) {
        SoundEffect.TRAIL_START -> render(0.17f, peak = 0.5f) {
            tone(it, 0f, 0.15f, 330f, 520f, gain = 1f, decay = 16f, harmonic = 0.15f)
        }

        SoundEffect.TRAIL_COMPLETE -> render(0.22f, peak = 0.55f) {
            tone(it, 0f, 0.12f, 660f, 660f, gain = 1f, decay = 24f)
            tone(it, 0.045f, 0.15f, 990f, 990f, gain = 0.8f, decay = 20f)
        }

        SoundEffect.CAPTURE -> render(0.62f, peak = 0.72f) {
            val notes = floatArrayOf(784f, 987.77f, 1174.66f, 1567.98f) // G5 B5 D6 G6
            notes.forEachIndexed { i, f -> bell(it, i * 0.055f, 0.42f, f, gain = 0.85f) }
        }

        SoundEffect.POP -> render(0.13f, peak = 0.7f) {
            // A bubble: a short tone shooting up, with a tick of paper at the front.
            tone(it, 0f, 0.11f, 260f, 820f, gain = 1f, decay = 26f, harmonic = 0.2f, attack = 0.002f)
            noise(it, 0f, 0.02f, gain = 0.35f, decay = 160f)
        }

        SoundEffect.ELIMINATION -> render(0.5f, peak = 0.8f) {
            tone(it, 0f, 0.4f, 560f, 90f, gain = 1f, decay = 7f, harmonic = 0.35f)
            noise(it, 0f, 0.16f, gain = 0.45f, decay = 22f)
        }

        SoundEffect.SPLAT -> render(0.42f, peak = 0.8f) {
            // A wet slap with a thud under it, then three drops landing around it.
            noise(it, 0f, 0.1f, gain = 1f, decay = 34f)
            tone(it, 0f, 0.14f, 240f, 70f, gain = 0.9f, decay = 20f, harmonic = 0.3f, attack = 0.002f)
            noise(it, 0.07f, 0.12f, gain = 0.45f, decay = 30f)
            tone(it, 0.16f, 0.05f, 620f, 900f, gain = 0.26f, decay = 40f, attack = 0.002f)
            tone(it, 0.235f, 0.05f, 780f, 1060f, gain = 0.2f, decay = 40f, attack = 0.002f)
            tone(it, 0.32f, 0.05f, 540f, 800f, gain = 0.14f, decay = 40f, attack = 0.002f)
        }

        SoundEffect.TRAIL_BROKEN -> render(0.3f, peak = 0.6f) {
            tone(it, 0f, 0.24f, 190f, 120f, gain = 1f, decay = 12f, harmonic = 0.5f)
            noise(it, 0f, 0.06f, gain = 0.3f, decay = 50f)
        }

        SoundEffect.VICTORY -> render(1.4f, peak = 0.75f) {
            val arpeggio = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f) // C5 E5 G5 C6
            arpeggio.forEachIndexed { i, f -> bell(it, i * 0.11f, if (i == 3) 0.95f else 0.38f, f, gain = 0.8f) }
            for (f in floatArrayOf(261.63f, 329.63f, 392f)) {
                tone(it, 0.33f, 1.0f, f, f, gain = 0.22f, decay = 3f, attack = 0.05f)
            }
        }

        SoundEffect.DEFEAT -> render(1.4f, peak = 0.62f) {
            val notes = floatArrayOf(392f, 311.13f, 261.63f) // G4 Eb4 C4
            notes.forEachIndexed { i, f ->
                tone(it, i * 0.2f, if (i == 2) 0.95f else 0.42f, f, f * 0.995f, gain = 0.8f, decay = 3.5f, harmonic = 0.3f, attack = 0.01f)
            }
        }

        SoundEffect.COUNTDOWN -> render(0.14f, peak = 0.5f) {
            tone(it, 0f, 0.11f, 880f, 880f, gain = 1f, decay = 26f)
        }

        SoundEffect.GO -> render(0.4f, peak = 0.6f) {
            tone(it, 0f, 0.34f, 1320f, 1320f, gain = 1f, decay = 9f, harmonic = 0.25f)
            tone(it, 0f, 0.34f, 660f, 660f, gain = 0.4f, decay = 9f)
        }

        SoundEffect.DANGER -> render(0.24f, peak = 0.62f) {
            // Two knocks, like a heart. High enough for a phone's small speaker.
            tone(it, 0f, 0.1f, 330f, 190f, gain = 1f, decay = 30f, harmonic = 0.4f, attack = 0.003f)
            tone(it, 0.11f, 0.12f, 270f, 150f, gain = 0.75f, decay = 28f, harmonic = 0.4f, attack = 0.003f)
        }

        SoundEffect.TICK -> render(0.07f, peak = 0.5f) {
            // A knock on wood.
            tone(it, 0f, 0.06f, 1250f, 1150f, gain = 1f, decay = 65f, harmonic = 0.35f, attack = 0.001f)
            noise(it, 0f, 0.012f, gain = 0.3f, decay = 220f)
        }

        SoundEffect.CLICK -> render(0.035f, peak = 0.32f) {
            tone(it, 0f, 0.028f, 2100f, 1800f, gain = 1f, decay = 120f)
        }

        SoundEffect.COIN -> render(0.24f, peak = 0.5f) {
            // Two quick bright bell notes: the clink of a coin dropping in.
            bell(it, 0f, 0.15f, 1568f, gain = 0.7f) // G6
            bell(it, 0.045f, 0.19f, 2093f, gain = 0.6f) // C7
        }
    }

    /**
     * A calm 16-second ambient loop: Am(add9) → Fmaj7 → Cmaj7 → G6 pads with a sparse pentatonic
     * pluck melody. Notes that run past the end wrap around, so the loop is seamless.
     */
    fun generateMusicLoop(): ShortArray {
        val chordSeconds = 4f
        val chords = arrayOf(
            floatArrayOf(110.00f, 220.00f, 261.63f, 329.63f, 493.88f),
            floatArrayOf(87.31f, 174.61f, 220.00f, 261.63f, 329.63f),
            floatArrayOf(130.81f, 196.00f, 261.63f, 329.63f, 493.88f),
            floatArrayOf(98.00f, 196.00f, 246.94f, 293.66f, 329.63f),
        )
        val total = (chords.size * chordSeconds * SAMPLE_RATE).toInt()
        val buffer = FloatArray(total)

        chords.forEachIndexed { index, chord ->
            chord.forEachIndexed { voice, f ->
                pad(buffer, index * chordSeconds, chordSeconds + 1.6f, f, gain = if (voice == 0) 0.30f else 0.15f)
            }
        }

        val scale = floatArrayOf(440f, 523.25f, 587.33f, 659.25f, 783.99f) // A minor pentatonic
        val pattern = intArrayOf(0, -1, 2, -1, 4, 3, -1, 1, -1, 2, -1, -1, 3, -1, 0, -1)
        for (step in 0 until 32) {
            val degree = pattern[step % pattern.size]
            if (degree < 0) continue
            val note = scale[(degree + step / pattern.size) % scale.size]
            pluck(buffer, step * 0.5f, note, gain = 0.075f)
        }

        // Gentle one-pole low-pass. Two passes so the filter state is continuous across the loop point.
        var y = 0f
        for (pass in 0 until 2) {
            for (i in buffer.indices) {
                y += 0.32f * (buffer[i] - y)
                if (pass == 1) buffer[i] = y
            }
        }
        return toPcm(buffer, peak = 0.55f)
    }

    // ---------------------------------------------------------------------------------------------
    // Building blocks
    // ---------------------------------------------------------------------------------------------

    private inline fun render(seconds: Float, peak: Float, block: (FloatArray) -> Unit): ShortArray {
        val buffer = FloatArray((seconds * SAMPLE_RATE).toInt())
        block(buffer)
        return toPcm(buffer, peak)
    }

    /** A decaying tone with an optional pitch glide and second harmonic. */
    private fun tone(
        buffer: FloatArray,
        start: Float,
        duration: Float,
        f0: Float,
        f1: Float,
        gain: Float,
        decay: Float,
        harmonic: Float = 0f,
        attack: Float = 0.004f,
    ) {
        val first = (start * SAMPLE_RATE).toInt()
        val count = (duration * SAMPLE_RATE).toInt()
        val fadeSamples = 0.005f * SAMPLE_RATE
        var phase = 0.0
        for (n in 0 until count) {
            val i = first + n
            if (i >= buffer.size) break
            val t = n.toFloat() / SAMPLE_RATE
            val freq = f0 + (f1 - f0) * (n.toFloat() / count)
            phase += TWO_PI * freq / SAMPLE_RATE
            val envelope = min(1f, t / attack) * exp(-decay * t) * min(1f, (count - n) / fadeSamples)
            val sample = sin(phase) + harmonic * sin(2.0 * phase)
            buffer[i] += (gain * envelope * sample).toFloat()
        }
    }

    /** Bell-like tone: inharmonic partials with a medium decay. */
    private fun bell(buffer: FloatArray, start: Float, duration: Float, freq: Float, gain: Float) {
        tone(buffer, start, duration, freq, freq, gain, decay = 7f)
        tone(buffer, start, duration * 0.7f, freq * 2.0f, freq * 2.0f, gain * 0.35f, decay = 11f)
        tone(buffer, start, duration * 0.5f, freq * 3.01f, freq * 3.01f, gain * 0.12f, decay = 16f)
    }

    /** Short noise burst from a deterministic generator (same sound on every device). */
    private fun noise(buffer: FloatArray, start: Float, duration: Float, gain: Float, decay: Float) {
        val first = (start * SAMPLE_RATE).toInt()
        val count = (duration * SAMPLE_RATE).toInt()
        var seed = 0x2545F491
        var smooth = 0f
        for (n in 0 until count) {
            val i = first + n
            if (i >= buffer.size) break
            seed = seed * 1103515245 + 12345
            val white = ((seed ushr 8) and 0xFFFF) / 32768f - 1f
            smooth += 0.5f * (white - smooth)
            val t = n.toFloat() / SAMPLE_RATE
            buffer[i] += gain * smooth * exp(-decay * t)
        }
    }

    /** Sustained pad voice (two slightly detuned sines) that wraps around the buffer end. */
    private fun pad(buffer: FloatArray, start: Float, duration: Float, freq: Float, gain: Float) {
        val first = (start * SAMPLE_RATE).toInt()
        val count = (duration * SAMPLE_RATE).toInt()
        val attack = 1.2f * SAMPLE_RATE
        val release = 1.6f * SAMPLE_RATE
        var p1 = 0.0
        var p2 = 0.0
        val step1 = TWO_PI * freq / SAMPLE_RATE
        val step2 = TWO_PI * freq * 1.0035 / SAMPLE_RATE
        for (n in 0 until count) {
            val envelope = min(1f, n / attack) * min(1f, (count - n) / release)
            p1 += step1
            p2 += step2
            val sample = 0.5 * (sin(p1) + sin(p2)) + 0.12 * sin(2.0 * p1)
            val i = (first + n) % buffer.size
            buffer[i] += (gain * envelope * sample).toFloat()
        }
    }

    private fun pluck(buffer: FloatArray, start: Float, freq: Float, gain: Float) {
        val first = (start * SAMPLE_RATE).toInt()
        val count = (1.4f * SAMPLE_RATE).toInt()
        var phase = 0.0
        val step = TWO_PI * freq / SAMPLE_RATE
        for (n in 0 until count) {
            val t = n.toFloat() / SAMPLE_RATE
            phase += step
            val envelope = min(1f, t / 0.006f) * exp(-4.5f * t)
            val sample = sin(phase) + 0.25 * sin(2.0 * phase)
            val i = (first + n) % buffer.size
            buffer[i] += (gain * envelope * sample).toFloat()
        }
    }

    private fun toPcm(buffer: FloatArray, peak: Float): ShortArray {
        var max = 0f
        for (v in buffer) max = maxOf(max, abs(v))
        val scale = if (max > 0f) peak / max else 0f
        return ShortArray(buffer.size) { i -> (buffer[i] * scale * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort() }
    }
}

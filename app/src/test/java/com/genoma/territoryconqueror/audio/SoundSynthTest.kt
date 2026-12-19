package com.genoma.territoryconqueror.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.abs

class SoundSynthTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `every effect is audible, short and never clips`() {
        for (effect in SoundEffect.entries) {
            val pcm = SoundSynth.generate(effect)
            val seconds = pcm.size.toFloat() / SoundSynth.SAMPLE_RATE
            assertTrue("$effect length $seconds", seconds in 0.02f..1.5f)
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("$effect is silent", peak > 3000)
            assertTrue("$effect clips ($peak)", peak < 32000) // headroom left for SoundPool mixing
        }
    }

    @Test
    fun `effects end quietly, so there is no click at the tail`() {
        for (effect in SoundEffect.entries) {
            val pcm = SoundSynth.generate(effect)
            val tail = pcm.takeLast(32).maxOf { abs(it.toInt()) }
            assertTrue("$effect tail $tail", tail < 1500)
        }
    }

    @Test
    fun `synthesis is deterministic`() {
        // Cached WAVs are regenerated only when missing, so the output must be stable.
        assertArrayEquals(SoundSynth.generate(SoundEffect.CAPTURE), SoundSynth.generate(SoundEffect.CAPTURE))
        assertArrayEquals(SoundSynth.generate(SoundEffect.ELIMINATION), SoundSynth.generate(SoundEffect.ELIMINATION))
    }

    @Test
    fun `music loop is 16 seconds and seamless at the loop point`() {
        val loop = SoundSynth.generateMusicLoop()
        assertEquals(16 * SoundSynth.SAMPLE_RATE, loop.size)
        var maxStep = 0
        for (i in 1 until loop.size) maxStep = maxOf(maxStep, abs(loop[i] - loop[i - 1]))
        val wrapStep = abs(loop.first() - loop.last())
        assertTrue("wrap step $wrapStep vs max in-loop step $maxStep", wrapStep <= maxStep)
    }

    @Test
    fun `wav round trip preserves samples and header`() {
        val pcm = ShortArray(1000) { ((it * 37) % 65536 - 32768).toShort() }
        val file = temp.newFile("tone.wav")
        WavWriter.write(file, pcm, SoundSynth.SAMPLE_RATE)
        val bytes = file.readBytes()
        assertEquals(WavWriter.HEADER_BYTES + pcm.size * 2, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(bytes, 36, 4, Charsets.US_ASCII))
        assertArrayEquals(pcm, WavWriter.readPcm(file))
    }

    @Test
    fun `invalid or missing cache files are rejected`() {
        val garbage = temp.newFile("bad.wav").apply { writeBytes(ByteArray(100) { 7 }) }
        assertNull(WavWriter.readPcm(garbage))
        assertNull(WavWriter.readPcm(temp.root.resolve("missing.wav")))
        val truncated = temp.newFile("short.wav").apply { writeBytes(ByteArray(10)) }
        assertNull(WavWriter.readPcm(truncated))
    }
}

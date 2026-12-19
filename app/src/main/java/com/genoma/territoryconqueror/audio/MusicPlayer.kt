package com.genoma.territoryconqueror.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.max
import kotlin.math.min

/**
 * Streams a looping PCM buffer through an [AudioTrack] on its own thread. Seamless looping, no
 * size limits (unlike static AudioTracks), and volume changes apply within about 0.1 s.
 */
class MusicPlayer {

    @Volatile
    private var pcm: ShortArray? = null

    @Volatile
    private var wantPlaying = false

    @Volatile
    private var volume = 0.5f

    @Volatile
    private var released = false

    private var thread: Thread? = null

    fun setLoop(data: ShortArray) {
        pcm = data
        ensureThread()
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
    }

    fun play() {
        wantPlaying = true
        ensureThread()
    }

    fun pause() {
        wantPlaying = false
    }

    fun release() {
        released = true
    }

    @Synchronized
    private fun ensureThread() {
        if (thread != null || released || pcm == null || !wantPlaying) return
        thread = Thread(::streamLoop, "TerritoryMusic").apply {
            isDaemon = true
            start()
        }
    }

    private fun streamLoop() {
        val data = pcm ?: return
        val track = createTrack() ?: return
        var position = 0
        var appliedVolume = -1f
        try {
            while (!released) {
                if (!wantPlaying) {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                    Thread.sleep(80)
                    continue
                }
                val v = volume
                if (v != appliedVolume) {
                    track.setVolume(v)
                    appliedVolume = v
                }
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
                val count = min(CHUNK_SAMPLES, data.size - position)
                val written = track.write(data, position, count)
                if (written < 0) break
                position = (position + written) % data.size
            }
        } catch (_: InterruptedException) {
            // shutting down
        } catch (_: IllegalStateException) {
            // track invalidated by the system
        } finally {
            track.release()
            synchronized(this) { thread = null }
        }
    }

    private fun createTrack(): AudioTrack? = try {
        val minBuffer = AudioTrack.getMinBufferSize(
            SoundSynth.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SoundSynth.SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(max(minBuffer, 8192) * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val CHUNK_SAMPLES = 2048
    }
}

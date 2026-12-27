package com.genoma.territoryconqueror.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.genoma.territoryconqueror.data.GameSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicIntegerArray

/**
 * Plays short effects through [SoundPool] and the ambient loop through [MusicPlayer].
 *
 * The first launch synthesises every sound (about 0.3 s, in the background) and caches it as WAV
 * files in the cache directory. Later launches just load the files. [play] is thread-safe and
 * silently does nothing until the sounds are ready or when effects are switched off.
 */
class SoundEngine(private val context: Context, scope: CoroutineScope) {

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val sampleIds = AtomicIntegerArray(SoundEffect.entries.size)
    private val loadedSamples: MutableSet<Int> = ConcurrentHashMap.newKeySet()
    private val music = MusicPlayer()

    @Volatile
    private var effectsEnabled = true

    @Volatile
    private var musicEnabled = true

    @Volatile
    private var effectsVolume = 0.8f

    @Volatile
    private var musicVolume = 0.45f

    @Volatile
    private var inForeground = false

    private val _ready = MutableStateFlow(false)

    /** True once the sounds are built (or building them failed): the loading screen waits for it. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedSamples.add(sampleId)
        }
        scope.launch(Dispatchers.IO) {
            try {
                prepare()
            } finally {
                _ready.value = true
            }
        }
    }

    private fun prepare() {
        val dir = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }
        for (effect in SoundEffect.entries) {
            val file = File(dir, "${effect.name.lowercase()}.wav")
            if (!file.exists() || file.length() <= WavWriter.HEADER_BYTES) {
                WavWriter.write(file, SoundSynth.generate(effect), SoundSynth.SAMPLE_RATE)
            }
            sampleIds.set(effect.ordinal, pool.load(file.path, 1))
        }

        val musicFile = File(dir, "ambient_loop.wav")
        val loop = WavWriter.readPcm(musicFile)?.takeIf { it.isNotEmpty() }
            ?: SoundSynth.generateMusicLoop().also { WavWriter.write(musicFile, it, SoundSynth.SAMPLE_RATE) }
        music.setLoop(loop)
        music.setVolume(musicVolume)
        updateMusic()
    }

    /** Plays an effect. [volume] scales the user's effects volume. [rate] shifts the pitch (0.5..2). */
    fun play(effect: SoundEffect, volume: Float = 1f, rate: Float = 1f) {
        if (!effectsEnabled) return
        val id = sampleIds.get(effect.ordinal)
        if (id == 0 || id !in loadedSamples) return
        val v = (effectsVolume * volume).coerceIn(0f, 1f)
        if (v <= 0.001f) return
        pool.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun applySettings(settings: GameSettings) {
        effectsEnabled = settings.effectsEnabled
        musicEnabled = settings.musicEnabled
        effectsVolume = settings.effectsVolume
        musicVolume = settings.musicVolume
        music.setVolume(settings.musicVolume)
        updateMusic()
    }

    /** Music only plays while the app is visible. */
    fun setForeground(foreground: Boolean) {
        inForeground = foreground
        updateMusic()
    }

    private fun updateMusic() {
        if (inForeground && musicEnabled && musicVolume > 0.001f) music.play() else music.pause()
    }

    private companion object {
        const val CACHE_DIR = "audio_v1"
    }
}

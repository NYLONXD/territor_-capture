package com.genoma.territoryconqueror.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = MemoryDataStore()
    private val repository = SettingsRepository(store, scope)

    /** The one switch for music and effects in versions up to 4.0.0. */
    private val oldSound = booleanPreferencesKey("sound_enabled")

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `a new player hears everything and sees all motion`() = runBlocking {
        val settings = repository.load()
        assertTrue(settings.musicEnabled)
        assertTrue(settings.effectsEnabled)
        assertTrue(settings.hapticsEnabled)
        assertFalse(settings.reducedMotion)
    }

    @Test
    fun `someone who had switched the sound off stays in silence after the update`() = runBlocking {
        store.edit { it[oldSound] = false }
        val settings = repository.load()
        assertFalse(settings.musicEnabled)
        assertFalse(settings.effectsEnabled)
    }

    @Test
    fun `from there, each switch goes its own way`() = runBlocking {
        store.edit { it[oldSound] = false }
        repository.setEffectsEnabled(true)
        assertTrue(repository.load().effectsEnabled)
        assertFalse(repository.load().musicEnabled)

        repository.setMusicEnabled(true)
        repository.setEffectsEnabled(false)
        assertTrue(repository.load().musicEnabled)
        assertFalse(repository.load().effectsEnabled)
    }

    @Test
    fun `the joystick is on the left until you choose the right, and stays there`() = runBlocking {
        assertEquals(ThumbSide.LEFT, repository.load().thumbSide)
        repository.setThumbSide(ThumbSide.RIGHT)
        assertEquals(ThumbSide.RIGHT, repository.load().thumbSide)
    }

    @Test
    fun `the first match's lesson is taught once`() = runBlocking {
        assertFalse(repository.load().lessonDone)
        repository.setLessonDone(true)
        assertTrue(repository.load().lessonDone)
    }

    @Test
    fun `reduced motion is remembered`() = runBlocking {
        repository.setReducedMotion(true)
        assertTrue(repository.load().reducedMotion)
    }
}

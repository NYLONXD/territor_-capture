package com.genoma.scribblands

import android.content.Context
import com.genoma.scribblands.audio.SoundEngine
import com.genoma.scribblands.auth.AccountRepository
import com.genoma.scribblands.character.CharacterLibrary
import com.genoma.scribblands.data.ProfileRepository
import com.genoma.scribblands.data.SettingsRepository
import com.genoma.scribblands.data.StatsRepository
import com.genoma.scribblands.data.profileDataStore
import com.genoma.scribblands.data.settingsDataStore
import com.genoma.scribblands.data.statsDataStore
import com.genoma.scribblands.feedback.Haptics
import com.genoma.scribblands.online.OnlineRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency injection: the app-wide singletons, created once in [TerritoryApplication].
 * A DI framework would be overkill for a handful of objects.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsRepository = SettingsRepository(appContext.settingsDataStore, appScope)
    val statsRepository = StatsRepository(appContext.statsDataStore)
    /** Coins and bought store items. */
    val profileRepository = ProfileRepository(appContext.profileDataStore, appScope)
    val soundEngine = SoundEngine(appContext, appScope)
    val haptics = Haptics(appContext)
    val characters = CharacterLibrary(appContext.assets)
    val online = OnlineRepository(appScope)
    val accounts = AccountRepository(appContext)

    init {
        // Keep audio and haptics in sync with the user's settings.
        appScope.launch {
            settingsRepository.settings.collect { settings ->
                soundEngine.applySettings(settings)
                haptics.enabled = settings.hapticsEnabled
            }
        }
    }
}

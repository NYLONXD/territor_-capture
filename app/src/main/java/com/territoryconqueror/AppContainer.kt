package com.territoryconqueror

import android.content.Context
import com.territoryconqueror.audio.SoundEngine
import com.territoryconqueror.auth.AccountRepository
import com.territoryconqueror.character.CharacterLibrary
import com.territoryconqueror.data.ProfileRepository
import com.territoryconqueror.data.SettingsRepository
import com.territoryconqueror.data.StatsRepository
import com.territoryconqueror.data.profileDataStore
import com.territoryconqueror.data.settingsDataStore
import com.territoryconqueror.data.statsDataStore
import com.territoryconqueror.feedback.Haptics
import com.territoryconqueror.online.OnlineRepository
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

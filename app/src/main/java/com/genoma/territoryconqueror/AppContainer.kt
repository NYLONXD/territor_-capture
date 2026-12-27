package com.genoma.territoryconqueror

import android.content.Context
import com.genoma.territoryconqueror.audio.SoundEngine
import com.genoma.territoryconqueror.auth.AccountRepository
import com.genoma.territoryconqueror.character.CharacterLibrary
import com.genoma.territoryconqueror.cloud.CloudSave
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.data.StatsRepository
import com.genoma.territoryconqueror.data.TutorialRecord
import com.genoma.territoryconqueror.data.TrustedClock
import com.genoma.territoryconqueror.data.cloudDataStore
import com.genoma.territoryconqueror.data.profileDataStore
import com.genoma.territoryconqueror.data.settingsDataStore
import com.genoma.territoryconqueror.data.statsDataStore
import com.genoma.territoryconqueror.feedback.Haptics
import com.genoma.territoryconqueror.online.InternetMonitor
import com.genoma.territoryconqueror.online.OnlineRepository
import com.google.firebase.firestore.FirebaseFirestore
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
    val tutorialRecord = TutorialRecord(settingsRepository, profileRepository, statsRepository)
    val soundEngine = SoundEngine(appContext, appScope)
    val haptics = Haptics(appContext)
    val characters = CharacterLibrary(appContext.assets)
    val online = OnlineRepository(appScope)
    /** Whether the phone can reach the internet: the game asks for a connection while it's missing. */
    val internet = InternetMonitor(appContext)
    val accounts = AccountRepository(appContext)

    /** The real time, for the chest: the phone's own clock can be changed. */
    val clock = TrustedClock()

    /** The signed-in player's Firestore document and cloud save. Null in builds without Firebase. */
    val cloudSave: CloudSave? = if (!accounts.isConfigured) null else CloudSave(
        firestore = FirebaseFirestore.getInstance(),
        account = accounts.account,
        profiles = profileRepository,
        stats = statsRepository,
        settings = settingsRepository,
        syncStore = appContext.cloudDataStore,
        scope = appScope,
    )

    init {
        appScope.launch { clock.keepTrying(internet.online) }
        appScope.launch {
            profileRepository.startUnlocks(playedBefore = settingsRepository.hasSavedAnything())
            settingsRepository.startTutorial() // saves something, so only after that question
        }
        // Keep audio and haptics in sync with the user's settings.
        appScope.launch {
            settingsRepository.settings.collect { settings ->
                soundEngine.applySettings(settings)
                haptics.enabled = settings.hapticsEnabled
            }
        }
    }
}

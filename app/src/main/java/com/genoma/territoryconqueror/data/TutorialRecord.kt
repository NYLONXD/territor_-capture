package com.genoma.territoryconqueror.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Who still needs the tutorial, and its coins, paid once.
 *
 * Both facts are kept twice. In the player's profile they follow the player to every phone they sign
 * in on. In this phone's settings they outlast signing out, which empties the profile: otherwise
 * signing out and in again would pay the coins a second time.
 */
class TutorialRecord(
    private val settings: SettingsRepository,
    private val profiles: ProfileRepository,
    private val stats: StatsRepository,
) {
    private val mutex = Mutex()

    /**
     * True for a new player: nobody has finished or skipped the tutorial here, nor played a match,
     * nor used an older version of the app on this phone ([SettingsRepository.startTutorial]).
     */
    suspend fun isNeeded(): Boolean {
        if (settings.load().tutorialDone) return false
        val profile = profiles.load()
        return !profile.tutorialDone && profile.unlocks.career.matches == 0 && stats.load().gamesPlayed == 0
    }

    /** Skipped: it counts as finished, without the coins. A replay can still earn them. */
    suspend fun skip() = mutex.withLock {
        profiles.change { it.copy(tutorialDone = true) }
        settings.setTutorialDone()
    }

    /** All steps done. @return the coins paid for it now, 0 if they were paid before. */
    suspend fun complete(): Int = mutex.withLock {
        val paidOnThisPhone = settings.load().tutorialPaid
        var coins = 0
        profiles.change { before ->
            // Not marked as paid in a profile that got nothing: signing in would take the coins off again (SaveMerge).
            val after = if (paidOnThisPhone) before else before.withTutorialReward()
            coins = after.coins - before.coins
            after.copy(tutorialDone = true)
        }
        settings.setTutorialPaid()
        coins
    }
}

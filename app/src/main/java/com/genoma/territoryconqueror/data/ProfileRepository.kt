package com.genoma.territoryconqueror.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.store.StoreItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

/**
 * Saves the [PlayerProfile] (coins, bought items, daily gifts and missions) with DataStore on this
 * phone. While the player is signed in, CloudSave copies it to their Google account as well.
 *
 * Every change goes through `dataStore.edit`, which runs one change at a time, so two quick taps
 * on "Buy" can never spend the same coins twice.
 */
class ProfileRepository(
    private val dataStore: DataStore<Preferences>,
    scope: CoroutineScope,
) {
    val profile: StateFlow<PlayerProfile> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toProfile() }
        .stateIn(scope, SharingStarted.Eagerly, PlayerProfile())

    /**
     * Adds a finished match: its [coins], and what it did for today's missions.
     * @return the missions this match completed.
     */
    suspend fun recordMatch(coins: Int, result: MatchResult, playerId: Int, today: Long): List<Mission> {
        var completed = emptyList<Mission>()
        change { before ->
            before.withMatch(coins, result, playerId, today).also { after ->
                completed = Missions.forDay(today).filter { after.missions.isDone(it) && !before.missions.on(today).isDone(it) }
            }
        }
        return completed
    }

    /**
     * Call once at app start. Characters, themes and maps that used to be free became mission rewards:
     * a player from before that ([playedBefore]) keeps them all, without popups.
     */
    suspend fun startUnlocks(playedBefore: Boolean) {
        dataStore.edit { prefs ->
            if (prefs[UNLOCKS_STARTED] == true) return@edit
            val profile = prefs.toProfile() // has them already if anything was ever saved here
            prefs.write(if (playedBefore) profile.copy(ownedItemIds = profile.ownedItemIds + UnlockMissions.ONCE_FREE) else profile)
        }
    }

    /** The popup of this finished unlock mission was closed: never show it again. */
    suspend fun markUnlockSeen(missionId: String) = change { it.withUnlockSeen(missionId) }

    /**
     * Opens the chest at [now] (real time, from [TrustedClock]); the next 24 hours start then.
     * @return what was inside, already added, or null if it is still locked. Two quick taps open it once.
     */
    suspend fun openChest(now: Long): ChestReward? {
        var found: ChestReward? = null
        change { before ->
            val reward = ChestRewards.pick(before)
            before.openChest(now, reward).also { after -> found = reward.takeIf { after !== before } }
        }
        return found
    }

    /** Collects today's gift. Does nothing if it was collected already. */
    suspend fun claimDaily(today: Long) = change { it.claimDaily(today) }

    /** Collects the reward of a finished mission, once. */
    suspend fun claimMission(mission: Mission, today: Long) = change { it.claimMission(mission, today) }

    /** The stored profile, waiting for the first read from disk (unlike [profile]'s first value). */
    suspend fun load(): PlayerProfile = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .first()
        .toProfile()

    /** Replaces the profile with [transform] of it, in one step (the cloud save uses this). */
    suspend fun change(transform: (PlayerProfile) -> PlayerProfile) {
        dataStore.edit { prefs -> prefs.write(transform(prefs.toProfile()).settleUnlocks()) }
    }

    /** Buys [item] if the player can afford it and doesn't own it yet. */
    suspend fun purchase(item: StoreItem): PurchaseResult {
        var result: PurchaseResult = PurchaseResult.AlreadyOwned
        dataStore.edit { prefs ->
            result = prefs.toProfile().purchase(item)
            (result as? PurchaseResult.Purchased)?.let { prefs.write(it.profile) }
        }
        return result
    }

    private fun Preferences.toProfile(): PlayerProfile {
        val defaults = PlayerProfile()
        // A profile saved by a version without unlock missions: its owner had these items for free.
        val fromBefore = this[UNLOCKS_STARTED] != true && asMap().isNotEmpty()
        return PlayerProfile(
            coins = this[COINS] ?: defaults.coins, // a new player gets the starter coins
            lifetimeCoins = this[LIFETIME_COINS] ?: defaults.lifetimeCoins,
            ownedItemIds = this[OWNED].orEmpty() + if (fromBefore) UnlockMissions.ONCE_FREE else emptySet(),
            lastDailyClaim = this[DAILY_DAY] ?: defaults.lastDailyClaim,
            dailyStreak = this[DAILY_STREAK] ?: defaults.dailyStreak,
            missions = MissionTally(
                day = this[MISSION_DAY] ?: DailyReward.NEVER,
                matches = this[MISSION_MATCHES] ?: 0,
                wins = this[MISSION_WINS] ?: 0,
                takedowns = this[MISSION_TAKEDOWNS] ?: 0,
                captured = this[MISSION_CAPTURED] ?: 0f,
                held = this[MISSION_HELD] ?: 0f,
                survived = this[MISSION_SURVIVED] ?: 0,
                collected = this[MISSION_COLLECTED] ?: emptySet(),
            ),
            unlocks = UnlockProgress(
                career = MissionTally(
                    matches = this[CAREER_MATCHES] ?: 0,
                    wins = this[CAREER_WINS] ?: 0,
                    takedowns = this[CAREER_TAKEDOWNS] ?: 0,
                    captured = this[CAREER_CAPTURED] ?: 0f,
                    held = this[CAREER_HELD] ?: 0f,
                    survived = this[CAREER_SURVIVED] ?: 0,
                ),
                finished = this[UNLOCKS_FINISHED] ?: emptySet(),
                seen = this[UNLOCKS_SEEN] ?: emptySet(),
            ),
            chestOpenedAt = this[CHEST_OPENED_AT] ?: defaults.chestOpenedAt,
            tutorialDone = this[TUTORIAL_DONE] ?: defaults.tutorialDone,
            tutorialPaid = this[TUTORIAL_PAID] ?: defaults.tutorialPaid,
        )
    }

    private fun MutablePreferences.write(profile: PlayerProfile) {
        this[COINS] = profile.coins
        this[LIFETIME_COINS] = profile.lifetimeCoins
        this[OWNED] = profile.ownedItemIds
        this[DAILY_DAY] = profile.lastDailyClaim
        this[DAILY_STREAK] = profile.dailyStreak
        val tally = profile.missions
        this[MISSION_DAY] = tally.day
        this[MISSION_MATCHES] = tally.matches
        this[MISSION_WINS] = tally.wins
        this[MISSION_TAKEDOWNS] = tally.takedowns
        this[MISSION_CAPTURED] = tally.captured
        this[MISSION_HELD] = tally.held
        this[MISSION_SURVIVED] = tally.survived
        this[MISSION_COLLECTED] = tally.collected
        val career = profile.unlocks.career
        this[UNLOCKS_STARTED] = true
        this[CAREER_MATCHES] = career.matches
        this[CAREER_WINS] = career.wins
        this[CAREER_TAKEDOWNS] = career.takedowns
        this[CAREER_CAPTURED] = career.captured
        this[CAREER_HELD] = career.held
        this[CAREER_SURVIVED] = career.survived
        this[UNLOCKS_FINISHED] = profile.unlocks.finished
        this[UNLOCKS_SEEN] = profile.unlocks.seen
        this[CHEST_OPENED_AT] = profile.chestOpenedAt
        this[TUTORIAL_DONE] = profile.tutorialDone
        this[TUTORIAL_PAID] = profile.tutorialPaid
    }

    private companion object {
        val COINS = intPreferencesKey("coins")
        val LIFETIME_COINS = intPreferencesKey("lifetime_coins")
        val OWNED = stringSetPreferencesKey("owned_items")
        val DAILY_DAY = longPreferencesKey("daily_claim_day")
        val DAILY_STREAK = intPreferencesKey("daily_streak")
        val MISSION_DAY = longPreferencesKey("mission_day")
        val MISSION_MATCHES = intPreferencesKey("mission_matches")
        val MISSION_WINS = intPreferencesKey("mission_wins")
        val MISSION_TAKEDOWNS = intPreferencesKey("mission_takedowns")
        val MISSION_CAPTURED = floatPreferencesKey("mission_captured")
        val MISSION_HELD = floatPreferencesKey("mission_held")
        val MISSION_SURVIVED = intPreferencesKey("mission_survived")
        val MISSION_COLLECTED = stringSetPreferencesKey("mission_collected")

        /** Set by every version that knows unlock missions. */
        val UNLOCKS_STARTED = booleanPreferencesKey("unlocks_started")
        val CAREER_MATCHES = intPreferencesKey("career_matches")
        val CAREER_WINS = intPreferencesKey("career_wins")
        val CAREER_TAKEDOWNS = intPreferencesKey("career_takedowns")
        val CAREER_CAPTURED = floatPreferencesKey("career_captured")
        val CAREER_HELD = floatPreferencesKey("career_held")
        val CAREER_SURVIVED = intPreferencesKey("career_survived")
        val UNLOCKS_FINISHED = stringSetPreferencesKey("unlocks_finished")
        val UNLOCKS_SEEN = stringSetPreferencesKey("unlocks_seen")
        val CHEST_OPENED_AT = longPreferencesKey("chest_opened_at")
        val TUTORIAL_DONE = booleanPreferencesKey("tutorial_done")
        val TUTORIAL_PAID = booleanPreferencesKey("tutorial_paid")
    }
}

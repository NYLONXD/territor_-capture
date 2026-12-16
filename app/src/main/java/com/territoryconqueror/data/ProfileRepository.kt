package com.territoryconqueror.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.territoryconqueror.store.StoreItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

/**
 * Saves the [PlayerProfile] (coins and bought items) with DataStore, on this device only.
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

    /** Adds coins earned in a match. Returns the profile after the change. */
    suspend fun award(coins: Int): PlayerProfile {
        var after = PlayerProfile()
        dataStore.edit { prefs ->
            after = prefs.toProfile().withReward(coins)
            prefs.write(after)
        }
        return after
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
        return PlayerProfile(
            coins = this[COINS] ?: defaults.coins, // a new player gets the starter coins
            lifetimeCoins = this[LIFETIME_COINS] ?: defaults.lifetimeCoins,
            ownedItemIds = this[OWNED] ?: defaults.ownedItemIds,
        )
    }

    private fun MutablePreferences.write(profile: PlayerProfile) {
        this[COINS] = profile.coins
        this[LIFETIME_COINS] = profile.lifetimeCoins
        this[OWNED] = profile.ownedItemIds
    }

    private companion object {
        val COINS = intPreferencesKey("coins")
        val LIFETIME_COINS = intPreferencesKey("lifetime_coins")
        val OWNED = stringSetPreferencesKey("owned_items")
    }
}

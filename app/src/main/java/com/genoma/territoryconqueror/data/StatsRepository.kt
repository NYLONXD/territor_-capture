package com.genoma.territoryconqueror.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.genoma.territoryconqueror.core.model.MatchResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Persists [PlayerStats] locally. No backend or account: everything stays on the device. */
class StatsRepository(private val dataStore: DataStore<Preferences>) {

    val stats: Flow<PlayerStats> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toStats() }

    /** Adds a finished match to the totals atomically. */
    suspend fun recordMatch(result: MatchResult): StatsUpdate {
        var update = StatsUpdate(PlayerStats(), isNewBest = false)
        dataStore.edit { prefs ->
            val before = prefs.toStats()
            val after = before.withMatch(result)
            prefs[GAMES] = after.gamesPlayed
            prefs[VICTORIES] = after.victories
            prefs[ELIMINATIONS] = after.totalEliminations
            prefs[CAPTURED] = after.totalCapturedCells
            prefs[BEST_PERCENT] = after.bestPercent
            update = StatsUpdate(after, isNewBest = after.bestPercent > before.bestPercent)
        }
        return update
    }

    private fun Preferences.toStats() = PlayerStats(
        gamesPlayed = this[GAMES] ?: 0,
        victories = this[VICTORIES] ?: 0,
        totalEliminations = this[ELIMINATIONS] ?: 0,
        totalCapturedCells = this[CAPTURED] ?: 0L,
        bestPercent = this[BEST_PERCENT] ?: 0f,
    )

    private companion object {
        val GAMES = intPreferencesKey("games_played")
        val VICTORIES = intPreferencesKey("victories")
        val ELIMINATIONS = intPreferencesKey("eliminations")
        val CAPTURED = longPreferencesKey("captured_cells")
        val BEST_PERCENT = floatPreferencesKey("best_percent")
    }
}

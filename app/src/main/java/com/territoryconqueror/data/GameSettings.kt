package com.territoryconqueror.data

import com.territoryconqueror.core.model.Difficulty

/** User preferences, persisted with DataStore by [SettingsRepository]. */
data class GameSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val musicVolume: Float = 0.45f,
    val effectsVolume: Float = 0.8f,
    val matchDurationSeconds: Int = 180,
) {
    companion object {
        val MATCH_DURATIONS = listOf(120, 180, 300)
    }
}

package com.genoma.territoryconqueror.cloud

import com.genoma.territoryconqueror.data.MissionTally
import com.genoma.territoryconqueror.data.PlayerLook
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.data.UnlockMissions
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveCodecTest {

    private val save = SaveGame(
        profile = PlayerProfile(
            coins = 730,
            lifetimeCoins = 2_450,
            ownedItemIds = setOf("theme.candy", "character.bear", "map.ocean"),
            lastDailyClaim = 20_441,
            dailyStreak = 5,
            missions = MissionTally(20_441, matches = 2, wins = 1, takedowns = 3, captured = 12.345f, held = 27.5f, survived = 1, collected = setOf("win1")),
            tutorialDone = true,
            tutorialPaid = true,
        ),
        stats = PlayerStats(gamesPlayed = 42, victories = 17, totalEliminations = 60, totalCapturedCells = 1_234_567_890_123L, bestPercent = 63.21f),
        look = PlayerLook("candy", "bear", "Alex", mapId = "ocean"),
    )

    @Test
    fun `a save survives the round trip`() {
        assertEquals(save, SaveCodec.fromMap(SaveCodec.toMap(save)))
    }

    @Test
    fun `reads numbers the way Firestore returns them`() {
        // Firestore gives whole numbers back as Long and decimals as Double.
        fun firestoreStyle(value: Any?): Any? = when (value) {
            is Int -> value.toLong()
            is Float -> value.toDouble()
            is Map<*, *> -> value.mapValues { firestoreStyle(it.value) }
            is List<*> -> value.map(::firestoreStyle)
            else -> value
        }
        val stored = firestoreStyle(SaveCodec.toMap(save)) as Map<*, *>
        assertEquals(save, SaveCodec.fromMap(stored))
    }

    @Test
    fun `missing or malformed fields take their defaults`() {
        assertEquals(SaveGame(PlayerProfile(ownedItemIds = UnlockMissions.ONCE_FREE)), SaveCodec.fromMap(emptyMap<String, Any>())) // from before unlock missions

        val odd = mapOf("coins" to "lots", "ownedItems" to listOf("theme.candy", 7, null), "missions" to "none", "stats" to mapOf("bestPercent" to Double.NaN))
        val read = SaveCodec.fromMap(odd)
        assertEquals(PlayerProfile.STARTER_COINS, read.profile.coins)
        assertEquals(setOf("theme.candy") + UnlockMissions.ONCE_FREE, read.profile.ownedItemIds)
        assertEquals(MissionTally(), read.profile.missions)
        assertEquals(0f, read.stats.bestPercent)
    }
}

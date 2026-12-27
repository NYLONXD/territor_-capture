package com.genoma.territoryconqueror.cloud

import com.genoma.territoryconqueror.data.MissionTally
import com.genoma.territoryconqueror.data.PlayerLook
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.tutorial.TutorialConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveMergeTest {

    private val fresh = SaveGame.FRESH

    private fun save(
        coins: Int = PlayerProfile.STARTER_COINS,
        earned: Int = 0,
        owned: Set<String> = emptySet(),
        games: Int = 0,
        best: Float = 0f,
        look: PlayerLook = PlayerLook(),
        missions: MissionTally = MissionTally(),
        dailyDay: Long = -1,
        streak: Int = 0,
    ) = SaveGame(
        profile = PlayerProfile(coins, earned, owned, dailyDay, streak, missions),
        stats = PlayerStats(gamesPlayed = games, bestPercent = best),
        look = look,
    )

    @Test
    fun `a fresh guest who signs in gets the account's save`() {
        val account = save(coins = 900, earned = 1200, owned = setOf("theme.candy", "character.cat"), games = 30, best = 41f, look = PlayerLook("candy", "cat", "Alex"))
        assertEquals(account, SaveMerge.merge(fresh, fresh, account))
    }

    @Test
    fun `a guest's progress is added to the account's, starter coins once`() {
        val guest = save(coins = 150, earned = 50, owned = setOf("character.bear"), games = 3, best = 20f)
        val account = save(coins = 300, earned = 200, owned = setOf("theme.candy"), games = 10, best = 35f)

        val merged = SaveMerge.merge(fresh, guest, account)

        assertEquals(350, merged.profile.coins)
        assertEquals(250, merged.profile.lifetimeCoins)
        assertEquals(setOf("character.bear", "theme.candy"), merged.profile.ownedItemIds)
        assertEquals(13, merged.stats.gamesPlayed)
        assertEquals(35f, merged.stats.bestPercent)
    }

    @Test
    fun `coins spent on another phone stay spent`() {
        val base = save(coins = 500, earned = 400)
        val otherPhone = save(coins = 100, earned = 400, owned = setOf("theme.candy"))
        val thisPhone = base

        val merged = SaveMerge.merge(base, thisPhone, otherPhone)

        assertEquals(100, merged.profile.coins)
        assertEquals(setOf("theme.candy"), merged.profile.ownedItemIds)
    }

    @Test
    fun `coins earned on two phones add up`() {
        val base = save(coins = 500, earned = 400, games = 10)
        val thisPhone = save(coins = 550, earned = 450, games = 11)
        val otherPhone = save(coins = 600, earned = 500, games = 12)

        val merged = SaveMerge.merge(base, thisPhone, otherPhone)

        assertEquals(650, merged.profile.coins)
        assertEquals(550, merged.profile.lifetimeCoins)
        assertEquals(13, merged.stats.gamesPlayed)
    }

    @Test
    fun `spending more than the balance on two phones leaves zero, not less`() {
        val base = save(coins = 500)
        val merged = SaveMerge.merge(base, save(coins = 100), save(coins = 50))
        assertEquals(0, merged.profile.coins)
    }

    @Test
    fun `nothing changed on this phone means the account's save`() {
        val base = save(coins = 500, earned = 400, games = 10)
        val account = save(coins = 720, earned = 620, games = 14, best = 50f)
        assertEquals(account, SaveMerge.merge(base, base, account))
    }

    @Test
    fun `nothing changed in the account means this phone's save`() {
        val base = save(coins = 500, earned = 400, games = 10)
        val phone = save(coins = 720, earned = 620, games = 14, best = 50f)
        assertEquals(phone, SaveMerge.merge(base, phone, base))
    }

    @Test
    fun `the tutorial done on either side is done, and its coins count once`() {
        val coins = TutorialConfig.REWARD_COINS
        val finished = SaveGame(PlayerProfile(coins = 100 + coins, lifetimeCoins = coins, tutorialDone = true, tutorialPaid = true))
        val account = SaveGame(PlayerProfile(coins = 700, lifetimeCoins = 900, tutorialDone = true, tutorialPaid = true))

        val both = SaveMerge.merge(fresh, finished, account).profile
        assertEquals("paid as a guest and in the account", 700, both.coins)
        assertEquals(900, both.lifetimeCoins)

        val first = SaveMerge.merge(fresh, finished, save(coins = 700, earned = 900)).profile
        assertEquals("paid as a guest only", 700 + coins, first.coins)
        assertEquals(true, first.tutorialDone && first.tutorialPaid)

        val later = account.copy(profile = account.profile.copy(coins = 650))
        assertEquals("paid long ago", 650, SaveMerge.merge(account, account, later).profile.coins)
    }

    @Test
    fun `today's missions add up, an older day's are dropped`() {
        val today = 20_000L
        val base = save(missions = MissionTally(day = today, matches = 1, collected = setOf("win1")))
        val phone = save(missions = MissionTally(day = today, matches = 3, held = 22f, collected = setOf("win1", "play3")))
        val account = save(missions = MissionTally(day = today, matches = 2, held = 31f, collected = setOf("win1")))

        val merged = SaveMerge.merge(base, phone, account).profile.missions

        assertEquals(today, merged.day)
        assertEquals(4, merged.matches)
        assertEquals(31f, merged.held)
        assertEquals(setOf("win1", "play3"), merged.collected)

        val yesterday = save(missions = MissionTally(day = today - 1, matches = 9))
        assertEquals(MissionTally(day = today, matches = 2, held = 31f, collected = setOf("win1")), SaveMerge.merge(fresh, yesterday, account).profile.missions)
    }

    @Test
    fun `the later daily gift wins, with its streak`() {
        val merged = SaveMerge.merge(fresh, save(dailyDay = 100, streak = 4), save(dailyDay = 101, streak = 2))
        assertEquals(101L, merged.profile.lastDailyClaim)
        assertEquals(2, merged.profile.dailyStreak)
    }

    @Test
    fun `the look changed on this phone wins, else the account's`() {
        val owned = setOf("theme.candy", "character.bear")
        val base = save(owned = owned, look = PlayerLook("paper", "dot", "Alex"))
        val phone = save(owned = owned, look = PlayerLook("paper", "bear", "Alex"))
        val account = save(owned = owned, look = PlayerLook("candy", "dot", "Sam"))

        assertEquals(PlayerLook("candy", "bear", "Sam"), SaveMerge.merge(base, phone, account).look)
    }

    @Test
    fun `a theme or character not owned falls back to the free default`() {
        val account = save(look = PlayerLook("neon", "ufo", "Alex"))
        val defaults = PlayerLook()
        assertEquals(PlayerLook(defaults.themeId, defaults.characterId, "Alex"), SaveMerge.merge(fresh, fresh, account).look)
    }

    @Test
    fun `the map follows the same rules - this phone's change wins, and it must be owned`() {
        val owned = setOf("map.desert", "map.meadow")
        val base = save(owned = owned, look = PlayerLook(mapId = "classic"))
        val phone = save(owned = owned, look = PlayerLook(mapId = "desert"))
        val account = save(owned = owned, look = PlayerLook(mapId = "meadow"))
        assertEquals("desert", SaveMerge.merge(base, phone, account).look.mapId)
        assertEquals("meadow", SaveMerge.merge(base, base, account).look.mapId)

        val notOwned = save(look = PlayerLook(mapId = "anime"))
        assertEquals(PlayerLook().mapId, SaveMerge.merge(fresh, fresh, notOwned).look.mapId)
    }
}

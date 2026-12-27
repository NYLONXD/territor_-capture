package com.genoma.territoryconqueror.cloud

import com.genoma.territoryconqueror.data.MissionTally
import com.genoma.territoryconqueror.data.PlayerLook
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.data.UnlockMissions
import com.genoma.territoryconqueror.data.UnlockProgress
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.tutorial.TutorialConfig
import kotlin.math.max

/**
 * Everything the cloud save keeps for a player: their progress ([profile]: coins, items, daily
 * gift, missions; [stats]: the solo record) and who they are in the game ([look]). Phone settings
 * such as sound or difficulty are not part of it.
 */
data class SaveGame(
    val profile: PlayerProfile = PlayerProfile(),
    val stats: PlayerStats = PlayerStats(),
    val look: PlayerLook = PlayerLook(),
) {
    companion object {
        /** A new player, as a fresh install starts. */
        val FRESH = SaveGame()
    }
}

/**
 * Combines two copies of one player's save that changed apart, this phone's ([local]) and the
 * account's ([cloud]), given the copy both started from ([base]). Nothing either side did is lost:
 *
 * - counters (coins, coins earned, matches, wins...) get what each side added or spent;
 * - bests take the higher value, and bought items are those bought on either side;
 * - the daily gift and the missions follow the later day;
 * - the tutorial is done if either side did it, and its coins count once;
 * - the theme, character and name are this phone's if it changed them, else the account's.
 *
 * A guest who signs in merges with `base = FRESH`: their progress is added to the account's, and
 * the starter coins count once.
 *
 * Every rule is a pure function, so the same merge also folds the result back into a phone whose
 * save changed during the sync (see CloudSave).
 */
object SaveMerge {

    fun merge(base: SaveGame, local: SaveGame, cloud: SaveGame): SaveGame {
        val profile = profile(base.profile, local.profile, cloud.profile)
        return SaveGame(
            profile = profile,
            stats = stats(base.stats, local.stats, cloud.stats),
            look = look(base.look, local.look, cloud.look, profile),
        )
    }

    fun profile(base: PlayerProfile, local: PlayerProfile, cloud: PlayerProfile): PlayerProfile {
        // The later daily gift wins, with the streak it reached.
        val (lastDailyClaim, dailyStreak) = when {
            local.lastDailyClaim > cloud.lastDailyClaim -> local.lastDailyClaim to local.dailyStreak
            cloud.lastDailyClaim > local.lastDailyClaim -> cloud.lastDailyClaim to cloud.dailyStreak
            else -> local.lastDailyClaim to max(local.dailyStreak, cloud.dailyStreak)
        }
        // Finished the tutorial as a guest here and in the account as well: one reward is enough.
        val paidTwice = if (local.tutorialPaid && cloud.tutorialPaid && !base.tutorialPaid) TutorialConfig.REWARD_COINS else 0
        return PlayerProfile(
            coins = balance(base.coins + paidTwice, local.coins, cloud.coins),
            lifetimeCoins = added(base.lifetimeCoins + paidTwice, local.lifetimeCoins, cloud.lifetimeCoins),
            ownedItemIds = local.ownedItemIds + cloud.ownedItemIds,
            lastDailyClaim = lastDailyClaim,
            dailyStreak = dailyStreak,
            missions = missions(base.missions, local.missions, cloud.missions),
            unlocks = UnlockProgress(
                career = sum(base.unlocks.career, local.unlocks.career, cloud.unlocks.career),
                finished = local.unlocks.finished + cloud.unlocks.finished,
                seen = local.unlocks.seen + cloud.unlocks.seen,
            ),
            chestOpenedAt = max(local.chestOpenedAt, cloud.chestOpenedAt),
            tutorialDone = local.tutorialDone || cloud.tutorialDone,
            tutorialPaid = local.tutorialPaid || cloud.tutorialPaid,
        ) // a mission that only the sum completes is settled when the phone saves it (ProfileRepository.change)
    }

    fun stats(base: PlayerStats, local: PlayerStats, cloud: PlayerStats) = PlayerStats(
        gamesPlayed = added(base.gamesPlayed, local.gamesPlayed, cloud.gamesPlayed),
        victories = added(base.victories, local.victories, cloud.victories),
        totalEliminations = added(base.totalEliminations, local.totalEliminations, cloud.totalEliminations),
        totalCapturedCells = maxOf(local.totalCapturedCells + cloud.totalCapturedCells - base.totalCapturedCells, local.totalCapturedCells, cloud.totalCapturedCells),
        bestPercent = max(local.bestPercent, cloud.bestPercent),
    )

    /** The theme, character and map must be owned in [profile]; one that isn't falls back to the free default. */
    fun look(base: PlayerLook, local: PlayerLook, cloud: PlayerLook, profile: PlayerProfile): PlayerLook {
        val defaults = PlayerLook()
        val themeId = if (local.themeId != base.themeId) local.themeId else cloud.themeId
        val characterId = if (local.characterId != base.characterId) local.characterId else cloud.characterId
        val mapId = if (local.mapId != base.mapId) local.mapId else cloud.mapId
        return PlayerLook(
            themeId = themeId.takeIf { id -> StoreCatalog.forTheme(id)?.let(profile::owns) == true } ?: defaults.themeId,
            characterId = characterId.takeIf { id -> StoreCatalog.forCharacter(id)?.let(profile::owns) == true } ?: defaults.characterId,
            playerName = if (local.playerName != base.playerName) local.playerName else cloud.playerName,
            mapId = mapId.takeIf { id -> StoreCatalog.forMap(id)?.let(profile::owns) == true } ?: defaults.mapId,
        )
    }

    private fun missions(base: MissionTally, local: MissionTally, cloud: MissionTally): MissionTally {
        // Only the latest day counts; a tally from an earlier day starts at zero on it.
        val day = max(local.day, cloud.day)
        val b = base.on(day)
        val l = local.on(day)
        val c = cloud.on(day)
        return sum(b, l, c)
    }

    /** What both sides did, for tallies of the same day (or without one). */
    private fun sum(b: MissionTally, l: MissionTally, c: MissionTally) = MissionTally(
        day = l.day,
        matches = added(b.matches, l.matches, c.matches),
        wins = added(b.wins, l.wins, c.wins),
        takedowns = added(b.takedowns, l.takedowns, c.takedowns),
        captured = maxOf(l.captured + c.captured - b.captured, l.captured, c.captured),
        held = max(l.held, c.held),
        survived = added(b.survived, l.survived, c.survived),
        collected = l.collected + c.collected,
    )

    /** A count that only grows: what both sides added on top of [base]. */
    private fun added(base: Int, local: Int, cloud: Int): Int = maxOf(local + cloud - base, local, cloud)

    /** Coins: what both sides earned minus what both spent. Never below zero. */
    private fun balance(base: Int, local: Int, cloud: Int): Int = (local + cloud - base).coerceAtLeast(0)
}

/**
 * The save as Firestore stores it: plain maps, lists, numbers, strings and yes/no values. Readable in the Firebase
 * console, and tolerant when reading: a missing or malformed field takes its default, so older and
 * newer versions of the app can share one account.
 */
object SaveCodec {
    /** Bump when a field changes meaning. Fields can be added without a bump. */
    const val VERSION = 1

    fun toMap(save: SaveGame): Map<String, Any> {
        val p = save.profile
        val m = p.missions
        val s = save.stats
        val u = p.unlocks
        return mapOf(
            "version" to VERSION,
            "coins" to p.coins,
            "lifetimeCoins" to p.lifetimeCoins,
            "ownedItems" to p.ownedItemIds.sorted(),
            "dailyClaimDay" to p.lastDailyClaim,
            "dailyStreak" to p.dailyStreak,
            "chestOpenedAt" to p.chestOpenedAt,
            "tutorialDone" to p.tutorialDone,
            "tutorialPaid" to p.tutorialPaid,
            "missions" to mapOf(
                "day" to m.day,
                "matches" to m.matches,
                "wins" to m.wins,
                "takedowns" to m.takedowns,
                "captured" to m.captured.toDouble(),
                "held" to m.held.toDouble(),
                "survived" to m.survived,
                "collected" to m.collected.sorted(),
            ),
            "unlocks" to mapOf(
                "matches" to u.career.matches,
                "wins" to u.career.wins,
                "takedowns" to u.career.takedowns,
                "captured" to u.career.captured.toDouble(),
                "held" to u.career.held.toDouble(),
                "survived" to u.career.survived,
                "finished" to u.finished.sorted(),
                "seen" to u.seen.sorted(),
            ),
            "stats" to mapOf(
                "gamesPlayed" to s.gamesPlayed,
                "victories" to s.victories,
                "eliminations" to s.totalEliminations,
                "capturedCells" to s.totalCapturedCells,
                "bestPercent" to s.bestPercent.toDouble(),
            ),
            "look" to mapOf(
                "themeId" to save.look.themeId,
                "characterId" to save.look.characterId,
                "playerName" to save.look.playerName,
                "mapId" to save.look.mapId,
            ),
        )
    }

    fun fromMap(map: Map<*, *>): SaveGame {
        val profileDefaults = PlayerProfile()
        val missions = map["missions"] as? Map<*, *> ?: emptyMap<String, Any>()
        val stats = map["stats"] as? Map<*, *> ?: emptyMap<String, Any>()
        val look = map["look"] as? Map<*, *> ?: emptyMap<String, Any>()
        val lookDefaults = PlayerLook()
        // Saved by a version without unlock missions: its owner had these items for free, and keeps them.
        val unlocks = map["unlocks"] as? Map<*, *>
        val kept = if (unlocks == null) UnlockMissions.ONCE_FREE else emptySet()
        return SaveGame(
            profile = PlayerProfile(
                coins = map.int("coins") ?: profileDefaults.coins,
                lifetimeCoins = map.int("lifetimeCoins") ?: 0,
                ownedItemIds = map.strings("ownedItems") + kept,
                lastDailyClaim = map.long("dailyClaimDay") ?: profileDefaults.lastDailyClaim,
                dailyStreak = map.int("dailyStreak") ?: 0,
                missions = MissionTally(
                    day = missions.long("day") ?: profileDefaults.missions.day,
                    matches = missions.int("matches") ?: 0,
                    wins = missions.int("wins") ?: 0,
                    takedowns = missions.int("takedowns") ?: 0,
                    captured = missions.float("captured") ?: 0f,
                    held = missions.float("held") ?: 0f,
                    survived = missions.int("survived") ?: 0,
                    collected = missions.strings("collected"),
                ),
                chestOpenedAt = map.long("chestOpenedAt") ?: profileDefaults.chestOpenedAt,
                tutorialDone = map["tutorialDone"] == true,
                tutorialPaid = map["tutorialPaid"] == true,
                unlocks = if (unlocks == null) UnlockProgress() else UnlockProgress(
                    career = MissionTally(
                        matches = unlocks.int("matches") ?: 0,
                        wins = unlocks.int("wins") ?: 0,
                        takedowns = unlocks.int("takedowns") ?: 0,
                        captured = unlocks.float("captured") ?: 0f,
                        held = unlocks.float("held") ?: 0f,
                        survived = unlocks.int("survived") ?: 0,
                    ),
                    finished = unlocks.strings("finished"),
                    seen = unlocks.strings("seen"),
                ),
            ),
            stats = PlayerStats(
                gamesPlayed = stats.int("gamesPlayed") ?: 0,
                victories = stats.int("victories") ?: 0,
                totalEliminations = stats.int("eliminations") ?: 0,
                totalCapturedCells = stats.long("capturedCells") ?: 0L,
                bestPercent = stats.float("bestPercent") ?: 0f,
            ),
            look = PlayerLook(
                themeId = look.string("themeId") ?: lookDefaults.themeId,
                characterId = look.string("characterId") ?: lookDefaults.characterId,
                playerName = look.string("playerName") ?: lookDefaults.playerName,
                mapId = look.string("mapId") ?: lookDefaults.mapId,
            ),
        )
    }

    // Firestore hands back whole numbers as Long and decimals as Double; JSON may give Int.
    private fun Map<*, *>.int(key: String): Int? = (this[key] as? Number)?.toInt()
    private fun Map<*, *>.long(key: String): Long? = (this[key] as? Number)?.toLong()
    private fun Map<*, *>.float(key: String): Float? = (this[key] as? Number)?.toFloat()?.takeIf { it.isFinite() }
    private fun Map<*, *>.string(key: String): String? = this[key] as? String
    private fun Map<*, *>.strings(key: String): Set<String> = (this[key] as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
}

package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.store.StoreItem
import com.genoma.territoryconqueror.tutorial.TutorialConfig

/**
 * The player's wallet and collection, saved on this device by [ProfileRepository].
 * The name lives in [GameSettings.playerName] and the match record in [PlayerStats].
 */
data class PlayerProfile(
    /** Coins available to spend. New players start with a few so the store isn't out of reach. */
    val coins: Int = STARTER_COINS,
    /** Every coin ever earned (spending doesn't lower it). Drives the player's level. */
    val lifetimeCoins: Int = 0,
    /** Ids of the store items bought. Free items are owned without being listed here. */
    val ownedItemIds: Set<String> = emptySet(),
    /** The day (since 1970) the last daily gift was collected, or [DailyReward.NEVER]. */
    val lastDailyClaim: Long = DailyReward.NEVER,
    /** Daily gifts collected in a row, up to that day. */
    val dailyStreak: Int = 0,
    /** What was done on the last day played, for the daily missions. */
    val missions: MissionTally = MissionTally(),
    /** The permanent missions that unlock items. */
    val unlocks: UnlockProgress = UnlockProgress(),
    /** When the chest was last opened, in real time ([TrustedClock], never the phone's clock), or [ChestStatus.NEVER]. */
    val chestOpenedAt: Long = ChestStatus.NEVER,
    /** The tutorial was finished or skipped. */
    val tutorialDone: Boolean = false,
    /** The tutorial's coins were paid: never again, however often it is replayed. */
    val tutorialPaid: Boolean = false,
) {
    fun owns(item: StoreItem): Boolean = item.isFree || item.id in ownedItemIds

    val level: LevelProgress get() = Levels.progress(lifetimeCoins)

    /** After earning [amount] coins. */
    fun withReward(amount: Int): PlayerProfile {
        if (amount <= 0) return this
        return copy(coins = coins + amount, lifetimeCoins = lifetimeCoins + amount)
    }

    /** After finishing the tutorial. Unchanged if it was paid before. */
    fun withTutorialReward(): PlayerProfile =
        if (tutorialPaid) this else withReward(TutorialConfig.REWARD_COINS).copy(tutorialPaid = true)

    fun daily(today: Long): DailyStatus = DailyReward.status(lastDailyClaim, dailyStreak, today)

    /** After collecting today's gift. Unchanged if it was collected already. */
    fun claimDaily(today: Long): PlayerProfile {
        val status = daily(today)
        if (!status.claimable) return this
        return withReward(status.coins).copy(lastDailyClaim = today, dailyStreak = status.streak)
    }

    /** After opening the chest at [now] (real time) and finding [reward]. Unchanged if it is still locked. */
    fun openChest(now: Long, reward: ChestReward): PlayerProfile {
        if (ChestStatus.of(chestOpenedAt, now) != ChestStatus.Ready) return this
        val rewarded = when (reward) {
            is ChestReward.Coins -> withReward(reward.amount)
            is ChestReward.Item -> copy(ownedItemIds = ownedItemIds + reward.itemId)
        }
        return rewarded.copy(chestOpenedAt = now)
    }

    /** After a finished match that earned [coins]. */
    fun withMatch(coins: Int, result: MatchResult, playerId: Int, today: Long): PlayerProfile =
        withReward(coins).copy(
            missions = missions.on(today).plus(result, playerId),
            unlocks = unlocks.copy(career = unlocks.career.plus(result, playerId)),
        ).settleUnlocks()

    /** How far [mission] is, up to its target. Full once finished, or if its item is owned anyway. */
    fun progress(mission: UnlockMission): Int =
        if (isDone(mission)) mission.target else unlocks.career.progress(mission.goal, mission.target)

    fun isDone(mission: UnlockMission): Boolean =
        mission.id in unlocks.finished || (mission.itemId != null && mission.itemId in ownedItemIds)

    /** Gives the reward of every unlock mission that has just been completed. */
    fun settleUnlocks(): PlayerProfile = UnlockMissions.all.fold(this) { profile, mission ->
        if (profile.isDone(mission) || profile.progress(mission) < mission.target) return@fold profile
        val rewarded = when (val reward = mission.reward) {
            is UnlockReward.Item -> profile.copy(ownedItemIds = profile.ownedItemIds + reward.itemId)
            is UnlockReward.Coins -> profile.withReward(reward.amount)
        }
        rewarded.copy(unlocks = profile.unlocks.copy(finished = profile.unlocks.finished + mission.id))
    }

    /** Finished missions whose popup the player hasn't closed yet, in order. */
    val unlocksToShow: List<UnlockMission>
        get() = UnlockMissions.all.filter { it.id in unlocks.finished && it.id !in unlocks.seen }

    fun withUnlockSeen(missionId: String): PlayerProfile = copy(unlocks = unlocks.copy(seen = unlocks.seen + missionId))

    /** After collecting the reward of one of today's missions. Unchanged if there is none to collect. */
    fun claimMission(mission: Mission, today: Long): PlayerProfile {
        val tally = missions.on(today)
        if (mission !in Missions.forDay(today) || !tally.canCollect(mission)) return this
        return withReward(mission.reward).copy(missions = tally.copy(collected = tally.collected + mission.id))
    }

    /** Pure function: what buying [item] would do. [ProfileRepository.purchase] saves the result. */
    fun purchase(item: StoreItem): PurchaseResult = when {
        owns(item) -> PurchaseResult.AlreadyOwned
        item.unlock != null -> PurchaseResult.NeedsMission(item.unlock!!)
        coins < item.price -> PurchaseResult.NotEnoughCoins(missing = item.price - coins)
        else -> PurchaseResult.Purchased(copy(coins = coins - item.price, ownedItemIds = ownedItemIds + item.id))
    }

    companion object {
        const val STARTER_COINS = 100
    }
}

sealed interface PurchaseResult {
    data class Purchased(val profile: PlayerProfile) : PurchaseResult
    data object AlreadyOwned : PurchaseResult

    /** Not for sale: a mission unlocks it. */
    data class NeedsMission(val mission: UnlockMission) : PurchaseResult
    data class NotEnoughCoins(val missing: Int) : PurchaseResult
}

/** Where a player stands: their level and how far into it. XP is lifetime coins. */
data class LevelProgress(val level: Int, val xpIntoLevel: Int, val xpForNextLevel: Int) {
    /** 0..1, for a progress bar. */
    val fraction: Float get() = if (xpForNextLevel <= 0) 1f else xpIntoLevel.toFloat() / xpForNextLevel
}

/**
 * Levels get gradually longer: level 2 needs 100 XP, level 3 another 200, level 4 another 300,
 * and so on (level n starts at 50 × n × (n − 1) XP). A typical match earns 30 to 60.
 */
object Levels {
    const val STEP = 100

    /** Total XP at which [level] starts. */
    fun startOf(level: Int): Int = STEP * level * (level - 1) / 2

    fun progress(xp: Int): LevelProgress {
        val total = xp.coerceAtLeast(0)
        var level = 1
        while (startOf(level + 1) <= total) level++
        val start = startOf(level)
        return LevelProgress(level, xpIntoLevel = total - start, xpForNextLevel = startOf(level + 1) - start)
    }
}

package com.genoma.territoryconqueror.data

/** What finishing an [UnlockMission] gives. */
sealed interface UnlockReward {
    /** A character, theme or map, by its store item id ("character.cat", "theme.midnight", "map.meadow"). */
    data class Item(val itemId: String) : UnlockReward
    data class Coins(val amount: Int) : UnlockReward
}

/** A permanent mission: its progress never resets, and it is finished once. */
data class UnlockMission(
    /** Saved once finished: never change an existing id. */
    val id: String,
    val goal: MissionGoal,
    val target: Int,
    val reward: UnlockReward,
) {
    val title: String get() = goal.title(target)
    val itemId: String? get() = (reward as? UnlockReward.Item)?.itemId
}

/**
 * THE LIST OF UNLOCK MISSIONS, easiest first. Add as many as you like, one line each; the missions
 * card, the shop's locks and the unlock popups all follow from it. An item listed here can't be
 * bought: it is locked until its mission is done (give it price 0 in StoreCatalog).
 *
 * Never list every free character, theme or map: a new player needs one of each (Dot, Paper and
 * Classic; UnlockMissionsTest checks it).
 */
object UnlockMissions {
    val all: List<UnlockMission> = listOf(
        UnlockMission("unlock-cat", MissionGoal.WINS, 1, UnlockReward.Item("character.cat")), // Whisker
        UnlockMission("unlock-midnight", MissionGoal.TAKEDOWNS, 5, UnlockReward.Item("theme.midnight")),
        UnlockMission("unlock-meadow", MissionGoal.MATCHES, 10, UnlockReward.Item("map.meadow")),
        UnlockMission("unlock-frog", MissionGoal.WINS, 5, UnlockReward.Item("character.frog")), // Hopper
    )

    /**
     * The items everyone owned for free before unlock missions existed. Players from before keep
     * them. This is history: never add to it.
     */
    val ONCE_FREE: Set<String> = setOf("character.cat", "character.frog", "theme.midnight", "map.meadow")

    /** The mission that unlocks this store item, or null if no mission does. */
    fun forItem(itemId: String): UnlockMission? = all.firstOrNull { it.itemId == itemId }
}

/** How far a player is with the unlock missions. Part of [PlayerProfile]. */
data class UnlockProgress(
    /** Everything done since unlock missions exist, solo and online ([MissionTally.day] and `collected` are unused). */
    val career: MissionTally = MissionTally(),
    /** Ids of finished missions, whose reward was given. */
    val finished: Set<String> = emptySet(),
    /** Ids of finished missions whose popup was seen and closed. */
    val seen: Set<String> = emptySet(),
)

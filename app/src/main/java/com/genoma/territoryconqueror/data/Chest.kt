package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.store.StoreCatalog
import kotlin.random.Random

/** What the home screen's chest gave. */
sealed interface ChestReward {
    data class Coins(val amount: Int) : ChestReward

    /** A character, theme or map, by its store item id. */
    data class Item(val itemId: String) : ChestReward
}

/**
 * WHAT THE CHEST HOLDS, and how often it opens. Change the rewards here and nowhere else.
 *
 * Every entry of [table] has a weight: one with weight 3 comes up three times as often as one with
 * weight 1. An item the player already owns is skipped; if nothing is left, [FALLBACK] is given.
 */
object ChestRewards {
    const val COOLDOWN_MS = 24 * 60 * 60 * 1000L

    class Entry(val weight: Int, val reward: ChestReward)

    // PLACEHOLDER until the real rewards are decided. For example:
    //   Entry(60, ChestReward.Coins(50)), Entry(30, ChestReward.Coins(120)), Entry(2, ChestReward.Item("theme.candy")),
    val table: List<Entry> = listOf(
        Entry(1, ChestReward.Coins(50)),
    )

    val FALLBACK = ChestReward.Coins(50)

    fun pick(profile: PlayerProfile, random: Random = Random, from: List<Entry> = table): ChestReward {
        val open = from.filter { entry ->
            val item = (entry.reward as? ChestReward.Item) ?: return@filter true
            StoreCatalog.byId(item.itemId)?.let { !profile.owns(it) } == true
        }
        if (open.isEmpty()) return FALLBACK
        var left = random.nextInt(open.sumOf { it.weight })
        return open.first { entry -> left -= entry.weight; left < 0 }.reward
    }
}

/** The chest as the home screen shows it. */
sealed interface ChestStatus {
    data object Ready : ChestStatus
    data class Locked(val remainingMs: Long) : ChestStatus

    /** The real time isn't known yet (no answer from the internet since the app started). */
    data object Checking : ChestStatus

    companion object {
        /**
         * @param openedAt when it was last opened, in real time, or [NEVER].
         * @param now the real time from [TrustedClock], or null while unknown. Never the phone's clock.
         */
        fun of(openedAt: Long, now: Long?): ChestStatus {
            if (now == null) return Checking
            val remaining = if (openedAt == NEVER) 0 else openedAt + ChestRewards.COOLDOWN_MS - now
            return if (remaining <= 0) Ready else Locked(remaining)
        }

        const val NEVER = 0L
    }
}

/** 86399000 -> "23:59:59". Rounded up, so it reads 00:00:01 until the moment it is over. */
fun formatCountdown(remainingMs: Long): String {
    val seconds = (remainingMs.coerceAtLeast(0) + 999) / 1000
    return "%02d:%02d:%02d".format(java.util.Locale.ROOT, seconds / 3600, seconds / 60 % 60, seconds % 60)
}

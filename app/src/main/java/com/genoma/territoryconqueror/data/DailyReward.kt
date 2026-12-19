package com.genoma.territoryconqueror.data

/** Today's gift, as the home screen shows it. */
data class DailyStatus(
    /** There is something to collect right now. */
    val claimable: Boolean,
    /** Days collected in a row, counting today's gift (collected or waiting). */
    val streak: Int,
) {
    /** Where today is in the week of gifts, 1..7. */
    val day: Int get() = (streak - 1) % DailyReward.COINS.size + 1

    /** What today's gift is worth. */
    val coins: Int get() = DailyReward.COINS[day - 1]

    /** What tomorrow's gift is worth if the streak goes on. */
    val coinsTomorrow: Int get() = DailyReward.COINS[day % DailyReward.COINS.size]
}

/**
 * A gift for coming back: one a day, worth more every day in a row. After seven days the week starts
 * over; missing a day starts it over too.
 *
 * Days are counted on the phone's own calendar (`LocalDate.toEpochDay()`).
 */
object DailyReward {
    /** Coins for day 1 to day 7. A typical match earns 30 to 60. */
    val COINS = listOf(20, 30, 40, 50, 60, 80, 150)

    /** "Never collected a gift." */
    const val NEVER = -1L

    fun status(lastClaimDay: Long, streak: Int, today: Long): DailyStatus {
        // Already collected "tomorrow" happens after flying west. Any later date means the phone's
        // clock was wrong at some point: don't lock the player out until then.
        val collected = lastClaimDay != NEVER && (lastClaimDay == today || lastClaimDay == today + 1)
        if (collected) return DailyStatus(claimable = false, streak = streak.coerceAtLeast(1))
        val goesOn = lastClaimDay != NEVER && lastClaimDay == today - 1
        return DailyStatus(claimable = true, streak = if (goesOn) streak + 1 else 1)
    }
}

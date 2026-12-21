package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.Perk
import kotlin.math.roundToInt

/** The coins one match earned, line by line, for the game-over card. */
data class CoinReward(val lines: List<Line>) {
    data class Line(val label: String, val coins: Int)

    val total: Int get() = lines.sumOf { it.coins }
}

/**
 * How many coins a finished match is worth. Every match pays something, and more ground,
 * takedowns and wins pay more. Tune the numbers here; CoinRewardsTest shows typical matches.
 */
object CoinRewards {
    const val PLAYED = 5
    /** Per whole percent of the board held at the end. */
    const val PER_PERCENT = 1
    const val PER_TAKEDOWN = 10
    const val VICTORY = 25
    const val DRAW = 10
    const val NEW_BEST = 15

    /**
     * @param playerId the local player.
     * @param isNewBest the match set a new personal best (solo only).
     * @param perk the local player's character perk: a coin bonus adds a line of its own.
     */
    fun forMatch(result: MatchResult, playerId: Int, isNewBest: Boolean, perk: Perk = Perk.NONE): CoinReward {
        val me = result.standings.getOrNull(playerId) ?: return CoinReward(emptyList())
        val lines = buildList {
            add(CoinReward.Line("Played", PLAYED))
            val percent = me.percent.toInt()
            if (percent > 0) add(CoinReward.Line("Territory $percent%", percent * PER_PERCENT))
            if (me.eliminations > 0) {
                val label = if (me.eliminations == 1) "1 takedown" else "${me.eliminations} takedowns"
                add(CoinReward.Line(label, me.eliminations * PER_TAKEDOWN))
            }
            when (result.outcomeFor(playerId)) {
                MatchOutcome.VICTORY -> add(CoinReward.Line("Victory", VICTORY))
                MatchOutcome.DRAW -> add(CoinReward.Line("Draw", DRAW))
                MatchOutcome.DEFEAT -> Unit
            }
            if (isNewBest) add(CoinReward.Line("New best", NEW_BEST))
            if (perk.coinBonus > 0f) {
                val bonus = (sumOf { it.coins } * perk.coinBonus).roundToInt().coerceAtLeast(1)
                add(CoinReward.Line("${perk.name} +${(perk.coinBonus * 100).roundToInt()}%", bonus))
            }
        }
        return CoinReward(lines)
    }
}

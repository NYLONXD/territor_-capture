package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.model.GameEvent

/**
 * What the screen says when you take someone out, or are taken out yourself. The [tick] it happened
 * makes every notice different, so two in a row that read the same are both shown.
 */
sealed interface KnockoutNotice {
    val tick: Int

    data class YouGot(val rivals: List<Rival>, override val tick: Int) : KnockoutNotice

    /** [how] is a short line about what happened, or null when there is nobody to name. */
    data class YouAreOut(val how: String?, override val tick: Int) : KnockoutNotice

    data class Rival(val id: Int, val name: String, val characterId: String)

    companion object {
        /**
         * The notice for one frame's [events], or null when they are not about you. If you both went
         * down together, being out is the news.
         */
        fun from(events: List<GameEvent>, localPlayerId: Int, names: List<String>, characters: List<String>, tick: Int): KnockoutNotice? {
            var got: MutableList<Rival>? = null
            for (event in events) {
                if (event !is GameEvent.PlayerEliminated) continue
                fun nameOf(id: Int) = names.getOrElse(id) { "Player ${id + 1}" }
                if (event.playerId == localPlayerId) {
                    val by = event.byPlayerId
                    return YouAreOut(
                        how = when {
                            by == localPlayerId -> "You ran into your own line"
                            by >= 0 -> "${nameOf(by)} got you"
                            else -> null
                        },
                        tick = tick,
                    )
                }
                if (event.byPlayerId == localPlayerId) {
                    val rivals = got ?: ArrayList<Rival>(2).also { got = it }
                    rivals += Rival(event.playerId, nameOf(event.playerId), characters.getOrElse(event.playerId) { "" })
                }
            }
            return got?.let { YouGot(it, tick) }
        }
    }
}

package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.theme.GameTheme

/**
 * The renderer's colour tables for one [GameTheme], as packed ARGB Ints.
 *
 * Built once when a match starts (never per frame), so drawing only reads ready-made arrays.
 * Colours belong to player ids: in solo play you are always player 0.
 */
class PlayerPalette(val theme: GameTheme) {

    val screen: Int = theme.board.screen
    val boardOutline: Int = theme.board.outline
    val neutralTile: Int = theme.board.neutralTile

    /** Rings around your head and the trail-break flash: visible on this board's tiles. */
    val marker: Int = theme.board.marker

    /** Each player's main colour: head, trail glow, effects. */
    val player = IntArray(PlayerIds.MAX) { theme.players[it].base }

    /** Owned land. */
    val territory = IntArray(PlayerIds.MAX) { theme.players[it].land }

    /** Bright flash used at the peak of a capture animation. */
    val flash = IntArray(PlayerIds.MAX) { ColorMath.lerp(player[it], theme.board.flash, theme.board.flashAmount) }

    /** The cut edge under owned land and heads. */
    val edge = IntArray(PlayerIds.MAX) { theme.players[it].dark }

    /** For text on the page. */
    val ink = IntArray(PlayerIds.MAX) { theme.players[it].ink }

    /** Trail line core. */
    val trailCore = IntArray(PlayerIds.MAX) { theme.players[it].light }

    companion object {
        const val WHITE = 0xFFFFFFFF.toInt()

        /** Names used in solo matches, by player id. */
        val SOLO_NAMES = listOf("You", "Ember", "Saffron")
    }
}

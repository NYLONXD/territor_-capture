package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameTheme

/**
 * The renderer's colour tables for one [GameTheme] on one [GameMap], as packed ARGB Ints.
 *
 * Built once when a match starts (never per frame), so drawing only reads ready-made arrays.
 * Colours belong to player ids: in solo play you are always player 0.
 *
 * The theme gives the players their colours; the map gives the board (on [GameMaps.Classic] the
 * theme gives that too, exactly as before maps existed).
 */
class PlayerPalette(val theme: GameTheme, val map: GameMap = GameMaps.Classic) {

    private val board = map.board ?: theme.board

    val screen: Int = board.screen
    val boardOutline: Int = board.outline
    val neutralTile: Int = board.neutralTile

    /** Rings around your head and the trail-break flash: visible on this board's ground. */
    val marker: Int = board.marker

    /** Each player's main colour: head, trail glow, effects. */
    val player = IntArray(PlayerIds.MAX) { theme.players[it].base }

    /** Owned land: on a map, its ground blended towards the player's colour. */
    val territory = IntArray(PlayerIds.MAX) {
        val ground = map.board?.neutralTile ?: return@IntArray theme.players[it].land
        ColorMath.lerp(ground, player[it], map.landMix)
    }

    /** Bright flash used at the peak of a capture animation. */
    val flash = IntArray(PlayerIds.MAX) { ColorMath.lerp(player[it], board.flash, board.flashAmount) }

    /** The brightest part of a capture: its edge. */
    val shine = IntArray(PlayerIds.MAX) { ColorMath.lerp(flash[it], WHITE, 0.6f) }

    /** The cut edge under owned land and heads. */
    val edge = IntArray(PlayerIds.MAX) { theme.players[it].dark }

    /** For text on the page. */
    val ink = IntArray(PlayerIds.MAX) { theme.players[it].ink }

    /** Trail line core. */
    val trailCore = IntArray(PlayerIds.MAX) { theme.players[it].light }

    /**
     * What goes under every trail. On the classic page, a soft glow in the player's colour; on a map,
     * a dark outline (the map's ink, or the player's dark shade), so the line reads on any ground.
     */
    val trailUnder = IntArray(PlayerIds.MAX) {
        ColorMath.withAlpha(if (map.isClassic) player[it] else map.inkLine ?: edge[it], board.trailGlowAlpha)
    }

    /** True when [trailUnder] is an outline rather than a glow. */
    val trailOutlined: Boolean = !map.isClassic

    /** The cartoon ink line around land (Anime), or 0 for none. */
    val inkLine: Int = map.inkLine ?: 0

    companion object {
        const val WHITE = 0xFFFFFFFF.toInt()

        /** Names used in solo matches, by player id. */
        val SOLO_NAMES = listOf("You", "Ember", "Saffron", "Iris")
    }
}

package com.territoryconqueror.game.render

import com.territoryconqueror.core.model.PlayerIds

/**
 * The game's colour system, shared by the canvas renderer and the Compose UI (as packed ARGB Ints).
 *
 * Dark navy surfaces with three distinct player hues: glacier cyan (you), ember coral and
 * saffron amber. The hues differ in both colour and brightness so they stay distinguishable for
 * most colour-vision deficiencies.
 */
object PlayerPalette {
    const val SCREEN = 0xFF070A12.toInt()
    const val BOARD_PLATE = 0xFF0B101B.toInt()
    const val BOARD_OUTLINE = 0xFF1C2538.toInt()
    const val NEUTRAL_TILE = 0xFF141B29.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()

    val PLAYER = intArrayOf(
        0xFF2EC9F0.toInt(), // You: glacier cyan
        0xFFFF6A5C.toInt(), // Ember: coral
        0xFFFFC145.toInt(), // Saffron: amber
    )

    val NAMES = arrayOf("You", "Ember", "Saffron")

    /** Calm territory fill: the player hue blended into the tile colour. */
    val TERRITORY = IntArray(PlayerIds.COUNT) { ColorMath.lerp(NEUTRAL_TILE, PLAYER[it], 0.52f) }

    /** Bright flash used at the peak of a capture animation. */
    val FLASH = IntArray(PlayerIds.COUNT) { ColorMath.lerp(PLAYER[it], WHITE, 0.55f) }

    /** Trail line core: slightly lifted towards white so it reads as "energy". */
    val TRAIL_CORE = IntArray(PlayerIds.COUNT) { ColorMath.lerp(PLAYER[it], WHITE, 0.22f) }

    fun territoryColor(owner: Int): Int = if (owner < 0) NEUTRAL_TILE else TERRITORY[owner]
}

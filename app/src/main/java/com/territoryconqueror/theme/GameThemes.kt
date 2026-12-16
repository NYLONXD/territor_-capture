package com.territoryconqueror.theme

import com.territoryconqueror.game.render.ColorMath

/**
 * Every theme the game ships, and lookup by id.
 *
 * To add a theme: write a `val` like [Midnight] below, add it to [all], and the picker in Settings
 * shows it automatically.
 */
object GameThemes {

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()

    /**
     * The original look: dark navy surfaces and four glowing player colours (glacier cyan, ember
     * coral, saffron amber, iris violet). These numbers are the exact constants the game used before
     * themes existed, so this theme looks exactly as the game always has.
     */
    val Midnight: GameTheme = run {
        val neutralTile = 0xFF141B29.toInt()
        val bases = intArrayOf(
            0xFF2EC9F0.toInt(), // Glacier: cyan (you, in solo play)
            0xFFFF6A5C.toInt(), // Ember: coral
            0xFFFFC145.toInt(), // Saffron: amber
            0xFFA98BFF.toInt(), // Iris: violet
        )
        GameTheme(
            id = "midnight",
            name = "Midnight",
            isLight = false,
            board = BoardColors(
                screen = 0xFF070A12.toInt(),
                plate = 0xFF0B101B.toInt(),
                outline = 0xFF1C2538.toInt(),
                neutralTile = neutralTile,
                gridLine = 0x0AFFFFFF,
                flash = WHITE,
                flashAmount = 0.55f,
                trailGlowAlpha = 64,
            ),
            players = bases.map { base ->
                PlayerShades(
                    base = base,
                    light = ColorMath.lerp(base, WHITE, 0.22f), // trail core, lifted towards white
                    dark = ColorMath.lerp(base, BLACK, 0.45f),
                    land = ColorMath.lerp(neutralTile, base, 0.52f), // calm fill: hue blended into the tile
                )
            },
            ui = UiColors(
                background = 0xFF070A12.toInt(),
                surface = 0xFF0D121E.toInt(),
                surfaceRaised = 0xFF121827.toInt(),
                stroke = 0x14FFFFFF,
                strokeStrong = 0x26FFFFFF,
                textPrimary = 0xFFEDF2FA.toInt(),
                textSecondary = 0xFF9AA4B8.toInt(),
                textMuted = 0xFF5E6980.toInt(),
                accent = bases[0],
                accentLip = ColorMath.lerp(bases[0], BLACK, 0.45f),
                onAccent = 0xFF041318.toInt(),
                warning = bases[1],
                scrim = 0xCC05070D.toInt(),
            ),
        )
    }

    /** In the order the picker shows them. */
    val all: List<GameTheme> = listOf(Midnight)

    /** Used when nothing has been chosen yet, or the saved id is unknown. */
    const val DEFAULT_ID = "midnight"

    val Default: GameTheme = all.first { it.id == DEFAULT_ID }

    /** The theme with this id, or null if there is none (e.g. a theme removed in an update). */
    fun byIdOrNull(id: String): GameTheme? = all.firstOrNull { it.id == id }

    /** The theme with this id, falling back to [Default]. */
    fun byId(id: String): GameTheme = byIdOrNull(id) ?: Default
}

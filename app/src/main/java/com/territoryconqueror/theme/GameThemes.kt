package com.territoryconqueror.theme

import com.territoryconqueror.game.render.ColorMath

/**
 * Every theme the game ships, and lookup by id.
 *
 * To add a theme: write a `val` like [Paper] below, add it to [all], give it a price in
 * `StoreCatalog`, and the picker and the store show it automatically. GameThemesTest then checks
 * its text contrast and that its four player colours stay distinguishable.
 */
object GameThemes {

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val BLACK = 0xFF000000.toInt()

    /**
     * How a theme derives each player's shades from their base colour. Each "mix" is how far to
     * blend: 0 keeps the first colour, 1 gives the second.
     */
    private class ShadeRecipe(
        /** Owned land = the empty tile blended this far towards the player colour. */
        val landMix: Float,
        /** Trail = the player colour blended this far towards white. */
        val lightMix: Float,
        /** Depth shade = the player colour blended this far towards [darkTo]. */
        val darkTo: Int,
        val darkMix: Float,
        /** Text shade = the player colour blended this far towards [inkTo]. */
        val inkTo: Int,
        val inkMix: Float,
    ) {
        fun shades(base: Int, emptyTile: Int) = PlayerShades(
            base = base,
            light = ColorMath.lerp(base, WHITE, lightMix),
            dark = ColorMath.lerp(base, darkTo, darkMix),
            land = ColorMath.lerp(emptyTile, base, landMix),
            ink = ColorMath.lerp(base, inkTo, inkMix),
        )
    }

    /**
     * NEW DEFAULT. Bright and friendly: cream paper, near-white tiles and four flat, cheerful
     * player colours (sky blue, coral, sunflower, grape) with a deep plum ink for text.
     */
    val Paper: GameTheme = run {
        val ink = 0xFF241F3A.toInt()
        val tile = 0xFFFDFAF3.toInt()
        val recipe = ShadeRecipe(landMix = 0.8f, lightMix = 0.45f, darkTo = 0xFF1E1A33.toInt(), darkMix = 0.4f, inkTo = 0xFF1E1A33.toInt(), inkMix = 0.55f)
        val bases = intArrayOf(
            0xFF36A9F7.toInt(), // sky blue (you)
            0xFFF2545B.toInt(), // coral
            0xFFFFBE2E.toInt(), // sunflower
            0xFF7B4AE6.toInt(), // grape
        )
        GameTheme(
            id = "paper",
            name = "Paper",
            isLight = true,
            board = BoardColors(
                screen = 0xFFF6F0E4.toInt(),
                plate = 0xFFE8DECB.toInt(),
                outline = 0xFFD9CCB2.toInt(),
                neutralTile = tile,
                gridLine = ColorMath.withAlpha(ink, 0x14),
                flash = WHITE,
                flashAmount = 0.5f,
                trailGlowAlpha = 70,
                marker = ink,
            ),
            players = bases.map { recipe.shades(it, tile) },
            ui = UiColors(
                background = 0xFFF6F0E4.toInt(),
                surface = 0xFFFFFDF8.toInt(),
                surfaceRaised = WHITE,
                stroke = ColorMath.withAlpha(ink, 0x1F),
                strokeStrong = ColorMath.withAlpha(ink, 0x40),
                textPrimary = ink,
                textSecondary = 0xFF575170.toInt(),
                textMuted = 0xFF7D7792.toInt(),
                accent = bases[0],
                accentLip = ColorMath.lerp(bases[0], 0xFF1E1A33.toInt(), 0.4f),
                onAccent = 0xFF1B1730.toInt(),
                warning = 0xFFC92A3A.toInt(),
                scrim = ColorMath.withAlpha(0xFF201A30.toInt(), 0x99),
                tint = ink,
                emptyTile = 0xFFE9E1D0.toInt(),
            ),
        )
    }

    /**
     * The original look: dark navy surfaces and four glowing player colours (glacier cyan, ember
     * coral, saffron amber, iris violet). These numbers are the exact constants the game used before
     * themes existed, so this theme looks exactly as the game always has.
     */
    val Midnight: GameTheme = run {
        val tile = 0xFF141B29.toInt()
        // inkMix 0: text uses the player colour itself, as it always did.
        val recipe = ShadeRecipe(landMix = 0.52f, lightMix = 0.22f, darkTo = BLACK, darkMix = 0.45f, inkTo = WHITE, inkMix = 0f)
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
                neutralTile = tile,
                gridLine = 0x0AFFFFFF,
                flash = WHITE,
                flashAmount = 0.55f,
                trailGlowAlpha = 64,
                marker = WHITE,
            ),
            players = bases.map { recipe.shades(it, tile) },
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
                tint = WHITE,
                emptyTile = 0xFF16263A.toInt(),
            ),
        )
    }

    /** Sweet and soft: a pink room around a mint board, with saturated sweets for players. */
    val Candy: GameTheme = run {
        val ink = 0xFF3F1838.toInt()
        val tile = 0xFFF1FCF7.toInt()
        val recipe = ShadeRecipe(landMix = 0.8f, lightMix = 0.45f, darkTo = 0xFF3A1033.toInt(), darkMix = 0.42f, inkTo = 0xFF3A1033.toInt(), inkMix = 0.62f)
        val bases = intArrayOf(
            0xFF2EB8F5.toInt(), // blue raspberry (you)
            0xFFFF4F8B.toInt(), // strawberry
            0xFFFFCC29.toInt(), // lemon drop
            0xFF8A45F0.toInt(), // grape gum
        )
        GameTheme(
            id = "candy",
            name = "Candy",
            isLight = true,
            board = BoardColors(
                screen = 0xFFFFE3EE.toInt(),
                plate = 0xFFC9EEDF.toInt(),
                outline = 0xFFB5E3D1.toInt(),
                neutralTile = tile,
                gridLine = ColorMath.withAlpha(ink, 0x14),
                flash = WHITE,
                flashAmount = 0.5f,
                trailGlowAlpha = 70,
                marker = ink,
            ),
            players = bases.map { recipe.shades(it, tile) },
            ui = UiColors(
                background = 0xFFFFE3EE.toInt(),
                surface = 0xFFFFF3F8.toInt(),
                surfaceRaised = 0xFFFFFAFC.toInt(),
                stroke = ColorMath.withAlpha(ink, 0x1F),
                strokeStrong = ColorMath.withAlpha(ink, 0x40),
                textPrimary = ink,
                textSecondary = 0xFF6E4264.toInt(),
                textMuted = 0xFF936A89.toInt(),
                accent = bases[1], // a strawberry Play button
                accentLip = ColorMath.lerp(bases[1], 0xFF3A1033.toInt(), 0.42f),
                onAccent = 0xFF2A0E26.toInt(),
                warning = 0xFFC2185B.toInt(),
                scrim = ColorMath.withAlpha(ink, 0x99),
                tint = ink,
                emptyTile = 0xFFF7CFDD.toInt(),
            ),
        )
    }

    /** Arcade at night: near-black, electric colours and the strongest trail glow. */
    val Neon: GameTheme = run {
        val tile = 0xFF11111E.toInt()
        val recipe = ShadeRecipe(landMix = 0.42f, lightMix = 0.35f, darkTo = BLACK, darkMix = 0.55f, inkTo = WHITE, inkMix = 0.25f)
        val bases = intArrayOf(
            0xFF00DFFF.toInt(), // electric cyan (you)
            0xFFFF5C93.toInt(), // hot pink-red
            0xFFF7FF3C.toInt(), // laser yellow
            0xFF9D3DFF.toInt(), // ultraviolet
        )
        GameTheme(
            id = "neon",
            name = "Neon",
            isLight = false,
            board = BoardColors(
                screen = 0xFF050509.toInt(),
                plate = 0xFF0A0A13.toInt(),
                outline = 0xFF2B1D52.toInt(),
                neutralTile = tile,
                gridLine = 0x10FFFFFF,
                flash = WHITE,
                flashAmount = 0.6f,
                trailGlowAlpha = 120,
                marker = WHITE,
            ),
            players = bases.map { recipe.shades(it, tile) },
            ui = UiColors(
                background = 0xFF050509.toInt(),
                surface = 0xFF0C0C16.toInt(),
                surfaceRaised = 0xFF13131F.toInt(),
                stroke = 0x14FFFFFF,
                strokeStrong = 0x29FFFFFF,
                textPrimary = 0xFFF3F4FF.toInt(),
                textSecondary = 0xFFA9ABCB.toInt(),
                textMuted = 0xFF6F7294.toInt(),
                accent = bases[0],
                accentLip = ColorMath.lerp(bases[0], BLACK, 0.55f),
                onAccent = 0xFF07060F.toInt(),
                warning = bases[1],
                scrim = 0xCC020205.toInt(),
                tint = WHITE,
                emptyTile = 0xFF161628.toInt(),
            ),
        )
    }

    /** Calm and earthy: moss-green surfaces, a cream glow and muted lake, clay, wheat and heather. */
    val Forest: GameTheme = run {
        val cream = 0xFFEFF0E2.toInt()
        val tile = 0xFF223026.toInt()
        val recipe = ShadeRecipe(landMix = 0.55f, lightMix = 0.3f, darkTo = BLACK, darkMix = 0.5f, inkTo = WHITE, inkMix = 0.32f)
        val bases = intArrayOf(
            0xFF6CB9E0.toInt(), // lake blue (you)
            0xFFEB6F5A.toInt(), // clay
            0xFFE9C65C.toInt(), // wheat
            0xFF8257BD.toInt(), // heather
        )
        GameTheme(
            id = "forest",
            name = "Forest",
            isLight = false,
            board = BoardColors(
                screen = 0xFF141D17.toInt(),
                plate = 0xFF19241C.toInt(),
                outline = 0xFF2E3D31.toInt(),
                neutralTile = tile,
                gridLine = ColorMath.withAlpha(cream, 0x0C),
                flash = 0xFFF6F0D8.toInt(),
                flashAmount = 0.5f,
                trailGlowAlpha = 60,
                marker = cream,
            ),
            players = bases.map { recipe.shades(it, tile) },
            ui = UiColors(
                background = 0xFF141D17.toInt(),
                surface = 0xFF1B261F.toInt(),
                surfaceRaised = tile,
                stroke = ColorMath.withAlpha(cream, 0x14),
                strokeStrong = ColorMath.withAlpha(cream, 0x29),
                textPrimary = cream,
                textSecondary = 0xFFB2B8A2.toInt(),
                textMuted = 0xFF808A74.toInt(),
                accent = bases[2], // a warm wheat Play button
                accentLip = ColorMath.lerp(bases[2], BLACK, 0.5f),
                onAccent = 0xFF10170F.toInt(),
                warning = 0xFFF08A6E.toInt(),
                scrim = 0xCC0B110D.toInt(),
                tint = cream,
                emptyTile = 0xFF26362B.toInt(),
            ),
        )
    }

    /** In the order the picker and the store show them. */
    val all: List<GameTheme> = listOf(Paper, Midnight, Candy, Neon, Forest)

    /** Used when nothing has been chosen yet, or the saved id is unknown. */
    const val DEFAULT_ID = "paper"

    val Default: GameTheme = all.first { it.id == DEFAULT_ID }

    /** The theme with this id, or null if there is none (e.g. a theme removed in an update). */
    fun byIdOrNull(id: String): GameTheme? = all.firstOrNull { it.id == id }

    /** The theme with this id, falling back to [Default]. */
    fun byId(id: String): GameTheme = byIdOrNull(id) ?: Default
}

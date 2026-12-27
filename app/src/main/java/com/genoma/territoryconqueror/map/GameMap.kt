package com.genoma.territoryconqueror.map

import com.genoma.territoryconqueror.theme.BoardColors

/** Which scenery a map is drawn with (see `MapArt`): the ground's texture, its decorations and what lies around the page. */
enum class MapKind { CLASSIC, MEADOW, FOREST, DESERT, CITY, OCEAN, ANIME }

/**
 * Where a match is played: the ground of the round page and what lies around it. A map only
 * changes how the board looks, never how the game plays, so online rivals can each see their own.
 *
 * The theme still colours the players and the menus; the map decides the board. Owned land is the
 * map's ground blended towards each player's colour, so it reads on every map (GameMapsTest).
 */
data class GameMap(
    /** Saved in the settings and the cloud save. Never rename an existing id, or players lose their choice. */
    val id: String,
    /** Shown in the store and the map picker. */
    val name: String,
    val kind: MapKind,
    /**
     * The board on this map, or null on [GameMaps.Classic]: the plain page in the theme's own colours.
     * - `screen`: the land around the page;
     * - `outline`: the page's cut edge (soil, sandstone...);
     * - `neutralTile`: the ground nobody owns;
     * - `trailGlowAlpha`: how dark the line under every trail is (trails get an outline on maps, so they read on any ground);
     * - `marker`: rings around your head, dark on light ground.
     */
    val board: BoardColors? = null,
    /** Owned land = the ground blended this far towards the player's colour. */
    val landMix: Float = 0.85f,
    /** A ring of another ground around the page (the Ocean's beach), or null. */
    val shore: Int? = null,
    /** How wide [shore] is, in board cells. */
    val shoreWidth: Float = 0f,
    /** A cartoon ink line around the page and everyone's land (Anime), or null. */
    val inkLine: Int? = null,
) {
    val isClassic: Boolean get() = board == null
}

/**
 * Every map the game ships, and lookup by id.
 *
 * To add a map: write a `val` below, add it to [all], add its kind's scenery to `MapArt`, and give
 * it a price in `StoreCatalog`. GameMapsTest checks that everyone's land stands out on its ground.
 */
object GameMaps {

    private const val WHITE = 0xFFFFFFFF.toInt()

    /** The round page in the theme's own colours: a sheet of paper with a few pencil doodles. */
    val Classic = GameMap(id = "classic", name = "Classic", kind = MapKind.CLASSIC)

    /** Fresh grass in mowed stripes, daisies and clover, a raised turf with a soil edge. */
    val Meadow = GameMap(
        id = "meadow",
        name = "Meadow",
        kind = MapKind.MEADOW,
        board = BoardColors(
            screen = 0xFF6FA64E.toInt(),
            outline = 0xFF8B6440.toInt(),
            neutralTile = 0xFFA8D87C.toInt(),
            flash = WHITE,
            flashAmount = 0.5f,
            trailGlowAlpha = 150,
            marker = 0xFF1F2E17.toInt(),
        ),
    )

    /** A mossy clearing among the treetops: mushrooms, ferns and fallen leaves. */
    val Forest = GameMap(
        id = "forest",
        name = "Forest",
        kind = MapKind.FOREST,
        board = BoardColors(
            screen = 0xFF22402A.toInt(),
            outline = 0xFF4A3424.toInt(),
            neutralTile = 0xFF6E9A55.toInt(),
            flash = 0xFFFFF6D8.toInt(),
            flashAmount = 0.5f,
            trailGlowAlpha = 160,
            marker = 0xFFFFF8E1.toInt(),
        ),
    )

    /** Warm sand in wind ripples, cacti and sandstone, rolling dunes all around. */
    val Desert = GameMap(
        id = "desert",
        name = "Desert",
        kind = MapKind.DESERT,
        board = BoardColors(
            screen = 0xFFE0B573.toInt(),
            outline = 0xFFB9784A.toInt(),
            neutralTile = 0xFFF3DFAE.toInt(),
            flash = WHITE,
            flashAmount = 0.5f,
            trailGlowAlpha = 140,
            marker = 0xFF4A2E14.toInt(),
        ),
        landMix = 0.88f,
    )

    /** A paved plaza in the middle of town: rooftops and streets all round, with cars driving by. */
    val City = GameMap(
        id = "city",
        name = "City",
        kind = MapKind.CITY,
        board = BoardColors(
            screen = 0xFF5E636B.toInt(),
            outline = 0xFF8C929A.toInt(),
            neutralTile = 0xFFD9D5CD.toInt(),
            flash = 0xFFFFFFFF.toInt(),
            flashAmount = 0.5f,
            trailGlowAlpha = 150,
            marker = 0xFF24272D.toInt(),
        ),
    )

    /** A turquoise lagoon ringed by a beach, in the open sea: starfish, shells and coral below. */
    val Ocean = GameMap(
        id = "ocean",
        name = "Ocean",
        kind = MapKind.OCEAN,
        board = BoardColors(
            screen = 0xFF1C6FA6.toInt(),
            outline = 0xFFC9A66C.toInt(),
            neutralTile = 0xFF5BCDB5.toInt(),
            flash = WHITE,
            flashAmount = 0.55f,
            trailGlowAlpha = 150,
            marker = 0xFF0F3B47.toInt(),
        ),
        landMix = 0.88f,
        shore = 0xFFF2DEAA.toInt(),
        shoreWidth = 3.5f,
    )

    /** Anime style: cherry blossom pink with manga dots and sparkles, ink outlines, a sky of clouds. */
    val Anime = GameMap(
        id = "anime",
        name = "Anime",
        kind = MapKind.ANIME,
        board = BoardColors(
            screen = 0xFFBCD3FF.toInt(),
            outline = 0xFFE58FB0.toInt(),
            neutralTile = 0xFFFFE4EC.toInt(),
            flash = WHITE,
            flashAmount = 0.6f,
            trailGlowAlpha = 210,
            marker = 0xFF2E2346.toInt(),
        ),
        inkLine = 0xFF2E2346.toInt(),
    )

    /** In the order the picker and the store show them. */
    val all: List<GameMap> = listOf(Classic, Meadow, Forest, Desert, City, Ocean, Anime)

    /** Used when nothing has been chosen yet, or the saved id is unknown. */
    const val DEFAULT_ID = "classic"

    val Default: GameMap = Classic

    /** The map with this id, or null if there is none (e.g. a map removed in an update). */
    fun byIdOrNull(id: String): GameMap? = all.firstOrNull { it.id == id }

    /** The map with this id, falling back to [Default]. */
    fun byId(id: String): GameMap = byIdOrNull(id) ?: Default
}

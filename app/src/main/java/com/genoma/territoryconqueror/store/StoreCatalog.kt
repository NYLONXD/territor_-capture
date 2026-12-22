package com.genoma.territoryconqueror.store

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.Perk
import com.genoma.territoryconqueror.data.UnlockMission
import com.genoma.territoryconqueror.data.UnlockMissions
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameThemes

/**
 * What the store sells. A new kind of item (trail effects, avatar frames...) is a new
 * [StoreCategory] plus its items in [StoreCatalog.all]. The store screen shows one section per
 * category that has items.
 */
enum class StoreCategory(val title: String) {
    CHARACTERS("Characters"),
    MAPS("Maps"),
    THEMES("Themes"),
}

/**
 * How special an item is: it sets the price range and the look of its card in the store (Legendary
 * cards are gold). Free items are Common.
 */
enum class Rarity(val title: String) {
    COMMON("Common"),
    RARE("Rare"),
    EPIC("Epic"),
    LEGENDARY("Legendary"),
}

/** One thing a player can own. Paid for with coins earned by playing; no real money. */
data class StoreItem(
    /** Saved in the profile once bought: never change an existing id, or buyers lose the item. */
    val id: String,
    val category: StoreCategory,
    val name: String,
    val description: String,
    /** In coins. 0 means free: owned from the start, or unlocked by a mission ([unlock]). */
    val price: Int,
    /** For [StoreCategory.THEMES]: the theme this item unlocks. */
    val themeId: String? = null,
    /** For [StoreCategory.CHARACTERS]: the character this item unlocks. */
    val characterId: String? = null,
    /** For [StoreCategory.MAPS]: the map this item unlocks. */
    val mapId: String? = null,
    val rarity: Rarity = Rarity.COMMON,
) {
    /** Everyone owns it from the start. */
    val isFree: Boolean get() = price == 0 && unlock == null

    /** The mission that unlocks it, or null if it is free or for sale. */
    val unlock: UnlockMission? get() = UnlockMissions.forItem(id)

    /** What the character does better ([Perk.NONE] for themes, maps and the free characters). */
    val perk: Perk get() = CharacterPerks.of(characterId)
}

object StoreCatalog {

    /**
     * Price (coins), rarity and store blurb. A theme or character missing here can't be sold or
     * chosen. Prices, at roughly 400 to 500 coins a day of play (matches, daily gift, missions):
     * Rare about a day, Epic two or three, Legendary close to a week. Raising a price never takes
     * an item away from anyone who bought it.
     */
    private class Listing(val price: Int, val rarity: Rarity, val description: String)

    private val themeListings = mapOf(
        "paper" to Listing(0, Rarity.COMMON, "Bright and cheerful, on cream paper."),
        "midnight" to Listing(0, Rarity.COMMON, "The original look: glowing colours on dark navy."),
        "candy" to Listing(800, Rarity.RARE, "Sweet pastels: a pink room around a mint board."),
        "forest" to Listing(800, Rarity.RARE, "Moss, clay and wheat. Easy on the eyes."),
        "neon" to Listing(1_500, Rarity.EPIC, "Electric colours on black, with the brightest trails."),
    )

    private val mapListings = mapOf(
        "classic" to Listing(0, Rarity.COMMON, "The plain round page, in your theme's colours."),
        "meadow" to Listing(0, Rarity.COMMON, "Fresh grass, daisies and butterflies, with hedges all round."),
        "forest" to Listing(900, Rarity.RARE, "A mossy clearing among the treetops, with leaves drifting down."),
        "desert" to Listing(900, Rarity.RARE, "Rippled sand, cacti and red rock, with sand blowing in the wind."),
        "city" to Listing(1_200, Rarity.EPIC, "A paved plaza downtown, with cars driving round it."),
        "ocean" to Listing(1_500, Rarity.EPIC, "A shimmering turquoise lagoon with a beach, out in the open sea."),
        "anime" to Listing(2_400, Rarity.LEGENDARY, "Anime style: falling cherry petals, manga dots and ink lines, in the clouds."),
    )

    private val characterListings = mapOf(
        "dot" to Listing(0, Rarity.COMMON, "Round, cheerful, ready to roll."),
        "cat" to Listing(0, Rarity.COMMON, "Curious about every corner of the page."),
        "frog" to Listing(0, Rarity.COMMON, "Always one hop ahead."),
        "bear" to Listing(400, Rarity.RARE, "Big heart, bigger territory."),
        "penguin" to Listing(500, Rarity.RARE, "Glides along the rim like on ice."),
        "ghost" to Listing(600, Rarity.RARE, "Here one moment, gone the next."),
        "robot" to Listing(1_000, Rarity.EPIC, "Calculates the perfect loop. Beep."),
        "octopus" to Listing(1_200, Rarity.EPIC, "Eight arms, one plan."),
        "beetle" to Listing(1_400, Rarity.EPIC, "Six fast legs and a line as wide as a road."),
        "ninja" to Listing(2_200, Rarity.LEGENDARY, "Cuts trails before anyone notices."),
        "rocket" to Listing(2_600, Rarity.LEGENDARY, "Points where you fly, flame included."),
        "ufo" to Listing(3_000, Rarity.LEGENDARY, "Came a long way for this page."),
    )

    fun themeItemId(themeId: String): String = "theme.$themeId"

    fun mapItemId(mapId: String): String = "map.$mapId"

    val themes: List<StoreItem> = GameThemes.all.mapNotNull { theme ->
        val listing = themeListings[theme.id] ?: return@mapNotNull null
        StoreItem(
            id = themeItemId(theme.id),
            category = StoreCategory.THEMES,
            name = theme.name,
            description = listing.description,
            price = listing.price,
            themeId = theme.id,
            rarity = listing.rarity,
        )
    }.sortedBy { it.price } // cheapest first; free ones keep their order

    val characters: List<StoreItem> = GameCharacters.all.mapNotNull { character ->
        val listing = characterListings[character.id] ?: return@mapNotNull null
        StoreItem(
            id = "character.${character.id}",
            category = StoreCategory.CHARACTERS,
            name = character.name,
            description = listing.description,
            price = listing.price,
            characterId = character.id,
            rarity = listing.rarity,
        )
    }.sortedBy { it.price }

    val maps: List<StoreItem> = GameMaps.all.mapNotNull { map ->
        val listing = mapListings[map.id] ?: return@mapNotNull null
        StoreItem(
            id = mapItemId(map.id),
            category = StoreCategory.MAPS,
            name = map.name,
            description = listing.description,
            price = listing.price,
            mapId = map.id,
            rarity = listing.rarity,
        )
    }.sortedBy { it.price }

    /** Everything for sale, in display order. */
    val all: List<StoreItem> = characters + maps + themes

    fun byId(id: String): StoreItem? = all.firstOrNull { it.id == id }

    /** The store item for a theme, or null if the theme is not listed. */
    fun forTheme(themeId: String): StoreItem? = byId(themeItemId(themeId))

    /** The store item for a map, or null if the map is not listed. */
    fun forMap(mapId: String): StoreItem? = byId(mapItemId(mapId))

    /** The store item for a character, or null if the character is not listed. */
    fun forCharacter(characterId: String): StoreItem? = byId("character.$characterId")
}

package com.genoma.territoryconqueror.store

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.theme.GameThemes

/**
 * What the store sells. A new kind of item (trail effects, avatar frames...) is a new
 * [StoreCategory] plus its items in [StoreCatalog.all]. The store screen shows one section per
 * category that has items.
 */
enum class StoreCategory(val title: String) {
    CHARACTERS("Characters"),
    THEMES("Themes"),
}

/** One thing a player can own. Paid for with coins earned by playing; no real money. */
data class StoreItem(
    /** Saved in the profile once bought: never change an existing id, or buyers lose the item. */
    val id: String,
    val category: StoreCategory,
    val name: String,
    val description: String,
    /** In coins. 0 means free: everyone owns it from the start. */
    val price: Int,
    /** For [StoreCategory.THEMES]: the theme this item unlocks. */
    val themeId: String? = null,
    /** For [StoreCategory.CHARACTERS]: the character this item unlocks. */
    val characterId: String? = null,
) {
    val isFree: Boolean get() = price == 0
}

object StoreCatalog {

    /** Price (coins) and store blurb. A theme or character missing here can't be sold or chosen. */
    private class Listing(val price: Int, val description: String)

    private val themeListings = mapOf(
        "paper" to Listing(0, "Bright and cheerful, on cream paper."),
        "midnight" to Listing(0, "The original look: glowing colours on dark navy."),
        "candy" to Listing(400, "Sweet pastels: a pink room around a mint board."),
        "forest" to Listing(400, "Moss, clay and wheat. Easy on the eyes."),
        "neon" to Listing(600, "Electric colours on black, with the brightest trails."),
    )

    private val characterListings = mapOf(
        "dot" to Listing(0, "Round, cheerful, ready to roll."),
        "cat" to Listing(0, "Curious about every corner of the page."),
        "frog" to Listing(0, "Always one hop ahead."),
        "bear" to Listing(100, "Big heart, bigger territory."),
        "penguin" to Listing(150, "Glides along the rim like on ice."),
        "ghost" to Listing(200, "Here one moment, gone the next."),
        "robot" to Listing(250, "Calculates the perfect loop. Beep."),
        "octopus" to Listing(250, "Eight arms, one plan."),
        "beetle" to Listing(300, "Six fast legs. Turns where you steer."),
        "ninja" to Listing(400, "Cuts trails before anyone notices."),
        "rocket" to Listing(500, "Points where you fly, flame included."),
        "ufo" to Listing(600, "Came a long way for this page."),
    )

    fun themeItemId(themeId: String): String = "theme.$themeId"

    val themes: List<StoreItem> = GameThemes.all.mapNotNull { theme ->
        val listing = themeListings[theme.id] ?: return@mapNotNull null
        StoreItem(
            id = themeItemId(theme.id),
            category = StoreCategory.THEMES,
            name = theme.name,
            description = listing.description,
            price = listing.price,
            themeId = theme.id,
        )
    }

    val characters: List<StoreItem> = GameCharacters.all.mapNotNull { character ->
        val listing = characterListings[character.id] ?: return@mapNotNull null
        StoreItem(
            id = "character.${character.id}",
            category = StoreCategory.CHARACTERS,
            name = character.name,
            description = listing.description,
            price = listing.price,
            characterId = character.id,
        )
    }

    /** Everything for sale, in display order. */
    val all: List<StoreItem> = characters + themes

    fun byId(id: String): StoreItem? = all.firstOrNull { it.id == id }

    /** The store item for a theme, or null if the theme is not listed. */
    fun forTheme(themeId: String): StoreItem? = byId(themeItemId(themeId))

    /** The store item for a character, or null if the character is not listed. */
    fun forCharacter(characterId: String): StoreItem? = byId("character.$characterId")
}

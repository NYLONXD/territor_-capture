package com.territoryconqueror.store

import com.territoryconqueror.theme.GameThemes

/**
 * What the store sells. Only themes so far; a new kind of item (trail effects, head shapes,
 * avatar frames...) is a new [StoreCategory] plus its items in [StoreCatalog.all]. The store
 * screen shows one section per category that has items.
 */
enum class StoreCategory(val title: String) {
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
) {
    val isFree: Boolean get() = price == 0
}

object StoreCatalog {

    /** Price (coins) and store blurb of each theme. A theme missing here can't be sold or chosen. */
    private class ThemeListing(val price: Int, val description: String)

    private val themeListings = mapOf(
        "paper" to ThemeListing(0, "Bright and cheerful, on cream paper."),
        "midnight" to ThemeListing(0, "The original look: glowing colours on dark navy."),
        "candy" to ThemeListing(400, "Sweet pastels: a pink room around a mint board."),
        "forest" to ThemeListing(400, "Moss, clay and wheat. Easy on the eyes."),
        "neon" to ThemeListing(600, "Electric colours on black, with the brightest trails."),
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

    /** Everything for sale, in display order. */
    val all: List<StoreItem> = themes

    fun byId(id: String): StoreItem? = all.firstOrNull { it.id == id }

    /** The store item for a theme, or null if the theme is not listed. */
    fun forTheme(themeId: String): StoreItem? = byId(themeItemId(themeId))
}

package com.genoma.territoryconqueror.core.model

/**
 * What a character does a little better than the others. Small on purpose: skill decides a match,
 * a perk only tips it. The free characters have none.
 *
 * The engine applies them (World, CaptureEngine) on the phone in solo and on the server online,
 * both from [CharacterPerks], so a perk works the same everywhere.
 */
data class Perk(
    /** Short name for the store, e.g. "Boost". Empty for no perk. */
    val name: String = "",
    /** One line on what it does, e.g. "Moves 8% faster." */
    val description: String = "",
    /** Multiplies the move speed. */
    val speed: Float = 1f,
    /** Multiplies the turn rate: higher turns tighter. */
    val turnRate: Float = 1f,
    /** Multiplies the width of the land a finished line leaves behind. */
    val lineWidth: Float = 1f,
    /** Extra cells from which this player cuts a rival's trail. */
    val reach: Float = 0f,
    /** Rivals must come this many cells closer to cut this player's trail. */
    val trailGuard: Float = 0f,
    /** Extra cells on the radius of the starting territory. */
    val homeRadius: Int = 0,
    /** Multiplies the speed while gliding along the edge of the page. */
    val rimSpeed: Float = 1f,
    /** Extra share of the coins a match pays (0.15 = +15%). Counted by the app, not the engine. */
    val coinBonus: Float = 0f,
) {
    val isNone: Boolean get() = this == NONE

    companion object {
        val NONE = Perk()
    }
}

/**
 * Every character's perk, by character id (the same ids as the app's character list and the
 * network protocol). An id missing here, a free character for instance, has no perk.
 */
object CharacterPerks {
    private val table: Map<String, Perk> = mapOf(
        // Rare
        "bear" to Perk("Big home", "Starts with a bigger territory.", homeRadius = 3),
        "penguin" to Perk("Ice glide", "15% faster while gliding along the edge of the page.", rimSpeed = 1.15f),
        "ghost" to Perk("Faint trail", "Rivals must come closer to cut its trail.", trailGuard = 0.5f),
        // Epic
        "robot" to Perk("Coin calculator", "Earns 15% more coins from every match.", coinBonus = 0.15f),
        "octopus" to Perk("Long arms", "Cuts rival trails from a little farther away.", reach = 0.6f),
        "beetle" to Perk("Wide line", "Draws a thicker line: every loop claims a wider border.", lineWidth = 1.35f),
        // Legendary
        "ninja" to Perk("Quick turns", "Turns 25% tighter.", turnRate = 1.25f),
        "rocket" to Perk("Boost", "Moves 8% faster.", speed = 1.08f),
        "ufo" to Perk(
            "Mothership",
            "A little faster (4%), turns a little tighter and draws a slightly thicker line.",
            speed = 1.04f,
            turnRate = 1.1f,
            lineWidth = 1.15f,
        ),
    )

    /** The perk of [characterId], or [Perk.NONE]. */
    fun of(characterId: String?): Perk = characterId?.let(table::get) ?: Perk.NONE

    /** The ids that have a perk. */
    val ids: Set<String> get() = table.keys
}

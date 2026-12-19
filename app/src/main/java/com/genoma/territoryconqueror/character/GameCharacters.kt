package com.genoma.territoryconqueror.character

import kotlin.random.Random

/** Who you play as: a picture on the board, in the menus and for your friends online. */
data class GameCharacter(
    /** Saved in the settings and sent to other players; also the name of the SVG file. Never change it. */
    val id: String,
    val name: String,
)

/** Every character, and lookup by id. [CharacterArt] explains how to add one. */
object GameCharacters {

    const val DEFAULT_ID = "dot"

    val all: List<GameCharacter> = listOf(
        GameCharacter("dot", "Dot"),
        GameCharacter("cat", "Whisker"),
        GameCharacter("frog", "Hopper"),
        GameCharacter("bear", "Bruno"),
        GameCharacter("penguin", "Pip"),
        GameCharacter("ghost", "Wisp"),
        GameCharacter("robot", "Bolt"),
        GameCharacter("octopus", "Inky"),
        GameCharacter("beetle", "Scarab"),
        GameCharacter("ninja", "Shade"),
        GameCharacter("rocket", "Comet"),
        GameCharacter("ufo", "Orbit"),
    )

    fun byIdOrNull(id: String): GameCharacter? = all.firstOrNull { it.id == id }

    /** The character with this id, or the default one (an id from a newer version of the app, say). */
    fun byId(id: String): GameCharacter = byIdOrNull(id) ?: all.first { it.id == DEFAULT_ID }

    /** Characters for a solo match: yours first, then a different one for every rival. */
    fun lineup(yours: String, players: Int, seed: Long): List<String> {
        val mine = byId(yours).id
        return listOf(mine) + all.map { it.id }.filter { it != mine }.shuffled(Random(seed)).take(players - 1)
    }
}

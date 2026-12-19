package com.genoma.territoryconqueror.character

import android.content.res.AssetManager
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.concurrent.ConcurrentHashMap

/** Loads characters from `assets/characters`, each file once. Safe to use from any thread. */
class CharacterLibrary(private val assets: AssetManager) {

    private val art = ConcurrentHashMap<String, CharacterArt>()

    /** A new sprite of the character with this id (the default one if there is no such character). */
    fun sprite(id: String): CharacterSprite {
        val known = GameCharacters.byId(id).id
        return CharacterSprite(art.getOrPut(known) { assets.open("characters/$known.svg").use(CharacterArt::parse) })
    }
}

/** The app's [CharacterLibrary], provided at the app root. */
val LocalCharacters = staticCompositionLocalOf<CharacterLibrary> { error("No CharacterLibrary provided") }

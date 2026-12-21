package com.genoma.territoryconqueror.game

import android.graphics.Canvas
import com.genoma.territoryconqueror.character.CharacterLibrary
import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.engine.MatchFactory
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.game.render.GameRenderer
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.theme.GameTheme

/**
 * Four bots playing a real match, as moving scenery behind the menus: the same engine and renderer
 * as the game itself. When a match ends the next one begins.
 *
 * Creating one plays the first seconds of a match, so there is something to see straight away: do
 * it off the main thread. After that, use it from one thread only.
 */
class DemoMatch(characters: CharacterLibrary, density: Float, private val theme: GameTheme, private val map: GameMap) {

    private val renderer = GameRenderer(density, characters)
    private val events = ArrayList<GameEvent>()
    private lateinit var driver: LocalDriver

    init {
        startMatch()
        repeat(WARM_UP_SECONDS * driver.world.config.ticksPerSecond) { driver.world.step() }
    }

    private fun startMatch() {
        val config = GameConfig(
            countdownSeconds = 0,
            matchDurationSeconds = 300,
            playerCount = PlayerIds.MAX,
            humanCount = 0,
            rules = MatchRules.ROOM,
            seed = System.nanoTime(),
        )
        val world = World(config, Array(config.playerCount) { MatchFactory.bot(config, it) })
        val cast = GameCharacters.all.map { it.id }.shuffled().take(config.playerCount)
        driver = LocalDriver(world, names = emptyList(), characters = cast)
        renderer.startMatch(theme, map, cast)
    }

    /** Plays on for [seconds] of real time, a little slower than a real match. */
    fun advance(seconds: Double) {
        driver.advance(seconds * CALM, events)
        events.clear() // nobody listens: menus stay quiet
        val world = driver.world
        if (world.finishedAtTick != Grid.NEVER && world.tick - world.finishedAtTick > PAUSE_TICKS) startMatch()
    }

    fun draw(canvas: Canvas, width: Int, height: Int) {
        renderer.onSurfaceSize(width, height)
        renderer.renderScenery(canvas, driver.world, driver.alpha, driver.now)
    }

    private companion object {
        const val WARM_UP_SECONDS = 14
        const val CALM = 0.7
        const val PAUSE_TICKS = 150
    }
}

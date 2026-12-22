package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapSizeTest {

    @Test
    fun `whole matches play on every page size with every number of players`() {
        for (size in MapSize.entries) for (players in 2..4) {
            val config = GameConfig(
                boardSize = size.cells, playerCount = players, humanCount = 0, rules = MatchRules.ROOM,
                countdownSeconds = 0, matchDurationSeconds = 120, seed = 7L * players,
            )
            val world = World(config, Array(players) { MatchFactory.bot(config, it) })
            val start = List(players) { world.grid.ownedCount(it) }
            assertTrue("$size, $players: everyone starts with the same land", start.max() - start.min() < 30 && start.min() > 300)
            var steps = 0
            while (world.phase != MatchPhase.FINISHED && steps++ < 130 * 60) world.step()
            assertEquals("$size, $players players", MatchPhase.FINISHED, world.phase)
            assertTrue("$size, $players: the bots grew", (0 until players).sumOf { world.grid.ownedCount(it) } > start.sum())
        }
    }
}

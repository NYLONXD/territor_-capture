package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.Grid
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.model.Perk
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.testutil.ScriptedSteering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** Where everyone starts: somewhere else in every match, and never better for one than for another. */
class SpawnLayoutTest {

    private val bear = CharacterPerks.of("bear")

    private fun start(size: MapSize, players: Int, seed: Long, perk: Perk = Perk.NONE): World {
        val config = GameConfig(boardSize = size.cells, playerCount = players, humanCount = players, rules = MatchRules.ROOM, seed = seed)
        return World(config, Array(players) { ScriptedSteering() }, perks = List(players) { perk })
    }

    /** Runs [check] on the start of [SEEDS] matches for every map size and number of players. */
    private fun everyStart(perk: Perk = Perk.NONE, check: (name: String, world: World) -> Unit) {
        for (size in MapSize.entries) for (players in 2..4) for (seed in 1L..SEEDS) {
            check("$size, $players players, seed $seed", start(size, players, seed, perk))
        }
    }

    private fun distance(a: Player, b: Player) = hypot(a.x - b.x, a.y - b.y)

    @Test
    fun `everyone gets a full home, even with the Bear's big one`() {
        assertEquals("the Bear's home", 15, GameConfig().startTerritoryRadius + bear.homeRadius)
        everyStart(bear) { name, world ->
            val grid = world.grid
            for (p in world.players) {
                // Every cell of the disc, whether or not it is on the page and whoever may have it.
                var disc = 0
                for (y in (p.y - 16).toInt()..(p.y + 16).toInt()) for (x in (p.x - 16).toInt()..(p.x + 16).toInt()) {
                    if (hypot(x + 0.5f - p.x, y + 0.5f - p.y) > 15f) continue
                    disc++
                    assertTrue("$name: ($x, $y) is on the page", grid.isInside(x, y))
                    assertEquals("$name: owner of ($x, $y)", p.id, grid.owner[grid.index(x, y)])
                }
                assertEquals("$name: a disc of radius 15", (PI * 15 * 15).toFloat(), disc.toFloat(), 15f)
                assertEquals("$name: and nothing else", disc, grid.ownedCount(p.id))
            }
        }
    }

    @Test
    fun `there is free ground between all homes, even between two Bears`() {
        everyStart(bear) { name, world ->
            val borders = world.players.map { border(world.grid, it.id) }
            for (a in borders.indices) for (b in a + 1 until borders.size) {
                // Cells next to each other are 1 apart, so 20 free cells between two makes 21.
                val apart = closest(borders[a], borders[b], world.grid)
                assertTrue("$name: ${apart - 1} free cells between $a and $b", apart - 1 >= 20f)
            }
        }
    }

    @Test
    fun `everyone is equally far from their nearest rival and from the middle`() {
        everyStart { name, world ->
            val players = world.players
            val center = world.grid.center
            val nearest = players.map { p -> players.filter { it.id != p.id }.minOf { distance(p, it) } }
            val ring = players.map { hypot(it.x - center, it.y - center) }
            assertEquals("$name: nearest rival", nearest.min(), nearest.max(), 0.01f)
            assertEquals("$name: distance from the middle", ring.min(), ring.max(), 0.01f)
            assertTrue("$name: ring at ${ring[0] / center}", ring[0] / center in 0.4999f..0.6601f)
            for (p in players) {
                val toMiddle = Heading.of(center - p.x, center - p.y)
                assertEquals("$name: player ${p.id} faces the middle", 0f, Heading.delta(p.heading, toMiddle), 0.001f)
            }
            if (players.size == 4) {
                assertEquals("$name: 0 and 1 start opposite each other", 2 * ring[0], distance(players[0], players[1]), 0.01f)
            }
        }
    }

    @Test
    fun `the same seed gives the same start`() {
        everyStart { name, world ->
            val size = MapSize.entries.first { it.cells == world.config.boardSize }
            val again = start(size, world.players.size, world.config.seed)
            for ((a, b) in world.players.zip(again.players)) {
                assertEquals("$name: x of ${a.id}", a.x, b.x, 0f)
                assertEquals("$name: y of ${a.id}", a.y, b.y, 0f)
                assertEquals("$name: heading of ${a.id}", a.heading, b.heading, 0f)
            }
            assertTrue("$name: the same land", world.grid.owner.contentEquals(again.grid.owner))
        }
    }

    @Test
    fun `different seeds start all over the map, both ways round, nearer and farther`() {
        for (size in MapSize.entries) for (players in 2..4) {
            val name = "$size, $players players"
            val quarters = IntArray(4)
            var clockwise = 0
            val rings = ArrayList<Float>()
            val spots = HashSet<Pair<Float, Float>>()
            for (seed in 1L..SEEDS) {
                val world = start(size, players, seed)
                val center = world.grid.center
                val me = world.players[0]
                quarters[(if (me.x > center) 1 else 0) + (if (me.y > center) 2 else 0)]++
                rings += hypot(me.x - center, me.y - center) / center
                spots += me.x to me.y
                // The player a third or a quarter of the way round from player 0 (with four, 1 is opposite).
                val next = world.players[if (players == 4) 2 else 1]
                if ((me.x - center) * (next.y - center) - (me.y - center) * (next.x - center) > 0f) clockwise++
            }
            assertTrue("$name: player 0 starts in every quarter: ${quarters.toList()}", quarters.all { it >= SEEDS / 10 })
            assertEquals("$name: no two starts are the same", SEEDS, spots.size)
            assertTrue("$name: near and far rings: ${rings.min()}..${rings.max()}", rings.min() < 0.52f && rings.max() > 0.64f)
            // With two players both ways round are the same.
            if (players > 2) assertTrue("$name: $clockwise of $SEEDS clockwise", clockwise in SEEDS / 4..SEEDS * 3 / 4)
        }
    }

    /** The cells of [id]'s land that touch land that is not theirs. */
    private fun border(grid: Grid, id: Int): IntArray = (0 until grid.cellCount).filter { cell ->
        grid.owner[cell] == id && intArrayOf(cell - 1, cell + 1, cell - grid.size, cell + grid.size).any { grid.owner[it] != id }
    }.toIntArray()

    /** Distance between the two closest cells of [a] and [b]. */
    private fun closest(a: IntArray, b: IntArray, grid: Grid): Float {
        var best = Int.MAX_VALUE
        for (i in a) for (j in b) {
            val dx = abs(grid.xOf(i) - grid.xOf(j))
            val dy = abs(grid.yOf(i) - grid.yOf(j))
            best = minOf(best, dx * dx + dy * dy)
        }
        return sqrt(best.toFloat())
    }

    private companion object {
        const val SEEDS = 200
    }
}

package com.territoryconqueror.game

import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.game.render.PlayerPalette

/** One row of the live scoreboard. */
data class PlayerHud(
    val id: Int,
    val name: String,
    val color: Int,
    val percent: Float,
    val cells: Int,
    val alive: Boolean,
    val isHuman: Boolean,
)

/** Immutable snapshot of what the HUD shows. Built on the game thread about 10 times a second. */
data class HudState(
    val phase: MatchPhase = MatchPhase.COUNTDOWN,
    /** Seconds left in the countdown (3, 2, 1), or 0 once the match has started. */
    val countdown: Int = 0,
    /** True for a moment right after the countdown ends, so the HUD can flash "GO". */
    val showGo: Boolean = false,
    val secondsRemaining: Int = 0,
    val players: List<PlayerHud> = emptyList(),
    /** Cells the human has gained this match. */
    val capturedCells: Int = 0,
) {
    val human: PlayerHud? get() = players.firstOrNull { it.isHuman }

    companion object {
        fun from(world: World): HudState {
            val tps = world.config.ticksPerSecond
            val players = world.players.map { p ->
                val cells = world.grid.ownedCount(p.id)
                PlayerHud(
                    id = p.id,
                    name = PlayerPalette.NAMES[p.id],
                    color = PlayerPalette.PLAYER[p.id],
                    percent = cells * 100f / world.grid.cellCount,
                    cells = cells,
                    alive = p.alive,
                    isHuman = p.isHuman,
                )
            }
            return HudState(
                phase = world.phase,
                countdown = if (world.phase == MatchPhase.COUNTDOWN) (world.countdownTicksLeft + tps - 1) / tps else 0,
                showGo = world.phase == MatchPhase.PLAYING && world.playingTicks < tps * 3 / 4,
                secondsRemaining = (world.remainingTicks + tps - 1) / tps,
                players = players,
                capturedCells = world.players[0].capturedCells,
            )
        }
    }
}

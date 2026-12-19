package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.theme.GameTheme

/** One row of the live scoreboard. */
data class PlayerHud(
    val id: Int,
    val name: String,
    val characterId: String,
    val color: Int,
    val percent: Float,
    val alive: Boolean,
    /** The player this phone controls. */
    val isLocal: Boolean,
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
    /** How much the local player has captured this match, in percent of the page. */
    val capturedPercent: Float = 0f,
    /** The local player is out but the match goes on (online rooms): they watch until the end. */
    val spectating: Boolean = false,
    /** Name of the rival who eliminated the local player, if any. */
    val eliminatedBy: String? = null,
) {
    val local: PlayerHud? get() = players.firstOrNull { it.isLocal }

    companion object {
        /** [theme] is the one the match is drawn in, so the HUD colours match the board. */
        fun from(driver: WorldDriver, theme: GameTheme): HudState {
            val world = driver.world
            val tps = world.config.ticksPerSecond
            val me = world.players.getOrNull(driver.localPlayerId)
            val spectating = me != null && !me.alive && world.phase == MatchPhase.PLAYING
            val players = world.players.map { p ->
                PlayerHud(
                    id = p.id,
                    name = driver.names.getOrElse(p.id) { "Player ${p.id + 1}" },
                    characterId = driver.characters.getOrElse(p.id) { GameCharacters.DEFAULT_ID },
                    color = theme.players[p.id].base,
                    percent = world.grid.ownedPercent(p.id),
                    alive = p.alive,
                    isLocal = p.id == driver.localPlayerId,
                )
            }
            return HudState(
                phase = world.phase,
                countdown = if (world.phase == MatchPhase.COUNTDOWN) (world.countdownTicksLeft + tps - 1) / tps else 0,
                showGo = world.phase == MatchPhase.PLAYING && world.playingTicks < tps * 3 / 4,
                secondsRemaining = (world.remainingTicks + tps - 1) / tps,
                players = players,
                capturedPercent = world.grid.percentOf(me?.capturedCells ?: 0),
                spectating = spectating,
                eliminatedBy = me?.eliminatedBy
                    ?.takeIf { me.alive.not() && it != me.id && it in world.players.indices }
                    ?.let { driver.names.getOrNull(it) },
            )
        }
    }
}

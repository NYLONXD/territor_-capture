package com.territoryconqueror.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.territoryconqueror.core.model.EndReason
import com.territoryconqueror.core.model.MatchOutcome
import com.territoryconqueror.core.model.MatchResult
import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.core.model.PlayerStanding
import com.territoryconqueror.game.render.PlayerPalette
import com.territoryconqueror.ui.components.Glyph
import com.territoryconqueror.ui.components.Panel
import com.territoryconqueror.ui.components.PrimaryButton
import com.territoryconqueror.ui.components.SecondaryButton
import com.territoryconqueror.ui.components.SectionLabel
import com.territoryconqueror.ui.components.StatTile
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

@Composable
fun GameOverOverlay(
    state: GameOverlay.GameOver,
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit,
) {
    val result = state.result
    val (title, accent) = when (result.outcome) {
        MatchOutcome.VICTORY -> "Victory" to TcColors.Human
        MatchOutcome.DEFEAT -> "Defeat" to TcColors.Ember
        MatchOutcome.DRAW -> "Draw" to TcColors.Saffron
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(TcColors.Scrim)
            .blockTouches(),
        contentAlignment = Alignment.Center,
    ) {
        Panel(
            Modifier
                .widthIn(max = 720.dp)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            padding = 28.dp,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column(Modifier.weight(1f)) {
                    SectionLabel("Match over")
                    Text(title, style = TcType.Hero, color = accent)
                    Spacer(Modifier.height(6.dp))
                    Text(subtitleFor(result), style = TcType.Body, color = TcColors.TextSecondary)
                    Spacer(Modifier.height(24.dp))
                    PrimaryButton("Play again", onPlayAgain, Modifier.fillMaxWidth(), color = accent, glyph = Glyph.RESTART)
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton("Main menu", onMainMenu, Modifier.fillMaxWidth(), glyph = Glyph.HOME)
                }
                Column(Modifier.weight(1.15f)) {
                    SectionLabel("Final territory")
                    Spacer(Modifier.height(12.dp))
                    val ranked = result.standings.sortedByDescending { it.cells }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ranked.forEachIndexed { rank, standing -> StandingRow(rank + 1, standing) }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(result.human.capturedCells.toString(), "Captured", Modifier.weight(1f))
                        StatTile(result.human.eliminations.toString(), "Takedowns", Modifier.weight(1f))
                        StatTile(
                            formatPercent(state.stats.bestPercent),
                            if (state.isNewBest) "New best!" else "Best",
                            Modifier.weight(1f),
                            accent = if (state.isNewBest) TcColors.Saffron else TcColors.TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandingRow(rank: Int, standing: PlayerStanding) {
    val color = Color(PlayerPalette.PLAYER[standing.playerId])
    val isHuman = standing.playerId == PlayerIds.HUMAN
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isHuman) color.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.03f))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .alpha(if (standing.alive) 1f else 0.6f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", style = TcType.Number, color = TcColors.TextMuted, modifier = Modifier.width(20.dp))
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Text(PlayerPalette.NAMES[standing.playerId], style = TcType.BodyStrong, color = TcColors.TextPrimary, modifier = Modifier.weight(1f))
        if (!standing.alive) {
            Text("OUT  ", style = TcType.Label, color = TcColors.TextMuted)
        }
        Text(formatPercent(standing.percent), style = TcType.Number, color = TcColors.TextPrimary)
    }
}

private fun subtitleFor(result: MatchResult): String = when (result.reason) {
    EndReason.ALL_OPPONENTS_ELIMINATED -> "Both rivals eliminated. The board is yours."
    EndReason.HUMAN_ELIMINATED -> {
        val by = result.human.eliminatedBy
        when {
            by == PlayerIds.HUMAN -> "You ran into your own trail."
            by >= 0 -> "${PlayerPalette.NAMES[by]} caught you away from home."
            else -> "You were eliminated."
        }
    }

    EndReason.TIME_UP -> when (result.outcome) {
        MatchOutcome.VICTORY -> "Time's up. You held the most ground."
        MatchOutcome.DEFEAT -> "Time's up. A rival held more ground."
        MatchOutcome.DRAW -> "Time's up. Dead even at the top."
    }
}

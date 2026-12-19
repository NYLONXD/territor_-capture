package com.genoma.territoryconqueror.ui.game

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.PlayerStanding
import com.genoma.territoryconqueror.data.CoinReward
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.blockTouches
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.StatTile
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * End of a match. Solo: play again or go home, with lifetime best. Online: back to the room (the
 * host starts the next match) or leave, with your place in the room.
 */
@Composable
fun GameOverOverlay(
    state: GameOverlay.GameOver,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
) {
    val result = state.result
    val me = state.localPlayerId
    // The outcome borrows a player colour: blue for a win, red for a loss, yellow for a draw.
    val (title, colorId) = when (result.outcomeFor(me)) {
        MatchOutcome.VICTORY -> "Victory" to 0
        MatchOutcome.DEFEAT -> "Defeat" to 1
        MatchOutcome.DRAW -> "Draw" to 2
    }
    val accent = TcColors.player(colorId) // fills (the main button)
    val accentInk = TcColors.playerInk(colorId) // text, readable on light themes too
    val ranked = result.ranked()
    val mine = result.standing(me)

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
                    Text(title, style = TcType.Hero, color = accentInk)
                    Spacer(Modifier.height(6.dp))
                    Text(subtitleFor(result, me, state.names), style = TcType.Body, color = TcColors.TextSecondary)
                    Spacer(Modifier.height(18.dp))
                    RewardLine(state.reward)
                    for (mission in state.completedMissions) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphIcon(Glyph.CHECK, TcColors.playerInk(0), size = 16.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Mission done: ${mission.title}. Collect ${mission.reward} coins on the home screen.", style = TcType.Small, color = TcColors.TextPrimary)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    if (state.online) {
                        PrimaryButton("Back to room", onPrimary, Modifier.fillMaxWidth(), color = accent, glyph = Glyph.PLAY)
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton("Leave room", onSecondary, Modifier.fillMaxWidth(), glyph = Glyph.HOME)
                    } else {
                        PrimaryButton("Play again", onPrimary, Modifier.fillMaxWidth(), color = accent, glyph = Glyph.RESTART)
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton("Main menu", onSecondary, Modifier.fillMaxWidth(), glyph = Glyph.HOME)
                    }
                }
                Column(Modifier.weight(1.15f)) {
                    SectionLabel("Final territory")
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ranked.forEachIndexed { rank, standing ->
                            StandingRow(rank + 1, standing, state.names, state.characters, isLocal = standing.playerId == me, tagYou = state.online)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(formatPercent(mine.capturedCells * 100f / result.totalCells), "Captured", Modifier.weight(1f))
                        StatTile(mine.eliminations.toString(), "Takedowns", Modifier.weight(1f))
                        val stats = state.stats
                        if (stats != null) {
                            StatTile(
                                formatPercent(stats.bestPercent),
                                if (state.isNewBest) "New best!" else "Best",
                                Modifier.weight(1f),
                                accent = if (state.isNewBest) TcColors.playerInk(2) else TcColors.TextPrimary,
                            )
                        } else {
                            val place = ranked.indexOfFirst { it.playerId == me } + 1
                            StatTile(ordinal(place), "Place", Modifier.weight(1f), accent = if (place == 1) accentInk else TcColors.TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StandingRow(
    rank: Int,
    standing: PlayerStanding,
    names: List<String>,
    characters: List<String>,
    isLocal: Boolean,
    tagYou: Boolean,
) {
    val color = TcColors.player(standing.playerId)
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isLocal) color.copy(alpha = 0.12f) else TcColors.Tint.copy(alpha = 0.03f))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .alpha(if (standing.alive) 1f else 0.6f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", style = TcType.Number, color = TcColors.TextMuted, modifier = Modifier.width(20.dp))
        CharacterImage(characters.getOrElse(standing.playerId) { "" }, Modifier.size(28.dp), standing.playerId)
        Spacer(Modifier.width(10.dp))
        Text(
            nameOf(standing.playerId, names),
            style = TcType.BodyStrong,
            color = TcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLocal && tagYou) Text("YOU  ", style = TcType.Label, color = TcColors.playerInk(standing.playerId))
        if (!standing.alive) Text("OUT  ", style = TcType.Label, color = TcColors.TextMuted)
        Text(formatPercent(standing.percent), style = TcType.Number, color = TcColors.TextPrimary)
    }
}

/** "+45 coins" and where they came from: "Played +5 · Territory 23% +23 · Victory +25". */
@Composable
private fun RewardLine(reward: CoinReward) {
    val breakdown = reward.lines.joinToString("  ·  ") { "${it.label} +${it.coins}" }
    Column(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = "You earned ${reward.total} coins. " + reward.lines.joinToString(", ") { "${it.label}, ${it.coins}" }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoinIcon(size = 24.dp)
            Spacer(Modifier.width(10.dp))
            Text("+${formatCoins(reward.total)} coins", style = TcType.Heading, color = TcColors.TextPrimary)
        }
        if (breakdown.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(breakdown, style = TcType.Small, color = TcColors.TextMuted)
        }
    }
}

private fun nameOf(id: Int, names: List<String>): String = names.getOrElse(id) { "Player ${id + 1}" }

private fun ordinal(n: Int): String = when (n) {
    1 -> "1st"
    2 -> "2nd"
    3 -> "3rd"
    else -> "${n}th"
}

/** How the local player went out, if they did. */
private fun howYouFell(result: MatchResult, me: Int, names: List<String>): String? {
    val mine = result.standing(me)
    if (mine.alive) return null
    val by = mine.eliminatedBy
    return when {
        by == me -> "You ran into your own trail."
        by >= 0 -> "${nameOf(by, names)} caught you away from home."
        else -> "You were eliminated."
    }
}

private fun subtitleFor(result: MatchResult, me: Int, names: List<String>): String {
    val outcome = result.outcomeFor(me)
    val leader = result.winners.firstOrNull()?.let { nameOf(it, names) } ?: "A rival"
    return when (result.reason) {
        EndReason.ALL_OPPONENTS_ELIMINATED -> "Every rival eliminated. The page is yours."
        EndReason.HUMAN_ELIMINATED -> howYouFell(result, me, names) ?: "You were eliminated."

        EndReason.LAST_STANDING -> when (outcome) {
            MatchOutcome.VICTORY -> "Last one standing. The page is yours."
            MatchOutcome.DRAW -> "The last players fell together. A draw."
            MatchOutcome.DEFEAT -> listOfNotNull(howYouFell(result, me, names), "$leader was the last one standing.").joinToString(" ")
        }

        EndReason.ALL_HUMANS_ELIMINATED ->
            listOfNotNull(howYouFell(result, me, names), "No players left: the bots take this one.").joinToString(" ")

        EndReason.TIME_UP -> when (outcome) {
            MatchOutcome.VICTORY -> "Time's up. You held the most ground."
            MatchOutcome.DEFEAT -> howYouFell(result, me, names) ?: "Time's up. $leader held more ground."
            MatchOutcome.DRAW -> "Time's up. Dead even at the top."
        }
    }
}

package com.territoryconqueror.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.territoryconqueror.core.model.Difficulty
import com.territoryconqueror.ui.components.CircleIconButton
import com.territoryconqueror.ui.components.Glyph
import com.territoryconqueror.ui.components.LogoMark
import com.territoryconqueror.ui.components.PrimaryButton
import com.territoryconqueror.ui.components.SecondaryButton
import com.territoryconqueror.ui.components.SectionLabel
import com.territoryconqueror.ui.components.StatTile
import com.territoryconqueror.ui.components.TileBackdrop
import com.territoryconqueror.ui.components.Wordmark
import com.territoryconqueror.auth.Account
import com.territoryconqueror.ui.game.formatPercent
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onPlay: () -> Unit,
    onSettings: () -> Unit,
    onInstructions: () -> Unit,
    onPlayOnline: () -> Unit = {},
    /** The signed-in Google account, or null. */
    account: Account? = null,
    /** Google sign-in is set up in this build (otherwise no account line is shown). */
    signInAvailable: Boolean = false,
    onSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        TileBackdrop(Modifier.fillMaxSize())
        Row(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 48.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(48.dp),
        ) {
            // Brand
            Column(Modifier.weight(1f)) {
                LogoMark(size = 84.dp)
                Spacer(Modifier.height(26.dp))
                Wordmark()
                Spacer(Modifier.height(12.dp))
                Text(
                    "Draw a trail. Close the loop. Own the board.",
                    style = TcType.Body,
                    color = TcColors.TextSecondary,
                )
                if (signInAvailable || account != null) {
                    Spacer(Modifier.height(28.dp))
                    AccountLine(account, onSignIn, onSignOut)
                }
            }

            // Actions + stats
            // Wraps its content (centred by the Row) and scrolls only if a short screen needs it.
            Column(
                Modifier
                    .weight(1f)
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                PrimaryButton("Play", onPlay, Modifier.fillMaxWidth(), glyph = Glyph.PLAY)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Classic Conquest  ·  ${difficultyLabel(settings.difficulty)}  ·  ${settings.matchDurationSeconds / 60} min" +
                        if (settings.captureEnemyTerritory) "  ·  Enemy capture" else "",
                    style = TcType.Small,
                    color = TcColors.TextMuted,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Spacer(Modifier.height(14.dp))
                SecondaryButton("Play online with friends", onPlayOnline, Modifier.fillMaxWidth(), glyph = Glyph.PEOPLE)
                Spacer(Modifier.height(24.dp))
                SectionLabel("Your record")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        if (stats.gamesPlayed == 0) "—" else formatPercent(stats.bestPercent),
                        "Best",
                        Modifier.weight(1f),
                        accent = TcColors.Human,
                    )
                    StatTile(stats.gamesPlayed.toString(), "Played", Modifier.weight(1f))
                    StatTile(stats.victories.toString(), "Wins", Modifier.weight(1f))
                    StatTile(stats.totalEliminations.toString(), "Takedowns", Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecondaryButton("How to play", onInstructions, Modifier.weight(1f), glyph = Glyph.HELP)
                    SecondaryButton("Settings", onSettings, Modifier.weight(1f), glyph = Glyph.SLIDERS)
                }
            }
        }
    }
}

internal fun difficultyLabel(difficulty: Difficulty) = when (difficulty) {
    Difficulty.EASY -> "Easy"
    Difficulty.MEDIUM -> "Medium"
}

/** Shared top bar for secondary screens. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(Glyph.BACK, "Back", onBack, size = 44.dp)
        Spacer(Modifier.width(16.dp))
        Text(title, style = TcType.Title, color = TcColors.TextPrimary)
    }
}

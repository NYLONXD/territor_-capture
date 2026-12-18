package com.territoryconqueror.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.territoryconqueror.core.model.Difficulty
import com.territoryconqueror.data.PlayerProfile
import com.territoryconqueror.ui.components.CircleIconButton
import com.territoryconqueror.ui.components.CoinBadge
import com.territoryconqueror.ui.components.Glyph
import com.territoryconqueror.ui.components.LogoMark
import com.territoryconqueror.ui.components.PlayerAvatar
import com.territoryconqueror.ui.components.formatCoins
import com.territoryconqueror.ui.components.gameClickable
import com.territoryconqueror.ui.components.PrimaryButton
import com.territoryconqueror.ui.components.SecondaryButton
import com.territoryconqueror.ui.components.SectionLabel
import com.territoryconqueror.ui.components.StatTile
import com.territoryconqueror.ui.components.TileBackdrop
import com.territoryconqueror.ui.components.Wordmark
import com.territoryconqueror.auth.Account
import com.territoryconqueror.ui.game.formatPercent
import com.territoryconqueror.ui.profile.displayName
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onPlay: () -> Unit,
    onSettings: () -> Unit,
    onInstructions: () -> Unit,
    onPlayOnline: () -> Unit = {},
    onProfile: () -> Unit = {},
    onStore: () -> Unit = {},
    /** The signed-in Google account, or null (only its first name is used, as a fallback name). */
    account: Account? = null,
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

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
                Spacer(Modifier.height(28.dp))
                ProfileChip(displayName(settings, account), settings.characterId, profile, onProfile)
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
                    "${difficultyLabel(settings.difficulty)}  ·  ${settings.matchDurationSeconds / 60} min" +
                        if (settings.captureEnemyTerritory) "" else "  ·  Peaceful",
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
                        accent = TcColors.playerInk(0),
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
                    SecondaryButton("Store", onStore, Modifier.weight(1f), glyph = Glyph.STORE)
                    CircleIconButton(Glyph.HELP, "How to play", onInstructions)
                    CircleIconButton(Glyph.SLIDERS, "Settings", onSettings)
                }
            }
        }
    }
}

/**
 * Who is playing: avatar, name, level and coins. Opens the profile (name, record, account).
 */
@Composable
private fun ProfileChip(name: String, characterId: String, profile: PlayerProfile, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val level = profile.level.level
    Row(
        Modifier
            .gameClickable(shape, onClick = onClick)
            .background(TcColors.Surface.copy(alpha = 0.85f))
            .border(1.dp, TcColors.Stroke, shape)
            .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
            .clearAndSetSemantics {
                contentDescription = "Profile: $name, level $level, ${formatCoins(profile.coins)} coins"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerAvatar(characterId, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.widthIn(max = 180.dp)) {
            Text(name, style = TcType.BodyStrong, color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Level $level", style = TcType.Small, color = TcColors.TextSecondary)
        }
        Spacer(Modifier.width(16.dp))
        CoinBadge(profile.coins)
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

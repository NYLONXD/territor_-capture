package com.genoma.territoryconqueror.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.MatchMode
import com.genoma.territoryconqueror.ui.components.CheckBadge
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.RaisedButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.components.gameClickable
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * Between "Start" and the match: who to play with, how large the page is, how many bots and how
 * long. "Play" starts a solo match, or goes on to create or join a room with friends.
 */
@Composable
fun MatchSetupScreen(
    viewModel: MatchSetupViewModel,
    onBack: () -> Unit,
    onPlaySolo: () -> Unit,
    onPlayWithFriends: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val solo = settings.matchMode == MatchMode.SOLO
    BackHandler(onBack = onBack)

    // The header and the Play button stay put; the choices scroll beside it on short screens.
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 40.dp, vertical = 14.dp),
    ) {
        ScreenHeader("Match setup", onBack)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(0.85f).fillMaxHeight()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModeCard("Solo with bots", "You against the computer.", Glyph.PLAY, 0, solo) { viewModel.setMode(MatchMode.SOLO) }
                    ModeCard("Play with friends", "Create a room, or join one with a code.", Glyph.PEOPLE, 3, !solo) { viewModel.setMode(MatchMode.FRIENDS) }
                }
                Spacer(Modifier.height(10.dp))
                val play = LocalGameTheme.current.players[2] // the same sunny button as Start on the home screen
                RaisedButton(
                    "Play", Glyph.PLAY, if (solo) onPlaySolo else onPlayWithFriends, Color(play.base), Color(play.dark),
                    Modifier.fillMaxWidth(),
                    height = 68.dp, style = TcType.Title, iconSize = 26.dp,
                )
            }
            Column(Modifier.weight(1.15f).verticalScroll(rememberScrollState())) { Panel(Modifier.fillMaxWidth(), padding = 16.dp) {
                Choice("Map size") {
                    SegmentedControl(MapSize.entries, settings.mapSize, label = ::mapSizeLabel, onSelect = viewModel::setMapSize)
                }
                Spacer(Modifier.height(12.dp))
                Choice(if (solo) "Bots" else "Bots for empty seats") {
                    SegmentedControl(
                        (if (solo) GameSettings.SOLO_BOTS else GameSettings.ROOM_BOTS).toList(),
                        if (solo) settings.soloBots else settings.roomBots,
                        label = ::botsLabel,
                        onSelect = viewModel::setBots,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Choice("Match length") {
                    SegmentedControl(GameSettings.MATCH_DURATIONS, settings.matchDurationSeconds, label = { "${it / 60} min" }, onSelect = viewModel::setMatchDuration)
                }
                if (!solo) {
                    Spacer(Modifier.height(10.dp))
                    Text("These are for a room you create. In a friend's room, the host decides.", style = TcType.Small, color = TcColors.TextMuted)
                }
            } }
        }
    }
}

@Composable
private fun Choice(title: String, control: @Composable () -> Unit) {
    SectionLabel(title)
    Spacer(Modifier.height(6.dp))
    control()
}

/** One way to play, chosen like a radio button. */
@Composable
private fun ModeCard(title: String, text: String, glyph: Glyph, playerColor: Int, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val color = TcColors.player(playerColor)
    Row(
        Modifier
            .fillMaxWidth()
            .gameClickable(shape, role = Role.RadioButton, selected = selected, onClick = onSelect)
            .background(if (selected) color.copy(alpha = 0.16f) else TcColors.SurfaceRaised)
            .border(if (selected) 2.dp else 1.dp, if (selected) color else TcColors.Stroke, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, TcColors.contentOn(color), size = 22.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = TcType.Heading, color = TcColors.TextPrimary)
            Text(text, style = TcType.Small, color = TcColors.TextSecondary)
        }
        if (selected) CheckBadge() // the choice isn't shown by colour alone
    }
}

internal fun mapSizeLabel(size: MapSize): String = when (size) {
    MapSize.SMALL -> "Small"
    MapSize.MEDIUM -> "Medium"
    MapSize.LARGE -> "Large"
}

internal fun botsLabel(count: Int): String = if (count == 0) "None" else "$count"

/** "Large map · up to 2 bots · 3 min". */
internal fun roomSummary(settings: RoomSettings): String {
    val bots = when (settings.bots) {
        0 -> "no bots"
        1 -> "up to 1 bot"
        else -> "up to ${settings.bots} bots"
    }
    return "${mapSizeLabel(settings.mapSize)} map  ·  $bots  ·  ${settings.matchDurationSeconds / 60} min"
}

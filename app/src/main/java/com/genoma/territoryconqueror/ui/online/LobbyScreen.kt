package com.genoma.territoryconqueror.ui.online

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.net.Member
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.net.RoomInfo
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.online.OnlineRepository
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.components.SettingSwitchRow
import com.genoma.territoryconqueror.ui.home.difficultyLabel
import com.genoma.territoryconqueror.ui.setup.botsLabel
import com.genoma.territoryconqueror.ui.setup.mapSizeLabel
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * A room's lobby: the code to share, who is in, the host's match settings and the Start button.
 * When the host starts, the app switches to the game screen by itself.
 */
@Composable
fun LobbyScreen(viewModel: OnlineViewModel, onLeave: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val room = state.room ?: return // not in a room: the app navigates away

    BackHandler(onBack = onLeave)

    // Server notices ("Only the host can do that", ...) fade after a moment.
    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            delay(NOTICE_MS)
            viewModel.dismissNotice()
        }
    }

    val context = LocalContext.current
    val customServer = settings.serverUrl.isNotBlank() &&
        viewModel.resolvedServer(settings.serverUrl) != viewModel.resolvedServer("")
    fun share() {
        val text = buildString {
            append("Join my Scribblands room: ${room.code}")
            if (customServer) append("\nServer: ${viewModel.resolvedServer(settings.serverUrl)}")
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(send, "Invite friends"))
        } catch (_: ActivityNotFoundException) {
            // No app can share text: the code is on screen anyway.
        }
    }

    // The header and the Start button never scroll away; on short landscape screens the two
    // panels scroll inside the space that is left.
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 40.dp, vertical = 16.dp),
    ) {
        // Header: leave, the code, share.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Glyph.BACK, "Leave room", onLeave, size = 44.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                SectionLabel("Room code")
                Text(room.code, style = TcType.Number.copy(fontSize = 40.sp, letterSpacing = 6.sp), color = TcColors.TextPrimary)
            }
            Spacer(Modifier.width(20.dp))
            SecondaryButton("Invite", ::share)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                val reconnecting = state.status == OnlineRepository.Status.RECONNECTING
                SectionLabel(if (reconnecting) "Reconnecting…" else "Connected", color = if (reconnecting) TcColors.playerInk(2) else TcColors.TextMuted)
                state.pingMs?.let { Text("$it ms", style = TcType.Number, color = pingColor(it)) }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Panel(Modifier.fillMaxWidth().weight(1f, fill = false), padding = 20.dp) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        SectionLabel("Players  ${room.members.size}/${RoomInfo.SEATS}")
                        Spacer(Modifier.height(12.dp))
                        val lineup = predictLineup(room)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (seat in 0 until RoomInfo.SEATS) {
                                SeatRow(seat, room, lineup, isMe = seat == state.mySeat)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                StartArea(room, state, viewModel::startMatch)
                state.notice?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = TcType.BodyStrong, color = TcColors.Warning, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Panel(Modifier.weight(1f), padding = 20.dp) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SectionLabel(if (state.isHost) "Match settings" else "Match settings · set by the host")
                    Spacer(Modifier.height(6.dp))
                    if (state.isHost) {
                        HostSettings(room.settings, viewModel::updateRoomSettings)
                    } else {
                        SettingsSummary(room.settings)
                    }
                }
            }
        }
    }
}

/** Player ids the server will hand out if the match starts now: humans by seat, then bots. */
private class Lineup(val humanIds: Map<Int, Int>, val botIdsForEmptySeats: Map<Int, Int>, val playerCount: Int)

private fun predictLineup(room: RoomInfo): Lineup {
    val connected = room.members.filter { it.connected }.sortedBy { it.seat }
    val humanIds = connected.withIndex().associate { (id, m) -> m.seat to id }
    val playerCount = room.settings.playerCount(connected.size)
    val emptySeats = (0 until RoomInfo.SEATS).filter { seat -> room.members.none { it.seat == seat } }
    val botIds = emptySeats.zip(connected.size until playerCount).toMap()
    return Lineup(humanIds, botIds, playerCount)
}

@Composable
private fun SeatRow(seat: Int, room: RoomInfo, lineup: Lineup, isMe: Boolean) {
    val member: Member? = room.members.firstOrNull { it.seat == seat }
    val playerId = lineup.humanIds[seat] ?: lineup.botIdsForEmptySeats[seat]
    val color = playerId?.let { TcColors.player(it) } ?: TcColors.TextMuted
    val shape = RoundedCornerShape(12.dp)
    val isBot = member == null && playerId != null

    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isMe) color.copy(alpha = 0.12f) else TcColors.Tint.copy(alpha = 0.03f))
            .border(1.dp, if (member == null) TcColors.Stroke else Color.Transparent, shape)
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .alpha(if (member == null || !member.connected) 0.6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            member != null -> CharacterImage(member.character, Modifier.size(30.dp), playerId ?: seat)
            isBot -> CharacterImage(Protocol.BOT_CHARACTERS[playerId], Modifier.size(30.dp), playerId)
            else -> Box(Modifier.size(30.dp).padding(9.dp).clip(CircleShape).background(color))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            when {
                member != null -> member.name
                isBot -> Protocol.BOT_NAMES[playerId]
                else -> "Open seat"
            },
            style = if (member != null) TcType.BodyStrong else TcType.Body,
            color = if (member != null) TcColors.TextPrimary else TcColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        val tag = when {
            member != null && !member.connected -> "RECONNECTING"
            room.hostSeat == seat && member != null -> if (isMe) "HOST · YOU" else "HOST"
            isMe -> "YOU"
            isBot -> "BOT"
            else -> null
        }
        if (tag != null) {
            val tagColor = if (isMe && playerId != null) TcColors.playerInk(playerId) else TcColors.TextMuted
            Text(tag, style = TcType.Label, color = tagColor)
        }
    }
}

@Composable
private fun HostSettings(settings: RoomSettings, onChange: (RoomSettings) -> Unit) {
    Text("Map size", style = TcType.BodyStrong, color = TcColors.TextPrimary)
    Spacer(Modifier.height(6.dp))
    SegmentedControl(
        options = MapSize.entries,
        selected = settings.mapSize,
        label = ::mapSizeLabel,
        onSelect = { onChange(settings.copy(mapSize = it)) },
    )
    Spacer(Modifier.height(10.dp))
    Text("Bots for empty seats", style = TcType.BodyStrong, color = TcColors.TextPrimary)
    Spacer(Modifier.height(6.dp))
    SegmentedControl(
        options = GameSettings.ROOM_BOTS.toList(),
        selected = settings.bots,
        label = ::botsLabel,
        onSelect = { onChange(settings.copy(bots = it)) },
    )
    Spacer(Modifier.height(10.dp))
    if (settings.bots > 0) {
        SegmentedControl(
            options = Difficulty.entries,
            selected = settings.difficulty,
            label = { "${difficultyLabel(it)} bots" },
            onSelect = { onChange(settings.copy(difficulty = it)) },
        )
        Spacer(Modifier.height(10.dp))
    }
    SettingSwitchRow("Capture enemy territory", "Loops take rival land too", settings.captureEnemyTerritory) {
        onChange(settings.copy(captureEnemyTerritory = it))
    }
    Spacer(Modifier.height(4.dp))
    SegmentedControl(
        options = RoomSettings.MATCH_DURATIONS,
        selected = settings.matchDurationSeconds,
        label = { "${it / 60} min" },
        onSelect = { onChange(settings.copy(matchDurationSeconds = it)) },
    )
}

@Composable
private fun SettingsSummary(settings: RoomSettings) {
    Spacer(Modifier.height(6.dp))
    SummaryLine("Map size", mapSizeLabel(settings.mapSize))
    SummaryLine("Bots", if (settings.bots > 0) "Up to ${settings.bots}, ${difficultyLabel(settings.difficulty)}" else "None: players only")
    SummaryLine("Capture enemy territory", if (settings.captureEnemyTerritory) "On" else "Off")
    SummaryLine("Match length", "${settings.matchDurationSeconds / 60} min")
}

@Composable
private fun SummaryLine(title: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = TcType.BodyStrong, color = TcColors.TextPrimary, modifier = Modifier.weight(1f))
        Text(value, style = TcType.Body, color = TcColors.TextSecondary)
    }
}

@Composable
private fun StartArea(room: RoomInfo, state: OnlineRepository.State, onStart: () -> Unit) {
    val lineup = predictLineup(room)
    if (state.isHost) {
        val canStart = lineup.playerCount >= 2
        val humans = lineup.humanIds.size
        val bots = lineup.playerCount - humans
        Row(verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Start match", onStart, Modifier.weight(1f), glyph = Glyph.PLAY, enabled = canStart)
            Spacer(Modifier.width(16.dp))
            Text(
                when {
                    !canStart -> "Invite a friend, or turn on bots"
                    bots == 0 -> "$humans players,\nno bots"
                    else -> "$humans ${if (humans == 1) "player" else "players"}\n+ $bots ${if (bots == 1) "bot" else "bots"}"
                },
                style = TcType.Small,
                color = TcColors.TextMuted,
                modifier = Modifier.widthIn(max = 120.dp),
            )
        }
    } else {
        val host = room.members.firstOrNull { it.seat == room.hostSeat }?.name ?: "the host"
        Text("Waiting for $host to start the match…", style = TcType.BodyStrong, color = TcColors.TextSecondary)
    }
}

@Composable
@ReadOnlyComposable
private fun pingColor(ms: Int): Color = when {
    // Text-safe shades: good = your blue, so-so = yellow, bad = red.
    ms < 80 -> TcColors.playerInk(0)
    ms < 160 -> TcColors.playerInk(2)
    else -> TcColors.playerInk(1)
}

private const val NOTICE_MS = 3500L

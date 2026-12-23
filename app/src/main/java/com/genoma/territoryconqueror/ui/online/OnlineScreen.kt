package com.genoma.territoryconqueror.ui.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.online.OnlineRepository
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.TextInput
import com.genoma.territoryconqueror.ui.components.UppercaseTransformation
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay
import com.genoma.territoryconqueror.ui.setup.roomSummary

/**
 * "Play online": pick a name, then create a room or join a friend's with its code. The server
 * address is tucked away at the bottom (most players never change it).
 */
@Composable
fun OnlineScreen(viewModel: OnlineViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val formError by viewModel.formError.collectAsStateWithLifecycle()

    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var server by rememberSaveable { mutableStateOf("") }
    var editingServer by rememberSaveable { mutableStateOf(false) }

    // Prefill what the player used last time (the settings load a moment after start).
    LaunchedEffect(settings.playerName) { if (name.isEmpty()) name = settings.playerName.ifEmpty { viewModel.suggestedName } }
    LaunchedEffect(settings.serverUrl) { if (server.isEmpty()) server = settings.serverUrl }

    val connecting = state.status == OnlineRepository.Status.CONNECTING
    val noServer = server.isBlank() && viewModel.defaultServer.isBlank()

    BackHandler {
        if (connecting) viewModel.cancelConnecting() else onBack()
    }

    // A quick server answers before the skeleton appears; until then the form says "Connecting…".
    var showSkeleton by remember { mutableStateOf(false) }
    LaunchedEffect(connecting) {
        if (connecting) delay(SKELETON_DELAY_MS)
        showSkeleton = connecting
    }
    if (connecting && showSkeleton) {
        LobbySkeleton(onCancel = viewModel::cancelConnecting)
        return
    }

    fun create() {
        if (!connecting) viewModel.createRoom(name, server)
    }

    fun join() {
        if (!connecting) viewModel.joinRoom(name, server, code)
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 24.dp),
    ) {
        ScreenHeader("Play online", onBack = { if (connecting) viewModel.cancelConnecting() else onBack() })
        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
            Panel(Modifier.weight(1f)) {
                TextInput(
                    label = "Your name",
                    value = name,
                    onValueChange = { name = it.take(Protocol.MAX_NAME_LENGTH); viewModel.dismissErrors() },
                    placeholder = "What friends will see",
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                )
                Spacer(Modifier.height(20.dp))
                SectionLabel("New room")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Start a room, then share its code. Up to four players; bots can fill the empty seats.",
                    style = TcType.Small,
                    color = TcColors.TextSecondary,
                )
                Spacer(Modifier.height(6.dp))
                Text(roomSummary(settings.roomSettings), style = TcType.BodyStrong, color = TcColors.TextPrimary)
                Spacer(Modifier.height(14.dp))
                PrimaryButton("Create room", ::create, Modifier.fillMaxWidth(), glyph = Glyph.PLAY, enabled = !connecting)
            }

            Panel(Modifier.weight(1f)) {
                TextInput(
                    label = "Room code",
                    value = code,
                    onValueChange = { input ->
                        // Keep the letters as typed (shown in capitals) so the keyboard is not disturbed.
                        code = input.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
                            .take(Protocol.ROOM_CODE_LENGTH)
                        viewModel.dismissErrors()
                    },
                    placeholder = "e.g. QX7PZ",
                    textStyle = TcType.Number.copy(fontSize = 26.sp, letterSpacing = 6.sp),
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    visualTransformation = UppercaseTransformation,
                    onImeAction = ::join,
                )
                Spacer(Modifier.height(20.dp))
                SectionLabel("Join a friend")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ask the host for the ${Protocol.ROOM_CODE_LENGTH}-character code shown in their room.",
                    style = TcType.Small,
                    color = TcColors.TextSecondary,
                )
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    "Join room",
                    ::join,
                    Modifier.fillMaxWidth(),
                    color = TcColors.Saffron,
                    enabled = !connecting && code.length == Protocol.ROOM_CODE_LENGTH,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Status line: connecting, or what went wrong.
        val problem = formError ?: state.error
        when {
            connecting -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Connecting…", style = TcType.BodyStrong, color = TcColors.TextSecondary)
                Spacer(Modifier.width(16.dp))
                SecondaryButton("Cancel", viewModel::cancelConnecting)
            }

            problem != null -> Text(problem, style = TcType.BodyStrong, color = TcColors.Warning)
        }

        Spacer(Modifier.height(12.dp))

        // Server address.
        if (editingServer || noServer) {
            TextInput(
                label = "Server address",
                value = server,
                onValueChange = { server = it.trim(); viewModel.dismissErrors() },
                placeholder = viewModel.defaultServer.ifBlank { "your-server.example.com" },
                keyboardType = KeyboardType.Uri,
                onImeAction = { editingServer = false },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "The address of a Scribblands server (see the project README). Leave empty for the default.",
                style = TcType.Small,
                color = TcColors.TextMuted,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Server")
                Spacer(Modifier.width(10.dp))
                Text(
                    viewModel.resolvedServer(server) ?: server,
                    style = TcType.Small,
                    color = TcColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Change",
                    style = TcType.Button,
                    color = TcColors.playerInk(0),
                    modifier = Modifier
                        .clickable { editingServer = true }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }
        }
    }
}

private const val SKELETON_DELAY_MS = 300L

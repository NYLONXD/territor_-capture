package com.genoma.territoryconqueror.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.cloud.CloudSave
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.data.LevelProgress
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.CoinBadge
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.LivingCharacterImage
import com.genoma.territoryconqueror.ui.components.ModalCard
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.TextInput
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.components.skeleton
import com.genoma.territoryconqueror.ui.components.smoothPath
import com.genoma.territoryconqueror.ui.game.formatPercent
import com.genoma.territoryconqueror.ui.home.AccountLine
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

private enum class ProfilePopup { NONE, NAME, ACCOUNT }

/**
 * The player's page: one card with their character, player ID, name, record and level, and three
 * buttons under it: change the name, manage the Google account, change the character (the store).
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    onChangeCharacter: () -> Unit,
    account: Account?,
    /** The account's save is on its way: skeletons stand in for what comes from it. */
    loading: Boolean,
    signInAvailable: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    accountError: String?,
    onDismissAccountError: () -> Unit,
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cloudStatus by viewModel.cloudStatus.collectAsStateWithLifecycle()
    val name = displayName(settings, account)
    var popup by rememberSaveable { mutableStateOf(ProfilePopup.NONE) }

    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.semantics(mergeDescendants = true) { contentDescription = "My profile, ${profile.coins} coins" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreenHeader("My profile", onBack, Modifier.weight(1f))
                CoinBadge(profile.coins, Modifier.skeleton(loading, RoundedCornerShape(50)), iconSize = 22.dp, fontSize = TcType.Heading.fontSize)
            }
            Spacer(Modifier.height(12.dp))

            val column = Modifier.widthIn(max = 660.dp).fillMaxWidth()
            PlayerCard(
                name = name,
                characterId = settings.characterId,
                account = account,
                signInAvailable = signInAvailable,
                stats = stats,
                level = profile.level,
                loading = loading,
                modifier = column,
            )
            Spacer(Modifier.height(14.dp))
            Row(column, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Change name", { popup = ProfilePopup.NAME }, Modifier.weight(1f), glyph = Glyph.PENCIL)
                if (signInAvailable || account != null) {
                    SecondaryButton("Manage account", { popup = ProfilePopup.ACCOUNT }, Modifier.weight(1f), glyph = Glyph.PROFILE)
                }
                SecondaryButton("Change character", onChangeCharacter, Modifier.weight(1f), glyph = Glyph.STORE)
            }
            Spacer(Modifier.height(10.dp))
            SaveStatus(account, signInAvailable, cloudStatus)
        }

        when (popup) {
            ProfilePopup.NAME -> ChangeNamePopup(
                savedName = settings.playerName,
                suggested = name,
                onSave = viewModel::setName,
                onClose = { popup = ProfilePopup.NONE },
            )

            ProfilePopup.ACCOUNT -> AccountPopup(
                account = account,
                signInAvailable = signInAvailable,
                cloudStatus = cloudStatus,
                error = accountError,
                onSignIn = onSignIn,
                onSignOut = onSignOut,
                onClose = {
                    onDismissAccountError()
                    popup = ProfilePopup.NONE
                },
            )

            ProfilePopup.NONE -> Unit
        }
    }
}

/** The player card: their character on the left, who they are and how far they got on the right. */
@Composable
private fun PlayerCard(
    name: String,
    characterId: String,
    account: Account?,
    signInAvailable: Boolean,
    stats: PlayerStats,
    level: LevelProgress,
    loading: Boolean,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .clip(shape)
            .background(TcColors.SurfaceRaised)
            .border(1.dp, TcColors.Stroke, shape),
    ) {
        CardLoop(Modifier.matchParentSize())
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Portrait(characterId, Modifier.size(172.dp).skeleton(loading, RoundedCornerShape(24.dp)))
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f)) {
                PlayerIdField(account, signInAvailable)
                Spacer(Modifier.height(8.dp))
                Field("Name", loading = loading) {
                    Text(name, style = TcType.Title.copy(fontSize = 24.sp), color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Field("Wins", Modifier.weight(1f), loading) { StatValue(stats.victories.toString()) }
                    Field("Best", Modifier.weight(1f), loading) {
                        StatValue(if (stats.gamesPlayed == 0) "—" else formatPercent(stats.bestPercent))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Field("Level", Modifier.weight(1f), loading) { StatValue(level.level.toString(), TcColors.playerInk(0)) }
                    Field("XP", Modifier.weight(1f), loading) { XpBar(level) }
                }
            }
        }
    }
}

/** The character, alive, on a patch of the player's land, with its name on a tag. */
@Composable
private fun Portrait(characterId: String, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp)
    val land = Color(LocalGameTheme.current.players[0].land)
    val characterName = GameCharacters.byId(characterId).name
    Box(modifier.semantics(mergeDescendants = true) { contentDescription = "Your character: $characterName" }) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(land.copy(alpha = 0.45f), land)))
                .border(2.dp, TcColors.Human.copy(alpha = 0.4f), shape),
        )
        LivingCharacterImage(
            characterId,
            Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 30.dp)
                .clearAndSetSemantics { },
        )
        Text(
            characterName,
            style = TcType.Small.copy(fontSize = 12.sp),
            color = TcColors.Background,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(TcColors.TextPrimary.copy(alpha = 0.88f))
                .padding(horizontal = 12.dp, vertical = 3.dp)
                .clearAndSetSemantics { },
        )
    }
}

/** The player ID, hidden until the eye is tapped (it's for friends, not for anyone looking on). */
@Composable
private fun PlayerIdField(account: Account?, signInAvailable: Boolean) {
    var shown by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Field("Player ID", Modifier.weight(1f)) {
            if (account == null) {
                Text(
                    if (signInAvailable) "Sign in to get yours" else "—",
                    style = TcType.Body,
                    color = TcColors.TextMuted,
                )
            } else {
                val id = account.playerId
                Text(
                    if (shown) id else "••••-••••",
                    style = TcType.Number.copy(fontSize = 18.sp, letterSpacing = 2.sp),
                    color = TcColors.TextPrimary,
                    modifier = Modifier.semantics {
                        // Spelled out, so a screen reader reads "K 7 Q M" rather than a word.
                        contentDescription = if (shown) id.filter { it != '-' }.toList().joinToString(" ") else "hidden"
                    },
                )
            }
        }
        if (account != null) {
            CircleIconButton(
                glyph = if (shown) Glyph.EYE_OFF else Glyph.EYE,
                contentDescription = if (shown) "Hide player ID" else "Show player ID",
                onClick = { shown = !shown },
                size = 44.dp,
            )
        }
    }
}

/** A small caption over its value (a skeleton while [loading]), like a field on an ID card. */
@Composable
private fun Field(label: String, modifier: Modifier = Modifier, loading: Boolean = false, value: @Composable () -> Unit) {
    Column(modifier.semantics(mergeDescendants = true) { }) {
        SectionLabel(label, heading = false)
        Spacer(Modifier.height(2.dp))
        Box(if (loading) Modifier.widthIn(min = 88.dp).skeleton(true, RoundedCornerShape(8.dp)) else Modifier) { value() }
    }
}

@Composable
private fun StatValue(value: String, color: Color = TcColors.TextPrimary) {
    Text(value, style = TcType.Number.copy(fontSize = 20.sp), color = color)
}

/** How far into the level: a bar, and the XP (coins earned) in it. */
@Composable
private fun XpBar(level: LevelProgress) {
    val track = RoundedCornerShape(50)
    Column(
        Modifier
            .padding(end = 8.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${level.xpIntoLevel} of ${level.xpForNextLevel} XP to level ${level.level + 1}"
                progressBarRangeInfo = ProgressBarRangeInfo(level.fraction, 0f..1f)
            },
    ) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(10.dp)
                .clip(track)
                .background(TcColors.Tint.copy(alpha = 0.1f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(level.fraction.coerceIn(0.03f, 1f))
                    .clip(track)
                    .background(TcColors.Human),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${formatCoins(level.xpIntoLevel)} / ${formatCoins(level.xpForNextLevel)}",
            style = TcType.Small,
            color = TcColors.TextMuted,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** A wide, faint loop across the card: the game's trail as a watermark. */
@Composable
private fun CardLoop(modifier: Modifier) {
    val color = TcColors.Human.copy(alpha = 0.07f)
    Canvas(modifier.clearAndSetSemantics { }) {
        val w = size.width
        val h = size.height
        val loop = smoothPath(
            listOf(
                Offset(w * 0.52f, h * 1.1f),
                Offset(w * 0.6f, h * 0.35f),
                Offset(w * 0.82f, h * 0.08f),
                Offset(w * 1.02f, h * 0.3f),
                Offset(w * 0.98f, h * 0.78f),
                Offset(w * 0.8f, h * 1.05f),
            ),
            closed = false,
        )
        drawPath(loop, color, style = Stroke(width = h * 0.16f, cap = StrokeCap.Round))
    }
}

/** Where the progress is kept, under the buttons. */
@Composable
private fun SaveStatus(account: Account?, signInAvailable: Boolean, status: CloudSave.Status) {
    val (text, color) = when {
        account == null && signInAvailable -> "Playing as a guest. Sign in to keep your progress in your Google account." to TcColors.TextMuted
        account == null -> "Your progress is saved on this phone." to TcColors.TextMuted
        status == CloudSave.Status.SYNCING -> "Saving to your Google account…" to TcColors.TextMuted
        status == CloudSave.Status.FAILED -> "Not saved to your Google account yet. It tries again after your next match." to TcColors.Warning
        else -> "Saved to your Google account." to TcColors.TextMuted
    }
    Text(text, style = TcType.Small, color = color, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/** The name other players see, in a small card. */
@Composable
private fun ChangeNamePopup(savedName: String, suggested: String, onSave: (String) -> Boolean, onClose: () -> Unit) {
    var input by rememberSaveable { mutableStateOf(savedName.ifEmpty { suggested.takeIf { it != "Player" }.orEmpty() }) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    // Pick up a name saved elsewhere (the online screen, the cloud save) while this is open.
    LaunchedEffect(savedName) { if (savedName.isNotEmpty()) input = savedName }

    fun save() {
        if (onSave(input)) onClose() else problem = "Enter a name, up to ${Protocol.MAX_NAME_LENGTH} characters."
    }

    ModalCard(title = "Change name", onDismiss = onClose) {
        Text("Change name", style = TcType.Title, color = TcColors.TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text("This is the name other players see in rooms.", style = TcType.Small, color = TcColors.TextSecondary)
        Spacer(Modifier.height(16.dp))
        TextInput(
            label = "Your name",
            value = input,
            onValueChange = { input = it.take(Protocol.MAX_NAME_LENGTH); problem = null },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "What other players see",
            capitalization = KeyboardCapitalization.Words,
            onImeAction = ::save,
        )
        problem?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = TcType.Small, color = TcColors.Warning, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Cancel", onClose, Modifier.weight(1f))
            PrimaryButton("Save", ::save, Modifier.weight(1f), enabled = Protocol.cleanName(input) != savedName.ifEmpty { null })
        }
    }
}

/** The Google account: who is signed in and signing out, or signing in for a guest. */
@Composable
private fun AccountPopup(
    account: Account?,
    signInAvailable: Boolean,
    cloudStatus: CloudSave.Status,
    error: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
) {
    ModalCard(title = "Manage account", onDismiss = onClose) {
        Text(if (account != null) "Your Google account" else "You're playing as a guest", style = TcType.Title, color = TcColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(
            if (account != null) {
                "Your coins, characters and record are saved to this account, on every phone you sign in on. " +
                    "Signing out saves first; this phone then starts as a guest."
            } else {
                "Sign in with Google to keep your coins, characters and record safe, and bring them to any phone."
            },
            style = TcType.Small,
            color = TcColors.TextSecondary,
        )
        Spacer(Modifier.height(18.dp))
        if (signInAvailable || account != null) {
            AccountLine(account, onSignIn, onSignOut)
        }
        if (account != null) {
            Spacer(Modifier.height(10.dp))
            SaveStatus(account, signInAvailable, cloudStatus)
        }
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = TcType.Small, color = TcColors.Warning, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Spacer(Modifier.height(20.dp))
        PrimaryButton("Done", onClose, Modifier.fillMaxWidth())
    }
}

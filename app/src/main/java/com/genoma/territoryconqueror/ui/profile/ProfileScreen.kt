package com.genoma.territoryconqueror.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.data.LevelProgress
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.theme.GameTheme
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.ui.components.CheckBadge
import com.genoma.territoryconqueror.ui.components.CoinBadge
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.LockBadge
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PlayerAvatar
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.StatTile
import com.genoma.territoryconqueror.ui.components.TextInput
import com.genoma.territoryconqueror.ui.components.ThemePreview
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.game.formatPercent
import com.genoma.territoryconqueror.ui.home.AccountLine
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * The player's page: name, level, coins and record on the left; their themes and the store on
 * the right. Saved on this phone, and in the Google account while signed in.
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    onOpenStore: () -> Unit,
    account: Account?,
    signInAvailable: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    accountError: String? = null,
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val name = displayName(settings, account)

    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Row(
            Modifier.semantics(mergeDescendants = true) { contentDescription = "Profile, ${profile.coins} coins" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScreenHeader("Profile", onBack, Modifier.weight(1f))
            CoinBadge(profile.coins, iconSize = 22.dp, fontSize = TcType.Heading.fontSize)
        }
        Spacer(Modifier.height(20.dp))

        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            // Who you are
            Panel(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayerAvatar(settings.characterId, size = 64.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = TcType.Title, color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Level ${profile.level.level}", style = TcType.BodyStrong, color = TcColors.playerInk(0))
                    }
                }
                Spacer(Modifier.height(16.dp))
                LevelBar(profile.level)
                Spacer(Modifier.height(20.dp))
                NameEditor(savedName = settings.playerName, suggested = name, onSave = viewModel::setName)
                if (signInAvailable || account != null) {
                    Spacer(Modifier.height(20.dp))
                    SectionLabel("Google account")
                    Spacer(Modifier.height(8.dp))
                    AccountLine(account, onSignIn, onSignOut)
                    accountError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = TcType.Small, color = TcColors.Warning, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }

            // What you've done and what you own
            Column(Modifier.weight(1f).fillMaxHeight()) {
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
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(stats.totalEliminations.toString(), "Takedowns", Modifier.weight(1f))
                    StatTile(formatCoins(profile.lifetimeCoins), "Coins earned", Modifier.weight(1f))
                    val owned = StoreCatalog.themes.count { profile.owns(it) }
                    StatTile("$owned / ${StoreCatalog.themes.size}", "Themes", Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                SectionLabel("Your themes")
                Spacer(Modifier.height(10.dp))
                val chips = StoreCatalog.themes.mapNotNull { item ->
                    item.themeId?.let(GameThemes::byIdOrNull)?.let { item to it }
                }
                for (rowChips in chips.chunked(3)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for ((item, theme) in rowChips) {
                            ThemeChip(
                                theme = theme,
                                owned = profile.owns(item),
                                inUse = theme.id == settings.themeId,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(3 - rowChips.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(6.dp))
                PrimaryButton("Open the store", onOpenStore, Modifier.fillMaxWidth(), glyph = Glyph.STORE)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (account != null) "Saved to your Google account." else "Sign in to keep your progress in your Google account.",
                    style = TcType.Small,
                    color = TcColors.TextMuted,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

/** "Level 3", a bar, and how many XP (coins earned) until the next level. */
@Composable
private fun LevelBar(level: LevelProgress) {
    val toGo = level.xpForNextLevel - level.xpIntoLevel
    val track = RoundedCornerShape(50)
    Column(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Level ${level.level}, $toGo XP to level ${level.level + 1}"
            progressBarRangeInfo = ProgressBarRangeInfo(level.fraction, 0f..1f)
        },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(track)
                .background(TcColors.Tint.copy(alpha = 0.1f)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(level.fraction.coerceIn(0.02f, 1f))
                    .clip(track)
                    .background(TcColors.Human),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${formatCoins(toGo)} XP to level ${level.level + 1} · 1 coin = 1 XP",
            style = TcType.Small,
            color = TcColors.TextMuted,
        )
    }
}

/** The name used in online rooms, editable here. */
@Composable
private fun NameEditor(savedName: String, suggested: String, onSave: (String) -> Boolean) {
    var input by rememberSaveable { mutableStateOf(savedName.ifEmpty { suggested.takeIf { it != "Player" }.orEmpty() }) }
    var note by rememberSaveable { mutableStateOf<String?>(null) }
    // Pick up a name saved elsewhere (the online screen) while this screen is open.
    LaunchedEffect(savedName) { if (savedName.isNotEmpty()) input = savedName }
    val changed = Protocol.cleanName(input) != savedName.ifEmpty { null }

    fun save() {
        note = if (onSave(input)) "Saved." else "Enter a name, up to ${Protocol.MAX_NAME_LENGTH} characters."
    }

    Row(verticalAlignment = Alignment.Bottom) {
        TextInput(
            label = "Your name",
            value = input,
            onValueChange = { input = it.take(Protocol.MAX_NAME_LENGTH); note = null },
            modifier = Modifier.weight(1f),
            placeholder = "What other players see",
            capitalization = KeyboardCapitalization.Words,
            onImeAction = ::save,
        )
        Spacer(Modifier.width(10.dp))
        SecondaryButton("Save", ::save, enabled = changed)
    }
    note?.let {
        Text(
            it,
            style = TcType.Small,
            color = TcColors.TextSecondary,
            modifier = Modifier
                .padding(top = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** A small preview of one theme, dimmed and marked when it isn't owned yet. */
@Composable
private fun ThemeChip(theme: GameTheme, owned: Boolean, inUse: Boolean, modifier: Modifier) {
    val status = when {
        inUse -> "in use"
        owned -> "owned"
        else -> "locked"
    }
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = "${theme.name}, $status" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            ThemePreview(
                theme,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.3f)
                    .clip(RoundedCornerShape(10.dp)),
            )
            when {
                inUse -> CheckBadge(Modifier.align(Alignment.TopEnd).padding(4.dp), size = 20.dp)
                !owned -> LockBadge(Modifier.align(Alignment.TopEnd).padding(4.dp), size = 20.dp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            theme.name,
            style = TcType.Small,
            color = if (owned) TcColors.TextPrimary else TcColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

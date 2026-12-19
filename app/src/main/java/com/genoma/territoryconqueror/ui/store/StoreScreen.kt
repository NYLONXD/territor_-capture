package com.genoma.territoryconqueror.ui.store

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.store.StoreCategory
import com.genoma.territoryconqueror.store.StoreItem
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CoinBadge
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.ModalCard
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.ThemePreview
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * The store: the coin balance, then one row of cards per category. Buying asks for
 * confirmation first; what you buy is put to use straight away.
 */
@Composable
fun StoreScreen(viewModel: StoreViewModel, onBack: () -> Unit) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    // The item waiting for "Buy?" confirmation, by id so it survives rotation.
    var confirmingId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    // Messages ("Neon unlocked") fade after a few seconds.
    LaunchedEffect(message) {
        if (message != null) {
            delay(MESSAGE_MS)
            viewModel.dismissMessage()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 40.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScreenHeader("Store", onBack, Modifier.weight(1f))
                CoinBadge(profile.coins, iconSize = 22.dp, fontSize = TcType.Heading.fontSize)
            }

            StoreCategory.entries.forEachIndexed { index, category ->
                val items = StoreCatalog.all.filter { it.category == category }
                if (items.isEmpty()) return@forEachIndexed
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(category.title, Modifier.weight(1f))
                    if (index == 0) {
                        Text(
                            "Earn coins every match: 1 per % of the page, 10 per takedown, 25 for a win.",
                            style = TcType.Small,
                            color = TcColors.TextMuted,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    for (item in items) {
                        StoreItemCard(
                            item = item,
                            profile = profile,
                            inUse = (item.themeId != null && item.themeId == settings.themeId) ||
                                (item.characterId != null && item.characterId == settings.characterId),
                            onBuy = { confirmingId = item.id },
                            onUse = { viewModel.use(item) },
                        )
                    }
                }
            }
        }

        // "Candy unlocked and in use." floats over the bottom of the page for a few seconds.
        // The text node is always there (empty when quiet) so screen readers announce each change.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 18.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            val text = message
            if (text != null) {
                Text(
                    text,
                    style = TcType.BodyStrong,
                    color = TcColors.Background,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(TcColors.TextPrimary)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }

        val confirming = confirmingId?.let(StoreCatalog::byId)
        if (confirming != null) {
            ConfirmPurchase(
                item = confirming,
                coins = profile.coins,
                onConfirm = {
                    confirmingId = null
                    viewModel.buyAndUse(confirming)
                },
                onCancel = { confirmingId = null },
            )
        }
    }
}

@Composable
private fun StoreItemCard(
    item: StoreItem,
    profile: PlayerProfile,
    inUse: Boolean,
    onBuy: () -> Unit,
    onUse: () -> Unit,
) {
    val owned = profile.owns(item)
    val theme = item.themeId?.let(GameThemes::byIdOrNull)
    Panel(Modifier.width(if (item.characterId != null) 190.dp else 250.dp), padding = 16.dp) {
        if (item.characterId != null) {
            CharacterTile(item.characterId, Modifier.fillMaxWidth().aspectRatio(1.35f))
            Spacer(Modifier.height(10.dp))
        }
        if (theme != null) {
            ThemePreview(theme, Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.height(10.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.name, style = TcType.Heading, color = TcColors.TextPrimary, modifier = Modifier.weight(1f))
            when {
                inUse -> StatusTag(Glyph.CHECK, "In use")
                owned -> StatusTag(null, "Owned")
                else -> PriceTag(item.price)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(item.description, style = TcType.Small, color = TcColors.TextSecondary, minLines = 2, maxLines = 2)
        Spacer(Modifier.height(10.dp))
        when {
            inUse -> SecondaryButton("In use", onUse, Modifier.fillMaxWidth(), glyph = Glyph.CHECK)
            owned -> SecondaryButton("Use", onUse, Modifier.fillMaxWidth())
            else -> {
                val missing = item.price - profile.coins
                PrimaryButton(
                    "Buy",
                    onBuy,
                    Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Buy ${item.name} for ${item.price} coins" },
                    glyph = Glyph.STORE,
                    enabled = missing <= 0,
                )
                if (missing > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text("${formatCoins(missing)} more coins needed", style = TcType.Small, color = TcColors.TextMuted)
                }
            }
        }
    }
}

/** A character on a patch of your land. */
@Composable
private fun CharacterTile(characterId: String, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Color(LocalGameTheme.current.players[0].land)), contentAlignment = Alignment.Center) {
        CharacterImage(characterId, Modifier.fillMaxHeight(0.9f).aspectRatio(1f))
    }
}

@Composable
private fun StatusTag(glyph: Glyph?, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        if (glyph != null) {
            GlyphIcon(glyph, TcColors.playerInk(0), size = 16.dp)
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = TcType.Label, color = TcColors.playerInk(0))
    }
}

@Composable
private fun PriceTag(price: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$price coins" },
    ) {
        CoinIcon(size = 16.dp)
        Spacer(Modifier.width(4.dp))
        Text(formatCoins(price), style = TcType.Number, color = TcColors.TextPrimary)
    }
}

@Composable
private fun ConfirmPurchase(item: StoreItem, coins: Int, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val theme = item.themeId?.let(GameThemes::byIdOrNull)
    val confirmFocus = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    // With a keyboard or gamepad, start on the Buy button (touch users simply tap).
    LaunchedEffect(Unit) {
        if (inputMode == InputMode.Keyboard) confirmFocus.requestFocus()
    }
    ModalCard(title = "Buy ${item.name}?", onDismiss = onCancel) {
        SectionLabel("Store")
        Spacer(Modifier.height(4.dp))
        Text("Unlock ${item.name}?", style = TcType.Title, color = TcColors.TextPrimary)
        Spacer(Modifier.height(14.dp))
        if (item.characterId != null) {
            CharacterTile(item.characterId, Modifier.fillMaxWidth().aspectRatio(2.4f))
            Spacer(Modifier.height(14.dp))
        }
        if (theme != null) {
            ThemePreview(theme, Modifier.fillMaxWidth().aspectRatio(2.4f).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.height(14.dp))
        }
        Text(
            "It costs ${formatCoins(item.price)} coins. You'll have ${formatCoins(coins - item.price)} left.",
            style = TcType.Body,
            color = TcColors.TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                "Buy and use",
                onConfirm,
                Modifier.weight(1f).focusRequester(confirmFocus),
                glyph = Glyph.STORE,
            )
            SecondaryButton("Cancel", onCancel, Modifier.weight(1f))
        }
    }
}

private const val MESSAGE_MS = 4000L

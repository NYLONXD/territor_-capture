package com.genoma.territoryconqueror.ui.store

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.store.Rarity
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.store.StoreCategory
import com.genoma.territoryconqueror.store.StoreItem
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CheckBadge
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.CoinBadge
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.LockBadge
import com.genoma.territoryconqueror.ui.components.MapPreview
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.components.ThemePreview
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.components.gameClickable
import com.genoma.territoryconqueror.ui.home.MissionBar
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * The store: a tab per category at the top, and the open one's row of cards, cheapest first. A card's frame
 * shows its rarity (Legendary is gold). Tap a card and it turns over: the back tells its story and
 * its perk, and holds the Buy button, so turning a card over is the "are you sure?" step.
 */
@Composable
fun StoreScreen(viewModel: StoreViewModel, onBack: () -> Unit, startOn: StoreCategory = StoreCategory.CHARACTERS) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var category by rememberSaveable { mutableStateOf(startOn) }
    // The card turned over to show its back (one at a time), by id so it survives rotation.
    var flippedId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler { if (flippedId != null) flippedId = null else onBack() }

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
                .padding(horizontal = 40.dp)
                .padding(top = 16.dp),
        ) {
            // Stays put: only the cards below scroll.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CircleIconButton(Glyph.BACK, "Back", onBack, size = 44.dp)
                Text("Store", style = TcType.Title, color = TcColors.TextPrimary, maxLines = 1)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    SegmentedControl(
                        options = StoreCategory.entries,
                        selected = category,
                        label = { it.title },
                        onSelect = {
                            category = it
                            flippedId = null
                        },
                        modifier = Modifier.widthIn(max = 440.dp),
                    )
                }
                CoinBadge(profile.coins, iconSize = 22.dp, fontSize = TcType.Heading.fontSize)
            }

            AnimatedContent(
                targetState = category,
                transitionSpec = {
                    // Slides the way the tabs lie.
                    val side = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { side * it / 8 }) togetherWith fadeOut(tween(120))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "category",
            ) { shown ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                    Row(
                        Modifier
                            .horizontalScroll(rememberScrollState())
                            // Room for the Legendary glow, which the scrolling row would otherwise cut off.
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        for (item in StoreCatalog.all.filter { it.category == shown }) {
                            FlipCard(
                                item = item,
                                owned = profile.owns(item),
                                inUse = (item.themeId != null && item.themeId == settings.themeId) ||
                                    (item.characterId != null && item.characterId == settings.characterId) ||
                                    (item.mapId != null && item.mapId == settings.mapId),
                                coins = profile.coins,
                                missionProgress = item.unlock?.let(profile::progress) ?: 0,
                                flipped = flippedId == item.id,
                                onFlip = { flippedId = if (flippedId == item.id) null else item.id },
                                onBuy = { viewModel.buyAndUse(item) },
                                onUse = { viewModel.use(item) },
                            )
                        }
                    }
                    Text(
                        "Tap a card to turn it over. Earn coins every match: 1 per % of the page, 10 per takedown, 25 for a win.",
                        style = TcType.Small,
                        color = TcColors.TextMuted,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }
        }

        // "Rocket unlocked and in use." floats over the bottom of the page for a few seconds.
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
    }
}

/** One item: the front shows what it is, the back (after a tap, turning like a card) what it does. */
@Composable
private fun FlipCard(
    item: StoreItem,
    owned: Boolean,
    inUse: Boolean,
    coins: Int,
    missionProgress: Int,
    flipped: Boolean,
    onFlip: () -> Unit,
    onBuy: () -> Unit,
    onUse: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(FLIP_MS, easing = FastOutSlowInEasing),
        label = "flip",
    )
    val density = LocalDensity.current.density
    val style = rarityStyle(item.rarity)
    val status = when {
        inUse -> "in use"
        owned -> "owned"
        item.unlock != null -> "locked: ${item.unlock?.title}"
        else -> "${formatCoins(item.price)} coins"
    }
    Box(
        Modifier
            .size(if (item.characterId != null) 196.dp else 248.dp, CARD_HEIGHT)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 16f * density // a gentle perspective, not a fish-eye
            },
    ) {
        if (rotation <= 90f) {
            CardFace(
                style = style,
                onClick = onFlip,
                description = "${item.name}, ${item.rarity.title}, $status. ${perkTitle(item)}. Tap to turn the card over.",
            ) { CardFront(item, owned, inUse, style) }
        } else {
            // The back is drawn turned round, so it reads the right way once the card has flipped.
            CardFace(
                style = style,
                modifier = Modifier.graphicsLayer { rotationY = 180f },
                onClick = onFlip,
                description = "Back of the ${item.name} card. Tap to turn it back.",
            ) { CardBack(item, owned, inUse, coins, missionProgress, style, onBuy, onUse) }
        }
    }
}

/** The card itself: a frame in the rarity's colours around a plain face, plus the Legendary shine. */
@Composable
private fun CardFace(
    style: RarityStyle,
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .fillMaxSize()
            .then(if (style.glow != null) Modifier.shadow(14.dp, shape, ambientColor = style.glow, spotColor = style.glow) else Modifier)
            .gameClickable(shape, onClick = onClick)
            .background(style.frame)
            .semantics { contentDescription = description },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(style.frameWidth)
                .clip(RoundedCornerShape(22.dp - style.frameWidth))
                .background(TcColors.SurfaceRaised)
                .padding(12.dp),
            content = content,
        )
        if (style.shines) Shine(Modifier.matchParentSize())
    }
}

@Composable
private fun ColumnScope.CardFront(item: StoreItem, owned: Boolean, inUse: Boolean, style: RarityStyle) {
    val theme = item.themeId?.let(GameThemes::byIdOrNull)
    val map = item.mapId?.let(GameMaps::byIdOrNull)
    val currentTheme = LocalGameTheme.current
    val land = Color(currentTheme.players[0].land)
    Box(
        Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(style.artGlow, land))),
        contentAlignment = Alignment.Center,
    ) {
        when {
            item.characterId != null -> CharacterImage(item.characterId, Modifier.fillMaxHeight(0.82f).aspectRatio(1f))
            theme != null -> ThemePreview(theme, Modifier.fillMaxSize())
            map != null -> MapPreview(map, currentTheme, Modifier.fillMaxSize())
        }
        RarityPill(item.rarity, style, Modifier.align(Alignment.TopStart).padding(8.dp))
        if (inUse) CheckBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        if (!owned && item.unlock != null) LockBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        // "There is more on the other side."
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(TcColors.Surface.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.RESTART, TcColors.TextSecondary, size = 15.dp)
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(item.name, style = TcType.Heading, color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(2.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            item.unlock?.title?.takeIf { !owned } ?: perkTitle(item),
            style = TcType.Small,
            color = TcColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        when {
            inUse -> Text("In use", style = TcType.Label, color = TcColors.playerInk(0))
            owned -> Text("Owned", style = TcType.Label, color = TcColors.playerInk(0))
            item.unlock != null -> Unit // the lock and the mission say it all
            else -> PriceTag(item.price)
        }
    }
}

@Composable
private fun ColumnScope.CardBack(
    item: StoreItem,
    owned: Boolean,
    inUse: Boolean,
    coins: Int,
    missionProgress: Int,
    style: RarityStyle,
    onBuy: () -> Unit,
    onUse: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            item.name,
            style = TcType.Heading,
            color = TcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        RarityPill(item.rarity, style)
    }
    Spacer(Modifier.height(4.dp))
    Text(item.description, style = TcType.Small, color = TcColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(10.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(style.tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        SectionLabel(
            when {
                item.characterId != null -> "Perk"
                item.mapId != null -> "Map"
                else -> "Theme"
            },
            heading = false,
        )
        Spacer(Modifier.height(2.dp))
        Text(perkTitle(item), style = TcType.BodyStrong, color = TcColors.TextPrimary, maxLines = 1)
        Text(perkText(item), style = TcType.Small, color = TcColors.TextSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.weight(1f))
    val mission = item.unlock
    if (!owned && mission != null) {
        Text("Mission: ${mission.title}", style = TcType.BodyStrong, color = TcColors.TextPrimary, maxLines = 2)
        Spacer(Modifier.height(6.dp))
        MissionBar(missionProgress, mission.target)
        Spacer(Modifier.height(4.dp))
        return
    }
    val missing = item.price - coins
    if (!owned && missing > 0) {
        Text(
            "${formatCoins(missing)} more coins needed",
            style = TcType.Small,
            color = TcColors.TextMuted,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(6.dp))
    }
    when {
        inUse -> SecondaryButton("In use", onUse, Modifier.fillMaxWidth(), glyph = Glyph.CHECK)
        owned -> PrimaryButton("Use", onUse, Modifier.fillMaxWidth())
        else -> PrimaryButton(
            // No icon: the label has to fit the narrow character cards on one line.
            "Buy · ${formatCoins(item.price)}",
            onBuy,
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Buy ${item.name} for ${item.price} coins" },
            enabled = missing <= 0,
        )
    }
}

/** "LEGENDARY" on a little band in the rarity's colours. */
@Composable
private fun RarityPill(rarity: Rarity, style: RarityStyle, modifier: Modifier = Modifier) {
    Text(
        rarity.title.uppercase(),
        style = TcType.Label.copy(letterSpacing = TcType.Label.letterSpacing * 0.6f),
        color = style.pillText,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(style.pill)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clearAndSetSemantics { },
    )
}

@Composable
private fun PriceTag(price: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clearAndSetSemantics { }) {
        CoinIcon(size = 16.dp)
        Spacer(Modifier.width(4.dp))
        Text(formatCoins(price), style = TcType.Number, color = TcColors.TextPrimary)
    }
}

/** A band of light that sweeps across a Legendary card now and then, like foil. */
@Composable
private fun Shine(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "shine").animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(SHINE_MS, delayMillis = SHINE_PAUSE_MS, easing = LinearEasing)),
        label = "shineAt",
    )
    Canvas(modifier.clearAndSetSemantics { }) {
        val center = Offset(size.width * t, size.height / 2)
        val half = Offset(size.width * 0.22f, size.height * 0.12f)
        drawRect(
            Brush.linearGradient(
                0f to Color.Transparent,
                0.5f to Color.White.copy(alpha = 0.32f),
                1f to Color.Transparent,
                start = center - half,
                end = center + half,
            ),
        )
    }
}

private fun perkTitle(item: StoreItem): String = when {
    item.mapId != null -> "Map: looks only"
    item.characterId == null -> "Theme: looks only"
    item.perk.isNone -> "All-rounder"
    else -> item.perk.name
}

private fun perkText(item: StoreItem): String = when {
    item.mapId != null -> "A new place to play: the ground, what grows on it and what lies around. No effect on play."
    item.characterId == null -> "New colours for the menus and the page. No effect on play."
    item.perk.isNone -> "No perk: a free character that plays it straight."
    else -> item.perk.description
}

/** How a rarity looks: the frame, the little band with its name, a tint for the art and the perk. */
private class RarityStyle(
    val frame: Brush,
    val frameWidth: Dp,
    val pill: Brush,
    val pillText: Color,
    val tint: Color,
    /** Over the top of the art, fading into the player's land colour. */
    val artGlow: Color = tint.copy(alpha = 0.35f),
    val glow: Color? = null,
    val shines: Boolean = false,
)

@Composable
private fun rarityStyle(rarity: Rarity): RarityStyle = when (rarity) {
    Rarity.COMMON -> RarityStyle(
        frame = SolidColor(TcColors.Stroke),
        frameWidth = 1.dp,
        pill = SolidColor(TcColors.Surface.copy(alpha = 0.9f)),
        pillText = TcColors.TextSecondary,
        tint = TcColors.Tint.copy(alpha = 0.4f),
        artGlow = Color.Transparent, // plain: just the land colour
    )
    Rarity.RARE -> RarityStyle(
        frame = Brush.linearGradient(listOf(Color(0xFF8AD8FF), Color(0xFF2F80ED))),
        frameWidth = 3.dp,
        pill = SolidColor(Color(0xFF1F6FE0)),
        pillText = Color.White,
        tint = Color(0xFF2F80ED),
    )
    Rarity.EPIC -> RarityStyle(
        frame = Brush.linearGradient(listOf(Color(0xFFDDB4FF), Color(0xFF8E44EC))),
        frameWidth = 3.dp,
        pill = SolidColor(Color(0xFF7A2FD8)),
        pillText = Color.White,
        tint = Color(0xFF8E44EC),
    )
    Rarity.LEGENDARY -> RarityStyle(
        frame = Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFFFC83D), Color(0xFFE38E00), Color(0xFFFFDB70))),
        frameWidth = 4.dp,
        pill = Brush.linearGradient(listOf(Color(0xFFFFE680), Color(0xFFF2A900))),
        pillText = Color(0xFF3D2700),
        tint = Color(0xFFF2B01E),
        glow = Color(0xFFFFB300),
        shines = true,
    )
}

private val CARD_HEIGHT = 268.dp
private const val FLIP_MS = 450
private const val SHINE_MS = 1_400
private const val SHINE_PAUSE_MS = 2_200
private const val MESSAGE_MS = 4000L

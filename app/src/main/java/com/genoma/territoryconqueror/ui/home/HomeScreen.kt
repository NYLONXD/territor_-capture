package com.genoma.territoryconqueror.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.data.Missions
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.CoinBadge
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.LiveBackdrop
import com.genoma.territoryconqueror.ui.components.LivingCharacterImage
import com.genoma.territoryconqueror.ui.components.PlayerAvatar
import com.genoma.territoryconqueror.ui.components.RaisedButton
import com.genoma.territoryconqueror.ui.components.RaisedSurface
import com.genoma.territoryconqueror.ui.components.Wordmark
import com.genoma.territoryconqueror.ui.components.gameClickable
import com.genoma.territoryconqueror.ui.components.skeleton
import com.genoma.territoryconqueror.ui.profile.displayName
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/** What is open on top of the home screen. */
private enum class HomeCard { NONE, DAILY, MISSIONS }

/**
 * The home screen. Who you are at the top left, coins and settings at the top right, the daily gift
 * and missions on the left, the 24-hour chest on the right, and at the bottom a hill of your own land: your character stands on it,
 * over the big Start button (it opens the match setup), with the shop and online play to either side. Bots play a real match
 * behind it all.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onStart: () -> Unit,
    onSettings: () -> Unit,
    onInstructions: () -> Unit,
    onPlayOnline: () -> Unit = {},
    onProfile: () -> Unit = {},
    onStore: () -> Unit = {},
    /** The signed-in Google account, or null (only its first name is used, as a fallback name). */
    account: Account? = null,
    /** The account's save is on its way: skeletons stand in for everything that comes from it. */
    loading: Boolean = false,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    var card by rememberSaveable { mutableStateOf(HomeCard.NONE) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDay() }

    val daily = profile.daily(today)
    val missions = Missions.forDay(today)
    val tally = profile.missions.on(today)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Phones in landscape are 320 to 430 dp high: the hill and the character share that.
        val hillHeight = min(164.dp, maxHeight * 0.43f)
        val rise = min(60.dp, maxHeight * 0.16f)
        val characterSize = min(150.dp, maxHeight * 0.36f)

        LiveBackdrop(Modifier.fillMaxSize())
        val calm = TcColors.Background // keeps the top bar readable over the game
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to calm.copy(alpha = 0.8f), 0.32f to calm.copy(alpha = 0.18f), 1f to calm.copy(alpha = 0.18f))))

        HomeHill(rise, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(hillHeight)) {
            HillButtons(
                matchInfo = matchInfo(settings.difficulty, settings.matchDurationSeconds, settings.captureEnemyTerritory),
                onStart = onStart,
                onStore = onStore,
                onPlayOnline = onPlayOnline,
                sideOffset = rise,
            )
        }

        CharacterStage(
            settings.characterId,
            characterSize,
            loading,
            onStep = viewModel::stepCharacter,
            onPoke = viewModel::onPoke,
            modifier = Modifier.align(Alignment.BottomCenter).offset(y = -(hillHeight - 16.dp)), // feet on the hill
        )

        // Daily gift and missions: one above the other, or side by side where height is short
        val sideButtons = @Composable {
            SideButton("Daily", Glyph.GIFT, badge = if (daily.claimable) 1 else 0, badgeMeaning = "gift ready", playerColor = 1, loading) { card = HomeCard.DAILY }
            SideButton("Missions", Glyph.FLAG, badge = missions.count(tally::canCollect), badgeMeaning = "to collect", playerColor = 3, loading) { card = HomeCard.MISSIONS }
        }
        val side = Modifier.align(Alignment.CenterStart).displayCutoutPadding().padding(start = 24.dp)
        if (maxHeight >= 390.dp) {
            Column(
                side.offset(y = (-18).dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { sideButtons() }
        } else {
            Row(side.offset(y = (-40).dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sideButtons() }
        }

        // The 24-hour chest, across from them
        HomeChest(
            openedAt = profile.chestOpenedAt,
            now = viewModel::now,
            onOpen = viewModel::openChest,
            modifier = Modifier.align(Alignment.CenterEnd).displayCutoutPadding().padding(end = 28.dp).offset(y = if (maxHeight >= 390.dp) (-18).dp else (-34).dp).skeleton(loading, RoundedCornerShape(24.dp)),
        )

        // Top bar
        Box(Modifier.fillMaxWidth().displayCutoutPadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
            ProfileChip(displayName(settings, account), settings.characterId, profile, onProfile, Modifier.align(Alignment.TopStart).skeleton(loading, RoundedCornerShape(22.dp)))
            if (this@BoxWithConstraints.maxWidth >= 760.dp) {
                Wordmark(Modifier.align(Alignment.TopCenter), scale = 0.7f)
            }
            Row(
                Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val coins by animateIntAsState(profile.coins, tween(700), label = "coins") // counts up after a gift
                CoinBadge(coins, Modifier.skeleton(loading, CircleShape).gameClickable(CircleShape, onClick = onStore).background(TcColors.Surface.copy(alpha = 0.9f)), iconSize = 22.dp)
                val solid = Modifier.background(TcColors.Surface.copy(alpha = 0.9f), CircleShape)
                CircleIconButton(Glyph.HELP, "How to play", onInstructions, solid, size = 44.dp)
                CircleIconButton(Glyph.SLIDERS, "Settings", onSettings, solid, size = 44.dp)
            }
        }

        val chestReward by viewModel.chestReward.collectAsStateWithLifecycle()
        chestReward?.let { ChestOpening(it, onLidOpen = viewModel::onChestLidOpen, onDone = viewModel::closeChest) }

        when (card) {
            HomeCard.NONE -> Unit
            HomeCard.DAILY -> DailyRewardCard(daily, onCollect = viewModel::collectDaily, onClose = { card = HomeCard.NONE })
            HomeCard.MISSIONS -> MissionsCard(missions, tally, profile, onCollect = viewModel::collect, onClose = { card = HomeCard.NONE })
        }
    }
}

/** Shop, Start and Online along the curve of the hill. */
@Composable
private fun HillButtons(
    matchInfo: String,
    onStart: () -> Unit,
    onStore: () -> Unit,
    onPlayOnline: () -> Unit,
    sideOffset: Dp,
) {
    val theme = LocalGameTheme.current
    val land = Color(theme.players[0].land)
    val sideLip = Color(theme.players[0].dark)
    val play = theme.players[2] // the sunny one stands out on your own land in every theme
    Row(
        Modifier.fillMaxSize().displayCutoutPadding().padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RaisedButton("Shop", Glyph.STORE, onStore, TcColors.Surface, sideLip, Modifier.padding(top = sideOffset + 18.dp).weight(1f, fill = false).widthIn(max = 168.dp))
        Column(Modifier.padding(top = 34.dp, start = 16.dp, end = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RaisedButton(
                "Start", Glyph.PLAY, onStart, Color(play.base), Color(play.dark), Modifier.width(236.dp),
                height = 72.dp, style = TcType.Title, iconSize = 26.dp,
            )
            Spacer(Modifier.height(6.dp))
            Text(matchInfo, style = TcType.BodyStrong, color = TcColors.contentOn(land))
        }
        RaisedButton("Online", Glyph.PEOPLE, onPlayOnline, TcColors.Surface, sideLip, Modifier.padding(top = sideOffset + 18.dp).weight(1f, fill = false).widthIn(max = 168.dp))
    }
}

private fun matchInfo(difficulty: Difficulty, seconds: Int, captureEnemyTerritory: Boolean): String =
    "${difficultyLabel(difficulty)} bots  ·  ${seconds / 60} min" + if (captureEnemyTerritory) "" else "  ·  Peaceful"

/**
 * Your character, large and alive, on top of the hill. Tap it and it jumps, wiggles or flips over. The
 * arrows switch between the characters you own.
 */
@Composable
private fun CharacterStage(
    characterId: String,
    size: Dp,
    loading: Boolean,
    onStep: (Int) -> Unit,
    onPoke: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = GameCharacters.byId(characterId).name
    val solid = Modifier.background(TcColors.Surface.copy(alpha = 0.9f), CircleShape)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        CircleIconButton(Glyph.BACK, "Previous character", { onStep(-1) }, solid, size = 44.dp)
        AnimatedContent(
            targetState = characterId,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(tween(260), initialScale = 0.6f)) togetherWith
                    (fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 0.6f))
            },
            label = "character",
        ) { id ->
            var pokes by remember { mutableIntStateOf(0) } // starts over with each character
            LivingCharacterImage(
                id,
                Modifier
                    .size(size)
                    .skeleton(loading, CircleShape)
                    .clickable(interactionSource = null, indication = null, enabled = !loading, onClickLabel = "Play with it") {
                        pokes++
                        onPoke(pokes)
                    }
                    .semantics { contentDescription = "Your character: $name" },
                pokes = pokes,
            )
        }
        CircleIconButton(Glyph.NEXT, "Next character", { onStep(1) }, solid, size = 44.dp)
    }
}

/** A round button with a word under it and, when something waits there, a red badge. */
@Composable
private fun SideButton(
    label: String,
    glyph: Glyph,
    badge: Int,
    badgeMeaning: String,
    playerColor: Int,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val shades = LocalGameTheme.current.players[playerColor]
    val color = Color(shades.base)
    val spoken = if (badge > 0) "$label, $badge $badgeMeaning" else label // the button says it all; the rest is decoration
    Column(Modifier.skeleton(loading, RoundedCornerShape(20.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            RaisedSurface(onClick, color, Color(shades.dark), Modifier.size(width = 58.dp, height = 62.dp).semantics { contentDescription = spoken }, shape = RoundedCornerShape(20.dp)) {
                GlyphIcon(glyph, TcColors.contentOn(color), size = 28.dp)
            }
            if (badge > 0) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 7.dp, y = (-6).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(BadgeRed)
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$badge", style = TcType.Small, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = TcType.Small,
            color = TcColors.TextPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(TcColors.Surface.copy(alpha = 0.85f))
                .padding(horizontal = 8.dp, vertical = 1.dp)
                .clearAndSetSemantics { },
        )
    }
}

private val BadgeRed = Color(0xFFD92D3A)

/** Who is playing: avatar, name, level and how far to the next one. Opens the profile. */
@Composable
private fun ProfileChip(name: String, characterId: String, profile: PlayerProfile, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    val level = profile.level
    val bar = RoundedCornerShape(50)
    Row(
        modifier
            .gameClickable(shape, onClick = onClick)
            .background(TcColors.Surface.copy(alpha = 0.9f))
            .border(1.dp, TcColors.Stroke, shape)
            .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
            .clearAndSetSemantics { contentDescription = "Profile: $name, level ${level.level}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerAvatar(characterId, size = 48.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.widthIn(min = 92.dp, max = 150.dp)) {
            Text(name, style = TcType.BodyStrong, color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Level ${level.level}", style = TcType.Small, color = TcColors.TextSecondary)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.width(48.dp).height(6.dp).clip(bar).background(TcColors.Tint.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(level.fraction.coerceIn(0.04f, 1f)).clip(bar).background(TcColors.Human))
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

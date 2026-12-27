package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.effects.EffectsConfig.Characters
import com.genoma.territoryconqueror.effects.EffectsConfig.Popup
import com.genoma.territoryconqueror.tutorial.TutorialCheer
import com.genoma.territoryconqueror.tutorial.TutorialConfig.Look
import com.genoma.territoryconqueror.tutorial.TutorialCue
import com.genoma.territoryconqueror.tutorial.TutorialMatch
import com.genoma.territoryconqueror.tutorial.TutorialState
import com.genoma.territoryconqueror.tutorial.TutorialStep
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.Confetti
import com.genoma.territoryconqueror.ui.components.CONFETTI_LIFE_MS
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.LivingCharacterImage
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.RaisedButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.blockTouches
import com.genoma.territoryconqueror.ui.components.dimsIn
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.components.popsUp
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/** Where the tutorial's action is on the screen, in pixels. All zero until the first picture. */
data class TutorialSpots(
    val meX: Float = 0f,
    val meY: Float = 0f,
    /** What the words are about: an arrow's tip, the end of the way home, or the player. */
    val spotX: Float = 0f,
    val spotY: Float = 0f,
    /** Pixels per board cell. */
    val scale: Float = 0f,
    /** The player hasn't touched the controls yet. */
    val waiting: Boolean = true,
) {
    companion object {
        /** On the game thread. */
        fun of(match: TutorialMatch) = with(match.guides) { TutorialSpots(meX, meY, spotX, spotY, scale, match.waiting) }
    }
}

/**
 * The tutorial over the page, instead of the HUD: the controls, one line of text close to the action,
 * the ghost hand, Skip, and the card at the end. The arrows on the page itself are the renderer's.
 *
 * Only Skip and the last card can be pressed; every other touch reaches the controls.
 */
@Composable
fun BoxScope.TutorialLayer(
    state: TutorialState,
    spots: State<TutorialSpots>,
    /** Coins paid for finishing it now; null until that is known. */
    reward: Int?,
    characterId: String,
    rivalName: String,
    controlStyle: ControlStyle,
    thumbSide: ThumbSide,
    paused: Boolean,
    onHeading: (Float) -> Unit,
    onSkip: () -> Unit,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
) {
    val finished = state.step == TutorialStep.FINISH
    var thumb by remember { mutableStateOf<Offset?>(null) }
    if (!finished) SteeringArea(controlStyle, thumbSide, onHeading, onTouch = { thumb = it })

    var screen by remember { mutableStateOf(Size.Zero) }
    var skipButton by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { screen = Size(it.size.width.toFloat(), it.size.height.toFloat()) })

    val drawn by remember { derivedStateOf { spots.value.scale > 0f } }
    val waiting by remember { derivedStateOf { spots.value.waiting } }
    val handAt = ghostHandSpot(screen, controlStyle, thumbSide)
    val showHand = !paused && !finished && thumb == null && screen != Size.Zero &&
        (state.cue == TutorialCue.DRAG || (state.hint > 0 && waiting && state.cue != null))
    if (showHand) {
        // Nothing else matters yet: the rest of the screen steps back until the first touch.
        if (state.cue == TutorialCue.DRAG) Spotlight(handAt)
        GhostHand(handAt, state.hint, Modifier.fillMaxSize())
    }

    if (!finished) {
        val line = lineFor(state, rivalName)
        val area = safeArea(screen)
        val thumbReach = with(LocalDensity.current) { THUMB_REACH.toPx() }
        if (!paused && line != null && screen != Size.Zero && drawn) {
            key(line) {
                val place = remember { TextSpot() }
                var moves by remember { mutableIntStateOf(0) }
                key(moves) { // it pops up again wherever it moves to
                    Instruction(line, state) { size ->
                        val now = spots.value
                        // Where the thumb is; before it has touched, where it will probably come down.
                        val steering = thumb ?: handAt.takeIf { controlStyle == ControlStyle.JOYSTICK || showHand }
                        val avoid = listOf(playerBox(now), thumbBox(steering, thumbReach), actionBox(now, state), skipButton)
                        val action = if (state.cue == TutorialCue.DRAG) handAt else Offset(now.spotX, now.spotY)
                        place.at(size, area, clampTo(area, action), avoid).also { moves = place.moves }
                    }
                }
            }
        }
        // At the top, away from the thumb that steers.
        val skipLeft = controlStyle == ControlStyle.JOYSTICK && thumbSide == ThumbSide.RIGHT
        Box(
            Modifier
                .align(if (skipLeft) Alignment.TopStart else Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .onGloballyPositioned { skipButton = it.boundsInRoot() }
                .hudCard(),
        ) {
            SecondaryButton(stringResource(R.string.tutorial_skip), onSkip, NoKeyboardFocus)
        }
    } else {
        ReadyCard(reward, characterId, onPlay, onMenu)
    }
}

/** The one line to read now, or null for none. */
@Composable
private fun lineFor(state: TutorialState, rivalName: String): String? = when (state.cheer) {
    TutorialCheer.CAPTURED -> stringResource(R.string.tutorial_captured, formatPercent(state.gainedPercent))
    TutorialCheer.KNOCKED_OUT -> stringResource(R.string.tutorial_knocked_out, rivalName)
    TutorialCheer.SAFE -> stringResource(R.string.tutorial_safe)
    null -> when (state.cue) {
        TutorialCue.DRAG -> stringResource(R.string.tutorial_drag)
        TutorialCue.LEAVE -> stringResource(R.string.tutorial_leave)
        TutorialCue.RETURN -> stringResource(R.string.tutorial_return)
        TutorialCue.CUT -> stringResource(R.string.tutorial_cut)
        TutorialCue.PROTECT -> stringResource(R.string.tutorial_protect)
        null -> if (state.step == TutorialStep.FINISH) null else stringResource(R.string.tutorial_try_again)
    }
}

/** One line in large letters. [place] finds its top left corner once its size is known. */
@Composable
private fun Instruction(line: String, state: TutorialState, place: (Size) -> Offset) {
    val still = LocalReducedMotion.current
    // Each repeat of the hint gives the words a push.
    val push = remember { Animatable(1f) }
    LaunchedEffect(state.hint) {
        if (state.hint == 0 || still) return@LaunchedEffect
        push.snapTo(0f)
        push.animateTo(1f, tween(2 * Popup.IN_MS, easing = LinearEasing))
    }
    val shape = RoundedCornerShape(18.dp)
    val frame = TcColors.playerInk(0)
    val letters = instructionSize(LocalConfiguration.current.screenHeightDp)
    Text(
        line,
        style = TcType.Title.copy(fontSize = letters.sp, lineHeight = (letters + 4).sp),
        color = if (state.cheer != null) frame else TcColors.TextPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .layout { measurable, constraints ->
                val text = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = constraints.maxWidth * 3 / 4))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val at = place(Size(text.width.toFloat(), text.height.toFloat()))
                    text.place(at.x.toInt(), at.y.toInt())
                }
            }
            .popsUp()
            .graphicsLayer {
                val scale = 1f + 0.18f * bounceWave(push.value).coerceAtLeast(0f)
                scaleX = scale
                scaleY = scale
            }
            .semantics { liveRegion = LiveRegionMode.Polite }
            .hudCard(shape)
            .then(if (state.hint > 0) Modifier.border(3.dp, frame, shape) else Modifier)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

/** Darkens everything but the place to touch. Nothing here takes a touch. */
@Composable
private fun Spotlight(at: Offset) {
    val radius = with(LocalDensity.current) { 170.dp.toPx() }
    val dark = Color.Black.copy(alpha = Look.DIM)
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.radialGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to dark, center = at, radius = radius))
        },
    )
}

/** "You're ready!", the coins if they were earned just now, and the way into a first real match. */
@Composable
private fun BoxScope.ReadyCard(reward: Int?, characterId: String, onPlay: () -> Unit, onMenu: () -> Unit) {
    val still = LocalReducedMotion.current
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (!still) time.animateTo(CONFETTI_LIFE_MS, tween(CONFETTI_LIFE_MS.toInt(), easing = LinearEasing)) }
    Box(Modifier.fillMaxSize().dimsIn().blockTouches())
    Panel(
        Modifier
            .align(Alignment.Center)
            .popsUp()
            .widthIn(max = 420.dp)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        padding = 22.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LivingCharacterImage(characterId, Modifier.size(84.dp), cheering = true)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    stringResource(R.string.tutorial_ready),
                    style = TcType.Display.copy(fontSize = 34.sp, lineHeight = 38.sp),
                    color = TcColors.TextPrimary,
                    modifier = Modifier.semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                )
                if (reward != null && reward > 0) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.popsUp()) {
                        CoinIcon(size = 26.dp)
                        Text(stringResource(R.string.tutorial_reward, formatCoins(reward)), style = TcType.Title, color = TcColors.TextPrimary)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        val play = LocalGameTheme.current.players[2] // the same sunny button as Start on the home screen
        RaisedButton(
            stringResource(R.string.tutorial_play), Glyph.PLAY, onPlay, Color(play.base), Color(play.dark),
            Modifier.fillMaxWidth(),
            height = 76.dp, style = TcType.Title, iconSize = 28.dp,
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.tutorial_menu), onMenu, Modifier.fillMaxWidth(), glyph = Glyph.HOME)
    }
    if (!still) Confetti({ time.value }, Modifier.fillMaxSize())
}

/** Large letters, a little smaller on the smallest phones: there a line has to fit between player and edge. */
internal fun instructionSize(screenHeightDp: Int): Int = if (screenHeightDp < 350) 24 else 28

// --- Where things are, in pixels -------------------------------------------------------------------

@Composable
private fun safeArea(screen: Size): Rect {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    val margin = with(density) { 12.dp.toPx() }
    return Rect(
        insets.getLeft(density, direction) + margin,
        insets.getTop(density) + margin,
        screen.width - insets.getRight(density, direction) - margin,
        screen.height - insets.getBottom(density) - margin,
    )
}

/** The ghost hand presses where a thumb would: low on its side. To swipe anywhere, on the right. */
internal fun ghostHandSpot(screen: Size, controlStyle: ControlStyle, thumbSide: ThumbSide): Offset {
    val left = controlStyle == ControlStyle.JOYSTICK && thumbSide == ThumbSide.LEFT
    return Offset(screen.width * if (left) 0.2f else 0.8f, screen.height * 0.62f)
}

/** The player's character, with a little air around it. */
internal fun playerBox(spots: TutorialSpots): Rect = Rect(Offset(spots.meX, spots.meY), Characters.SIZE * 0.62f * spots.scale)

/** The arrow or the end of the way home. Nothing for the player themselves, who have a box already. */
internal fun actionBox(spots: TutorialSpots, state: TutorialState): Rect =
    if (state.cue == null || state.cue == TutorialCue.DRAG) Rect.Zero else Rect(Offset(spots.spotX, spots.spotY), Look.ARROW * 0.8f * spots.scale)

/** The joystick around the thumb, [reach] pixels to every side. */
internal fun thumbBox(at: Offset?, reach: Float): Rect = if (at == null) Rect.Zero else Rect(at, reach)

/** The joystick is 58 dp to each side, and its pointer a little more. */
internal val THUMB_REACH = 72.dp

internal fun clampTo(area: Rect, at: Offset): Offset =
    Offset(at.x.coerceIn(area.left, maxOf(area.left, area.right)), at.y.coerceIn(area.top, maxOf(area.top, area.bottom)))

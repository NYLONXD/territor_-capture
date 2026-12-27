package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.effects.EffectsConfig.Countdown
import com.genoma.territoryconqueror.effects.EffectsConfig.LastSeconds
import com.genoma.territoryconqueror.effects.EffectsConfig.Ranking
import com.genoma.territoryconqueror.effects.EffectsConfig.Score
import com.genoma.territoryconqueror.game.HudState
import com.genoma.territoryconqueror.game.PlayerHud
import com.genoma.territoryconqueror.game.isLastSeconds
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.Springy
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Minimal HUD floating over the page: your score at the top left, timer, pause and scoreboard at the
 * top right, and the steering: a joystick on the half of the screen under your thumb ([thumbSide]), or
 * the whole screen to swipe on ([controlStyle]). The renderer draws the mini-map at the top centre,
 * between the two.
 */
@Composable
fun BoxScope.GameHud(
    hud: HudState,
    controlStyle: ControlStyle,
    thumbSide: ThumbSide,
    onPause: () -> Unit,
    onHeading: (Float) -> Unit,
) {
    // Under everything else, so the pause button still gets its taps.
    if (!hud.spectating) SteeringArea(controlStyle, thumbSide, onHeading)
    YourScore(
        hud,
        Modifier
            .align(Alignment.TopStart)
            .displayCutoutPadding()
            .padding(start = 20.dp, top = 16.dp)
            .hudCard()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
    Column(
        Modifier
            .align(Alignment.TopEnd)
            .displayCutoutPadding()
            .padding(end = 20.dp, top = 16.dp)
            .width(180.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MatchTimer(hud, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Glyph.PAUSE, "Pause", onPause, NoKeyboardFocus.hudCard(CircleShape), size = 46.dp)
        }
        Spacer(Modifier.height(8.dp))
        Scoreboard(hud.players, Modifier.hudCard().padding(5.dp))
    }
    if (hud.spectating) {
        SpectatorNote(
            Modifier
                .align(Alignment.BottomStart)
                .displayCutoutPadding()
                .padding(start = 20.dp, bottom = 20.dp)
                .widthIn(max = 260.dp)
                .hudCard()
                .padding(16.dp),
        )
    }
}

/**
 * The controls in use: the joystick's half of the screen, or all of it to swipe on.
 * @param onTouch where the thumb is steering, in pixels of the whole screen; null when it lets go.
 */
@Composable
internal fun BoxScope.SteeringArea(controlStyle: ControlStyle, thumbSide: ThumbSide, onHeading: (Float) -> Unit, onTouch: (Offset?) -> Unit = {}) {
    when (controlStyle) {
        ControlStyle.JOYSTICK -> {
            var left by remember { mutableFloatStateOf(0f) }
            JoystickArea(
                Modifier
                    .align(if (thumbSide == ThumbSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .onGloballyPositioned { left = it.positionInParent().x },
                onTouch = { at -> onTouch(at?.let { Offset(it.x + left, it.y) }) },
                onHeadingChange = onHeading,
            )
        }

        ControlStyle.SWIPE -> SwipeArea(Modifier.fillMaxSize(), onTouch, onHeading)
    }
}

/** A see-through card, so text stays readable over any colour on the page. */
@Composable
internal fun Modifier.hudCard(shape: Shape = RoundedCornerShape(18.dp)): Modifier =
    clip(shape).background(TcColors.Surface.copy(alpha = 0.82f))

/** Replaces the joystick once you are out of an online match that the others play on. */
@Composable
private fun SpectatorNote(modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionLabel("Watching")
        Spacer(Modifier.height(6.dp))
        Text(
            "You're out of this match. It plays on until the others finish; leave any time from the menu.",
            style = TcType.Small,
            color = TcColors.TextSecondary,
        )
    }
}

@Composable
private fun YourScore(hud: HudState, modifier: Modifier = Modifier) {
    val me = hud.local
    Column(modifier) {
        SectionLabel("You", color = TcColors.playerInk(me?.id ?: 0)) // the text-safe shade of your colour
        val out = me != null && !me.alive
        val big = TcType.Number.copy(fontSize = 26.sp, lineHeight = 30.sp)
        if (out) {
            Text("Out", style = big, color = TcColors.TextMuted, maxLines = 1)
        } else {
            ScoreNumber(me?.percent ?: 0f, big)
        }
        Text(
            when {
                out && hud.eliminatedBy != null -> "Taken down by ${hud.eliminatedBy}"
                else -> "${formatPercent(hud.capturedPercent)} captured so far"
            },
            style = TcType.Small,
            color = TcColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Your share of the page: counts to its new value, and bounces when you capture land. */
@Composable
private fun ScoreNumber(percent: Float, style: TextStyle) {
    val still = LocalReducedMotion.current
    val shown = remember { Animatable(percent) }
    val bounce = remember { Animatable(1f) } // 0 = just captured, 1 = at rest
    var height by remember { mutableFloatStateOf(0f) }
    var last by remember { mutableFloatStateOf(percent) }
    val scope = rememberCoroutineScope() // the bounce goes on while the number moves again
    LaunchedEffect(percent) {
        val gain = percent - last
        val fresh = last <= 0f // a new match: the starting territory is not a capture
        last = percent
        if (still || fresh) {
            shown.snapTo(percent)
            return@LaunchedEffect
        }
        if (gain >= Capture.MIN_PERCENT) {
            height = EffectsConfig.between(Score.BOUNCE_SMALL, Score.BOUNCE_BIG, Capture.strength(gain))
            scope.launch {
                bounce.snapTo(0f)
                bounce.animateTo(1f, tween(Score.BOUNCE_MS, easing = LinearEasing))
            }
        }
        shown.animateTo(percent, tween(Score.COUNT_MS))
    }
    Text(
        formatPercent(shown.value),
        style = style,
        color = TcColors.TextPrimary,
        maxLines = 1,
        modifier = Modifier.graphicsLayer {
            val scale = 1f + height * bounceWave(bounce.value)
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0.5f) // grows to the right, where there is room
        },
    )
}

/** Up, a little too far down, and settled: 0 at both ends, 1 at the top. */
internal fun bounceWave(t: Float): Float = 1.4f * sin(t * 3f * PI.toFloat()) * (1f - t) * (1f - t)

/** The time left. In the last seconds it jumps and the card flushes red, once a second. */
@Composable
private fun MatchTimer(hud: HudState, modifier: Modifier = Modifier) {
    val seconds = hud.secondsRemaining
    val urgent = isLastSeconds(hud.phase, seconds)
    val still = LocalReducedMotion.current
    val beat = remember { Animatable(0f) } // 1 as the second changes, then back to 0
    LaunchedEffect(urgent, seconds, still) {
        beat.snapTo(if (urgent && !still) 1f else 0f)
        beat.animateTo(0f, tween(LastSeconds.PULSE_MS))
    }
    val red = TcColors.Warning
    Column(
        modifier
            .hudCard()
            .drawBehind { if (urgent) drawRect(red.copy(alpha = LastSeconds.RED + LastSeconds.RED_BEAT * beat.value)) }
            .padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        SectionLabel("Time")
        Text(
            String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60),
            style = TcType.Timer,
            color = if (urgent) red else TcColors.TextPrimary,
            maxLines = 1,
            modifier = Modifier.graphicsLayer {
                val scale = 1f + LastSeconds.GROWTH * beat.value
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
        )
    }
}

/**
 * Everyone, best first, so the order itself tells you where you stand. When players change places
 * their rows slide past each other.
 */
@Composable
private fun Scoreboard(players: List<PlayerHud>, modifier: Modifier = Modifier) {
    if (players.isEmpty()) return
    val order = ranking(players)
    val best = players.maxOf { it.percent }.takeIf { it > 0f } ?: 1f
    val still = LocalReducedMotion.current
    val density = LocalDensity.current
    val rowHeight = max(ROW_HEIGHT, with(density) { TcType.BodyStrong.lineHeight.toDp() } + 6.dp) // room for large fonts
    val step = with(density) { (rowHeight + ROW_GAP).toPx() }
    Box(modifier.fillMaxWidth().height(rowHeight * players.size + ROW_GAP * (players.size - 1))) {
        // Always in the same order here, so each row keeps its place in the tree; only its offset moves.
        for (p in players) {
            key(p.id) {
                val rank = order.indexOf(p.id)
                val place = animateFloatAsState(rank.toFloat(), if (still) snap() else tween(Ranking.SLIDE_MS), label = "place")
                ScoreRow(
                    p,
                    rank + 1,
                    share = if (p.alive) (p.percent / best).coerceIn(0f, 1f) else 0f,
                    Modifier
                        .zIndex(if (p.isLocal) 1f else 0f) // your row passes over the others
                        .offset { IntOffset(0, (place.value * step).roundToInt()) }
                        .height(rowHeight),
                )
            }
        }
    }
}

/** The players' ids, best first: those still in the match, then those who are out. */
internal fun ranking(players: List<PlayerHud>): List<Int> =
    players.sortedWith(compareByDescending<PlayerHud> { it.alive }.thenByDescending { it.percent }).map { it.id }

/** One player: their name over a bar in their colour. Yours is brighter and has a frame. */
@Composable
private fun ScoreRow(player: PlayerHud, rank: Int, share: Float, modifier: Modifier) {
    val color = Color(player.color)
    val bar = animateFloatAsState(share, tween(Ranking.BAR_MS), label = "scoreBar")
    val track = TcColors.Tint.copy(alpha = 0.05f)
    val fill = color.copy(alpha = if (player.isLocal) 0.38f else 0.2f)
    val score = if (player.alive) formatPercent(player.percent) else "OUT"
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (player.alive) 1f else 0.45f)
            .clip(RowShape)
            .drawBehind {
                drawRect(track)
                drawRect(fill, size = Size(size.width * bar.value, size.height))
            }
            .then(if (player.isLocal) Modifier.border(1.5.dp, color, RowShape) else Modifier)
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics { contentDescription = "$rank. ${player.name}, ${if (player.alive) score else "out"}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CharacterImage(player.characterId, Modifier.size(20.dp), player.id)
        Spacer(Modifier.width(6.dp))
        Text(
            player.name,
            style = TcType.BodyStrong,
            color = if (player.isLocal) TcColors.TextPrimary else TcColors.TextSecondary,
            textDecoration = if (player.alive) null else TextDecoration.LineThrough,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Text(score, style = TcType.Number.copy(fontSize = 14.sp), color = if (player.alive) TcColors.TextPrimary else TcColors.TextMuted, maxLines = 1)
    }
}

private val ROW_HEIGHT = 27.dp
private val ROW_GAP = 4.dp
private val RowShape = RoundedCornerShape(11.dp)

/** "3, 2, 1, GO!" popping up over the board, with a line at the bottom on how to steer. */
@Composable
fun BoxScope.CountdownOverlay(hud: HudState, controlStyle: ControlStyle, thumbSide: ThumbSide) {
    val label = when {
        hud.phase == MatchPhase.COUNTDOWN && hud.countdown > 0 -> hud.countdown.toString()
        hud.showGo -> GO
        else -> null
    }
    val still = LocalReducedMotion.current
    AnimatedContent(
        targetState = label,
        transitionSpec = {
            val enter = fadeIn(tween(Countdown.POP_MS / 3))
            val exit = fadeOut(tween(Countdown.OUT_MS))
            if (still) {
                enter togetherWith exit
            } else {
                (enter + scaleIn(tween(Countdown.POP_MS, easing = Springy), initialScale = Countdown.START_SCALE) togetherWith
                    (exit + scaleOut(tween(Countdown.OUT_MS), targetScale = 1.5f)))
                    .using(SizeTransform(clip = false)) // let the scaled-up digit overflow its bounds
            }
        },
        contentAlignment = Alignment.Center,
        modifier = Modifier.align(Alignment.Center).offset(y = (-84).dp), // above the player, not on top of them
        label = "countdown",
    ) { text ->
        if (text != null) {
            Text(
                text,
                style = TcType.Hero.copy(fontSize = 96.sp, lineHeight = 100.sp),
                color = if (text == GO) TcColors.playerInk(0) else TcColors.TextPrimary,
            )
        }
    }
    // The controls are hidden until you touch: say where they are.
    AnimatedVisibility(
        visible = hud.phase == MatchPhase.COUNTDOWN && hud.countdown > 0,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(200)),
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
    ) {
        Text(
            steeringHint(controlStyle, thumbSide),
            style = TcType.BodyStrong,
            color = TcColors.TextPrimary,
            modifier = Modifier.hudCard().padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

private const val GO = "GO!"

internal fun steeringHint(controlStyle: ControlStyle, thumbSide: ThumbSide): String = when (controlStyle) {
    ControlStyle.JOYSTICK -> "Touch the ${if (thumbSide == ThumbSide.LEFT) "left" else "right"} side and drag to steer"
    ControlStyle.SWIPE -> "Swipe anywhere to steer"
}

internal fun formatPercent(value: Float): String = String.format(Locale.US, "%.1f%%", value)

/**
 * For the HUD's Pause button (and the tutorial's Skip). Esc, P and Start pause from a keyboard or gamepad, so the button never
 * takes keyboard focus: closing a menu would otherwise land focus there and leave its ring showing
 * during play. Touch and screen readers still reach it.
 */
internal val NoKeyboardFocus = Modifier.focusProperties { canFocus = false }

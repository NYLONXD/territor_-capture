package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.effects.EffectsConfig
import com.genoma.territoryconqueror.effects.EffectsConfig.Capture
import com.genoma.territoryconqueror.effects.EffectsConfig.Score
import com.genoma.territoryconqueror.game.HudState
import com.genoma.territoryconqueror.game.PlayerHud
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CircleIconButton
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Minimal HUD floating over the page: your score at the top left, timer, pause and scoreboard at the
 * top right, and the steering: a joystick on the left half of the screen, or the whole screen to
 * swipe on ([controlStyle]). The renderer draws the mini-map at the top centre, between the two.
 */
@Composable
fun BoxScope.GameHud(
    hud: HudState,
    controlStyle: ControlStyle,
    onPause: () -> Unit,
    onHeading: (Float) -> Unit,
) {
    // Under everything else, so the pause button still gets its taps.
    if (!hud.spectating) {
        when (controlStyle) {
            ControlStyle.JOYSTICK ->
                JoystickArea(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(0.5f), onHeading)

            ControlStyle.SWIPE -> {
                SwipeArea(Modifier.fillMaxSize(), onHeading)
                // There is nothing to see until you touch: say so while the countdown runs.
                if (hud.phase == MatchPhase.COUNTDOWN) {
                    Text(
                        "Swipe anywhere to steer",
                        style = TcType.BodyStrong,
                        color = TcColors.TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                            .hudCard()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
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
            .width(188.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MatchTimer(hud, Modifier.weight(1f).hudCard().padding(horizontal = 16.dp, vertical = 6.dp))
            Spacer(Modifier.width(10.dp))
            CircleIconButton(Glyph.PAUSE, "Pause", onPause, NoKeyboardFocus.hudCard(CircleShape), size = 46.dp)
        }
        Spacer(Modifier.height(10.dp))
        Scoreboard(hud.players, Modifier.hudCard().padding(horizontal = 14.dp, vertical = 12.dp))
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

@Composable
private fun MatchTimer(hud: HudState, modifier: Modifier = Modifier) {
    val seconds = hud.secondsRemaining
    val urgent = hud.phase == MatchPhase.PLAYING && seconds <= 10
    val pulse = if (urgent) {
        val transition = rememberInfiniteTransition(label = "timer")
        val a by transition.animateFloat(1f, 0.45f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "timerPulse")
        a
    } else {
        1f
    }
    Column(modifier) {
        SectionLabel("Time")
        Text(
            String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60),
            style = TcType.Timer,
            color = if (urgent) TcColors.Warning else TcColors.TextPrimary,
            modifier = Modifier.alpha(pulse),
        )
    }
}

@Composable
private fun Scoreboard(players: List<PlayerHud>, modifier: Modifier = Modifier) {
    val leader = players.maxOfOrNull { it.percent }?.takeIf { it > 0f } ?: 1f
    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        // Best first, so the order itself tells you where you stand.
        for (p in players.sortedWith(compareByDescending<PlayerHud> { it.alive }.thenByDescending { it.percent })) ScoreRow(p, leader)
    }
}

@Composable
private fun ScoreRow(player: PlayerHud, leaderPercent: Float) {
    val color = Color(player.color)
    val fraction by animateFloatAsState(
        targetValue = if (player.alive) (player.percent / leaderPercent).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(350),
        label = "scoreBar",
    )
    Column(Modifier.fillMaxWidth().alpha(if (player.alive) 1f else 0.4f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CharacterImage(player.characterId, Modifier.size(24.dp), player.id)
            Spacer(Modifier.width(8.dp))
            Text(
                player.name,
                style = TcType.BodyStrong,
                color = if (player.isLocal) TcColors.TextPrimary else TcColors.TextSecondary,
                textDecoration = if (player.alive) null else TextDecoration.LineThrough,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(
                if (player.alive) formatPercent(player.percent) else "OUT",
                style = TcType.Number,
                color = if (player.alive) TcColors.TextPrimary else TcColors.TextMuted,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(TcColors.Tint.copy(alpha = 0.08f)),
        ) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

/** "3, 2, 1, GO" centred over the board, with a hint on how to steer. */
@Composable
fun BoxScope.CountdownOverlay(hud: HudState) {
    val label = when {
        hud.phase == MatchPhase.COUNTDOWN && hud.countdown > 0 -> hud.countdown.toString()
        hud.showGo -> "GO"
        else -> null
    }
    AnimatedContent(
        targetState = label,
        transitionSpec = {
            ((fadeIn(tween(160)) + scaleIn(tween(260), initialScale = 1.6f)) togetherWith
                (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.7f)))
                .using(SizeTransform(clip = false)) // let the scaled-up digit overflow its bounds
        },
        modifier = Modifier.align(Alignment.Center).offset(y = (-84).dp), // above the player, not on top of them
        label = "countdown",
    ) { text ->
        if (text != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text,
                    style = TcType.Hero.copy(fontSize = 96.sp, lineHeight = 100.sp),
                    color = if (text == "GO") TcColors.playerInk(0) else TcColors.TextPrimary,
                )
                if (hud.phase == MatchPhase.COUNTDOWN) {
                    Text(
                        "Drag on the left side to steer, in any direction",
                        style = TcType.BodyStrong,
                        color = TcColors.TextPrimary,
                        modifier = Modifier.hudCard().padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

internal fun formatPercent(value: Float): String = String.format(Locale.US, "%.1f%%", value)

/**
 * For the HUD's Pause button. Esc, P and Start pause from a keyboard or gamepad, so the button never
 * takes keyboard focus: closing a menu would otherwise land focus there and leave its ring showing
 * during play. Touch and screen readers still reach it.
 */
private val NoKeyboardFocus = Modifier.focusProperties { canFocus = false }

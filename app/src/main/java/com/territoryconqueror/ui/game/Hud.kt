package com.territoryconqueror.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.territoryconqueror.core.layout.BoardLayout
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.MatchPhase
import com.territoryconqueror.game.HudState
import com.territoryconqueror.game.PlayerHud
import com.territoryconqueror.ui.components.CircleIconButton
import com.territoryconqueror.ui.components.Glyph
import com.territoryconqueror.ui.components.SectionLabel
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType
import java.util.Locale

/**
 * Minimal HUD around the board. Landscape: your score and the joystick on the left, timer, pause
 * and scoreboard on the right. Portrait (large screens only): HUD on top, joystick at the bottom.
 */
@Composable
fun BoxScope.GameHud(
    layout: BoardLayout,
    hud: HudState,
    onPause: () -> Unit,
    onDirection: (Direction?) -> Unit,
) {
    val density = LocalDensity.current
    if (layout.isLandscape) {
        val panelWidth = with(density) { layout.left.toDp() }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(panelWidth),
        ) {
            if (hud.spectating) {
                SpectatorNote(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = 16.dp, bottom = 28.dp))
            } else {
                JoystickArea(Modifier.fillMaxSize(), onDirection)
            }
            YourScore(
                hud,
                Modifier
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                    .padding(start = 24.dp, top = 22.dp),
            )
        }
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(panelWidth)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .padding(horizontal = 22.dp, vertical = 20.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MatchTimer(hud, Modifier.weight(1f))
                CircleIconButton(Glyph.PAUSE, "Pause", onPause, NoKeyboardFocus, size = 46.dp)
            }
            Spacer(Modifier.height(22.dp))
            SectionLabel("Territory")
            Spacer(Modifier.height(10.dp))
            Scoreboard(hud.players)
        }
    } else {
        val topHeight = with(density) { layout.top.toDp() }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topHeight)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                YourScore(hud, Modifier.weight(1f))
                MatchTimer(hud, Modifier.padding(end = 16.dp))
                CircleIconButton(Glyph.PAUSE, "Pause", onPause, NoKeyboardFocus, size = 46.dp)
            }
            Spacer(Modifier.height(12.dp))
            Scoreboard(hud.players)
        }
        if (hud.spectating) {
            SpectatorNote(Modifier.align(Alignment.BottomCenter).padding(horizontal = 32.dp, vertical = 40.dp))
        } else {
            JoystickArea(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(topHeight),
                onDirection,
            )
        }
    }
}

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
        Text(
            if (out) "Out" else formatPercent(me?.percent ?: 0f),
            style = TcType.Display,
            color = if (out) TcColors.TextMuted else TcColors.TextPrimary,
            maxLines = 1,
        )
        Text(
            when {
                out && hud.eliminatedBy != null -> "Taken down by ${hud.eliminatedBy}"
                else -> "${hud.capturedCells} cells captured"
            },
            style = TcType.Small,
            color = TcColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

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
private fun Scoreboard(players: List<PlayerHud>) {
    val leader = players.maxOfOrNull { it.percent }?.takeIf { it > 0f } ?: 1f
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (p in players) ScoreRow(p, leader)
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
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(10.dp))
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
        Spacer(Modifier.height(7.dp))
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
        modifier = Modifier.align(Alignment.Center),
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
                        "Drag on the left side to steer",
                        style = TcType.BodyStrong,
                        color = TcColors.TextSecondary,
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

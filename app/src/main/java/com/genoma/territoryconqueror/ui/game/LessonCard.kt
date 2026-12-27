package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.effects.EffectsConfig.Popup
import com.genoma.territoryconqueror.game.LessonStep
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.Springy
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * The first match's lesson: what to do next, in one line at the bottom of the screen. Touches on the
 * words go through to the controls; only Skip can be pressed, and it stays clear of the thumb that steers.
 */
@Composable
fun BoxScope.LessonCard(step: LessonStep?, controlStyle: ControlStyle, thumbSide: ThumbSide, onSkip: () -> Unit) {
    val still = LocalReducedMotion.current
    AnimatedContent(
        targetState = step,
        transitionSpec = {
            val enter = fadeIn(tween(Popup.IN_MS / 2))
            val exit = fadeOut(tween(Popup.OUT_MS))
            if (still) {
                enter togetherWith exit
            } else {
                (enter + scaleIn(tween(Popup.IN_MS, easing = Springy), initialScale = Popup.START_SCALE) togetherWith exit)
                    .using(SizeTransform(clip = false))
            }
        },
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
        label = "lesson",
    ) { current ->
        if (current == null) return@AnimatedContent
        val skipFirst = controlStyle == ControlStyle.JOYSTICK && thumbSide == ThumbSide.RIGHT
        Row(
            Modifier.hudCard().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val skip = @Composable { if (current != LessonStep.DONE) SecondaryButton("Skip", onSkip, NoKeyboardFocus) }
            if (skipFirst) skip()
            StepBadge(current)
            Column(
                Modifier
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                    .widthIn(max = 300.dp)
                    .padding(vertical = 4.dp),
            ) {
                val (title, body) = lessonText(current, steeringHint(controlStyle, thumbSide))
                Text(title, style = TcType.Heading, color = TcColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(body, style = TcType.Small, color = TcColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!skipFirst) skip()
        }
    }
}

/** 1, 2, 3, and a tick at the end, in your own colour. */
@Composable
private fun StepBadge(step: LessonStep) {
    val color = TcColors.Human
    Box(Modifier.size(32.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        if (step == LessonStep.DONE) {
            GlyphIcon(Glyph.CHECK, TcColors.contentOn(color), size = 18.dp)
        } else {
            Text("${step.ordinal + 1}", style = TcType.Heading, color = TcColors.contentOn(color))
        }
    }
}

/** The title and the line under it. [steering] says how to steer with the controls in use. */
internal fun lessonText(step: LessonStep, steering: String): Pair<String, String> = when (step) {
    LessonStep.LEAVE -> "Leave your land" to "$steering."
    LessonStep.LOOP -> "Draw a loop" to "Turn in a wide curve, and don't cross your own line."
    LessonStep.RETURN -> "Return home" to "Get back to your land: everything you circle becomes yours."
    LessonStep.DONE -> "That land is yours!" to "Cross a rival's line to take them out, and guard your own."
}

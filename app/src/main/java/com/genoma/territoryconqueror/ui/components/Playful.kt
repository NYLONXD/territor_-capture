package com.genoma.territoryconqueror.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import com.genoma.territoryconqueror.effects.EffectsConfig.Buttons
import com.genoma.territoryconqueror.effects.EffectsConfig.HomeCharacter
import com.genoma.territoryconqueror.effects.EffectsConfig.Popup
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.Springy
import com.genoma.territoryconqueror.ui.theme.TcColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * How a button gives under the finger: pressed flat and a little wider, then springing back. However
 * quick the tap, the squash is always seen. With reduced motion it only gets a little smaller.
 *
 * @param amount less than 1 for big cards, where the same share would be a lot.
 */
@Composable
internal fun Modifier.squash(interaction: InteractionSource, amount: Float = 1f): Modifier {
    val still = LocalReducedMotion.current
    val press = remember { Animatable(0f) } // 1 = pressed flat; a little below 0 while it springs back
    LaunchedEffect(interaction, still) {
        var motion: Job? = null
        interaction.interactions.collect { event ->
            when (event) {
                is PressInteraction.Press -> {
                    motion?.cancel()
                    motion = launch { press.animateTo(1f, tween(Buttons.PRESS_MS)) }
                }

                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    val down = motion
                    motion = launch {
                        down?.join() // all the way down first
                        press.animateTo(0f, if (still) tween(Buttons.PRESS_MS) else spring(Buttons.DAMPING, Buttons.STIFFNESS))
                    }
                }
            }
        }
    }
    return graphicsLayer {
        val p = press.value * amount
        scaleX = 1f + p * if (still) -Buttons.SHRINK else Buttons.WIDER
        scaleY = 1f - p * if (still) Buttons.SHRINK else Buttons.FLATTER
    }
}

/** A popup's card popping up as soon as it appears. With reduced motion it fades in. */
@Composable
internal fun Modifier.popsUp(): Modifier {
    val still = LocalReducedMotion.current
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(Popup.IN_MS, easing = LinearEasing)) }
    return graphicsLayer {
        alpha = (shown.value * 2f).coerceAtMost(1f)
        val scale = if (still) 1f else Popup.START_SCALE + (1f - Popup.START_SCALE) * Springy.transform(shown.value)
        scaleX = scale
        scaleY = scale
    }
}

/** The screen behind a popup, quickly getting dark. */
@Composable
internal fun Modifier.dimsIn(): Modifier {
    val color = TcColors.Scrim
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(Popup.IN_MS / 2)) }
    return drawBehind { drawRect(color, alpha = shown.value) }
}

/** What a character does when you poke it: these take turns. */
internal enum class Reaction {
    JUMP, WIGGLE, FLIP;

    /** How high it is, from 0 (standing) to 1, at [t] (0 to 1) of the reaction. */
    fun lift(t: Float): Float = when (this) {
        JUMP -> abs(sin(2 * PI.toFloat() * t)) * (1f - 0.6f * t) // a big hop and a small one
        WIGGLE -> 0.25f * abs(sin(4 * PI.toFloat() * t))
        FLIP -> sin(PI.toFloat() * t)
    }

    /** How far it is turned, in degrees. Upright again at the end. */
    fun tilt(t: Float): Float = when (this) {
        JUMP -> 0f
        WIGGLE -> HomeCharacter.WIGGLE_DEGREES * sin(6 * PI.toFloat() * t) * (1f - t)
        FLIP -> 360f * t * t * (3f - 2f * t)
    }

    companion object {
        /** The reaction to poke number [n], counting from 1. */
        fun to(n: Int): Reaction = entries[(n - 1).mod(entries.size)]
    }
}

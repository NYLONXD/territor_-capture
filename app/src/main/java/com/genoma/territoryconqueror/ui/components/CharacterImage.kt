package com.genoma.territoryconqueror.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.genoma.territoryconqueror.character.LocalCharacters
import com.genoma.territoryconqueror.effects.EffectsConfig.HomeCharacter
import com.genoma.territoryconqueror.theme.PlayerShades
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** A character in the colours of player [playerId] (0 = you) in the current theme. */
@Composable
fun CharacterImage(
    characterId: String,
    modifier: Modifier = Modifier,
    playerId: Int = 0,
    shades: PlayerShades = LocalGameTheme.current.players[playerId],
) {
    val library = LocalCharacters.current
    val sprite = remember(library, characterId) { library.sprite(characterId) }
    Canvas(modifier) {
        drawIntoCanvas { sprite.draw(it.nativeCanvas, size.width / 2, size.height / 2, size.minDimension * FIT, shades) }
    }
}

/**
 * The same, alive: it sways, looks around and blinks. For large pictures on the menus. Give characters
 * side by side a different [phase] (0..1), so they don't move in step. With reduced motion they stand
 * still, and only their eyes smile.
 *
 * @param pokes how often it was tapped: with every tap it jumps, wiggles or flips over, smiling.
 * @param cheering it just won: it smiles and hops for joy.
 */
@Composable
fun LivingCharacterImage(
    characterId: String,
    modifier: Modifier = Modifier,
    playerId: Int = 0,
    phase: Float = 0f,
    pokes: Int = 0,
    cheering: Boolean = false,
) {
    val library = LocalCharacters.current
    val sprite = remember(library, characterId) { library.sprite(characterId) }
    val shades = LocalGameTheme.current.players[playerId]
    val reaction = remember { Animatable(1f) } // 0 as it is tapped, 1 = over
    LaunchedEffect(pokes) {
        if (pokes == 0) return@LaunchedEffect
        reaction.snapTo(0f)
        reaction.animateTo(1f, tween(HomeCharacter.REACTION_MS, easing = LinearEasing))
    }
    if (LocalReducedMotion.current) {
        Canvas(modifier) {
            val happy = cheering || reaction.value < 1f
            drawIntoCanvas { sprite.draw(it.nativeCanvas, size.width / 2, size.height / 2, size.minDimension * FIT, shades, happy = happy) }
        }
        return
    }
    val time: State<Float> = rememberInfiniteTransition(label = "character").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(IDLE_LOOP_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "characterTime",
    )
    Canvas(modifier) {
        val turn = ((time.value + phase) * 2 * PI).toFloat() // once around per loop: every motion below repeats seamlessly
        // Ten little hops per loop, or more and higher ones for joy.
        val hop = if (cheering) abs(sin(turn * HomeCharacter.CHEER_HOPS / 2f)) * HomeCharacter.CHEER_HOP else abs(sin(turn * 5)) * 0.045f
        val r = reaction.value
        val reacting = r < 1f
        val move = Reaction.to(pokes)
        val jump = if (reacting) move.lift(r) * HomeCharacter.JUMP else 0f
        val roll = if (reacting) move.tilt(r) else 0f
        // Glances left, at you, right, at you...
        val glance = sin(turn * 2)
        val heading = when {
            sprite.turns -> -0.6f + glance * 0.2f + roll * PI.toFloat() / 180f // seen from above, it spins round
            cheering || reacting -> Float.NaN // looks at you
            glance > 0.55f -> -0.35f
            glance < -0.55f -> (PI + 0.35).toFloat()
            else -> Float.NaN
        }
        val blink = sin(turn * 7 + 1.3f)
        drawIntoCanvas {
            sprite.draw(
                it.nativeCanvas,
                cx = size.width / 2,
                cy = size.height / 2 - (hop + jump) * size.minDimension,
                size = size.minDimension * FIT,
                shades = shades,
                heading = heading,
                tilt = sin(turn * 5) * 4f + roll,
                openEyes = if (blink > 0.985f) 0.1f else 1f,
                happy = cheering || reacting,
            )
        }
    }
}

/** Leaves room for the white edge, which reaches a little beyond the art's square. */
private const val FIT = 0.88f
private const val IDLE_LOOP_MS = 9000

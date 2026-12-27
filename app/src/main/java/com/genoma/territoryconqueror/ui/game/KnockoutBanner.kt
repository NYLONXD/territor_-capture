package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.effects.EffectsConfig.Banner
import com.genoma.territoryconqueror.game.KnockoutNotice
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * "You got Ember!" or "You're out!", popping up for a moment just below the middle of the screen:
 * clear of your character, the mini-map and the joystick. Touches pass through it.
 */
@Composable
fun BoxScope.KnockoutBanner(notice: KnockoutNotice?) {
    var shown by remember { mutableStateOf<KnockoutNotice?>(null) }
    LaunchedEffect(notice) {
        shown = notice
        if (notice != null) {
            delay(if (notice is KnockoutNotice.YouAreOut) Banner.YOU_ARE_OUT_MS else Banner.YOU_GOT_ONE_MS)
            shown = null
        }
    }
    val still = LocalReducedMotion.current
    AnimatedContent(
        targetState = shown,
        transitionSpec = {
            val enter = fadeIn(tween(Banner.IN_MS / 2))
            val exit = fadeOut(tween(Banner.OUT_MS))
            if (still) {
                enter togetherWith exit
            } else {
                (enter + scaleIn(tween(Banner.IN_MS, easing = Springy), initialScale = 0.5f) togetherWith
                    (exit + scaleOut(tween(Banner.OUT_MS), targetScale = 0.85f)))
                    .using(SizeTransform(clip = false)) // it shoots a little past its size
            }
        },
        contentAlignment = Alignment.Center,
        modifier = Modifier.align(Alignment.Center).offset(y = Banner.BELOW_CENTRE_DP.dp),
        label = "knockout",
    ) { current ->
        when (current) {
            null -> Box(Modifier)
            is KnockoutNotice.YouGot -> YouGot(current.rivals)
            is KnockoutNotice.YouAreOut -> YouAreOut(current.how)
        }
    }
}

@Composable
private fun YouGot(rivals: List<KnockoutNotice.Rival>) {
    Row(
        Modifier
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .widthIn(max = 460.dp)
            .hudCard()
            .padding(start = 12.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (rival in rivals) CharacterImage(rival.characterId, Modifier.size(38.dp), rival.id)
        Spacer(Modifier.width(8.dp))
        Text(
            buildAnnotatedString {
                append("You got ")
                rivals.forEachIndexed { i, rival ->
                    if (i > 0) append(if (i == rivals.lastIndex) " and " else ", ")
                    withStyle(SpanStyle(color = TcColors.playerInk(rival.id))) { append(rival.name) }
                }
                append("!")
            },
            style = TcType.Title,
            color = TcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun YouAreOut(how: String?) {
    Column(
        Modifier
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .widthIn(max = 460.dp)
            .hudCard()
            .padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("You're out!", style = TcType.Display, color = TcColors.TextPrimary, maxLines = 1)
        if (how != null) {
            Text(how, style = TcType.BodyStrong, color = TcColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Shoots a little past the end and comes back. */
private val Springy = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

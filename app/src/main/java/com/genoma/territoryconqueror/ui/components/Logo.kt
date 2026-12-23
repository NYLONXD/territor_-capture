package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.theme.PlayerShades
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme

/**
 * The Scribblands mark: a patch of land, a trail that leaves it and swings around, and the
 * player about to close the loop. The land to be won shines through inside.
 */
@Composable
fun LogoMark(modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val you = LocalGameTheme.current.players[0]
    Canvas(modifier.size(size)) {
        scale(this.size.width / 100f, this.size.width / 100f, pivot = Offset.Zero) { // drawn on 100 x 100
            drawPath(smoothPath(LOGO_PRIZE, closed = true), Color(you.base).copy(alpha = 0.22f))
            val land = smoothPath(LOGO_LAND, closed = true)
            translate(0f, 5f) { drawPath(land, Color(you.dark)) }
            drawPath(land, Color(you.base))
            val trail = smoothPath(LOGO_TRAIL, closed = false)
            drawPath(trail, Color(you.base), style = Stroke(13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(trail, Color(you.light), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPlayerHead(you, LOGO_TRAIL.last(), radius = 15f, looking = Offset(-1f, 0.6f))
        }
    }
}

// On a 100 x 100 canvas. Also drawn, animated, by LoadingMark.
internal val LOGO_LAND = listOf(Offset(4f, 60f), Offset(16f, 42f), Offset(36f, 48f), Offset(58f, 66f), Offset(60f, 84f), Offset(36f, 92f), Offset(12f, 84f))
internal val LOGO_TRAIL = listOf(Offset(28f, 46f), Offset(30f, 22f), Offset(52f, 10f), Offset(76f, 20f), Offset(84f, 44f), Offset(76f, 64f))
internal val LOGO_PRIZE = listOf(Offset(28f, 46f), Offset(30f, 22f), Offset(52f, 10f), Offset(76f, 20f), Offset(84f, 44f), Offset(76f, 64f), Offset(56f, 72f))

/**
 * The game's name in its own rounded font, every letter in the next of the theme's four player
 * colours. A darker edge in the same colour lifts the letters off any background.
 */
@Composable
fun Wordmark(modifier: Modifier = Modifier, scale: Float = 1f) {
    val players = LocalGameTheme.current.players
    fun letters(color: (PlayerShades) -> Int) = buildAnnotatedString {
        NAME.forEachIndexed { i, letter ->
            withStyle(SpanStyle(color = Color(color(players[i % players.size])))) { append(letter) }
        }
    }
    val style = TextStyle(fontFamily = LogoFont, fontWeight = FontWeight.Bold, fontSize = 46.sp * scale, lineHeight = 52.sp * scale, letterSpacing = 1.sp * scale)
    val edge = with(LocalDensity.current) { (5.dp * scale).toPx() }
    Box(modifier.clearAndSetSemantics { contentDescription = NAME }) {
        Text(
            letters { it.dark },
            Modifier.offset(y = 2.dp * scale),
            style = style.copy(drawStyle = Stroke(edge, join = StrokeJoin.Round)),
            maxLines = 1,
            softWrap = false,
        )
        Text(letters { it.base }, style = style, maxLines = 1, softWrap = false)
    }
}

private const val NAME = "Scribblands"

/** Fredoka (SIL Open Font License, see assets/licenses). One file holds every weight. */
@OptIn(ExperimentalTextApi::class)
private val LogoFont = FontFamily(
    Font(R.font.fredoka, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

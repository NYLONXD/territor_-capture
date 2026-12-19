package com.genoma.territoryconqueror.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme

/**
 * The bottom of the home screen: a hill of your own land, curving up to the middle. Your character
 * stands on top of it, and the big buttons sit on it.
 *
 * @param rise how much higher the middle is than the sides.
 */
@Composable
fun HomeHill(rise: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val you = LocalGameTheme.current.players[0]
    val land = Color(you.land)
    val rim = Color(you.base)
    val edge = Color(you.dark)
    Box(
        modifier
            .drawBehind {
                // Like land on the page, the hill is thick paper: its darker edge shows above it here.
                translate(top = -5.dp.toPx()) { drawPath(hill(rise.toPx(), closed = true), edge) }
                drawPath(hill(rise.toPx(), closed = true), land)
                drawPath(hill(rise.toPx(), closed = false), rim, style = Stroke(3.dp.toPx()))
            }
            .pointerInput(Unit) {}, // nothing behind the hill can be tapped through it
        content = content,
    )
}

/** The curve from side to side; [closed] adds the area below it. */
private fun DrawScope.hill(rise: Float, closed: Boolean): Path = Path().apply {
    val overhang = size.width * 0.04f // the ends of the outline stay off screen
    moveTo(-overhang, rise * 1.1f)
    cubicTo(size.width * 0.28f, rise * 0.75f, size.width * 0.34f, 0f, size.width * 0.5f, 0f)
    cubicTo(size.width * 0.66f, 0f, size.width * 0.72f, rise * 0.75f, size.width + overhang, rise * 1.1f)
    if (closed) {
        lineTo(size.width + overhang, size.height * 1.1f)
        lineTo(-overhang, size.height * 1.1f)
        close()
    }
}

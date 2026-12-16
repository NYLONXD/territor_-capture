package com.territoryconqueror.ui.instructions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.territoryconqueror.ui.components.Glyph
import com.territoryconqueror.ui.components.Panel
import com.territoryconqueror.ui.components.PrimaryButton
import com.territoryconqueror.ui.components.SectionLabel
import com.territoryconqueror.ui.home.ScreenHeader
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

@Composable
fun InstructionsScreen(onBack: () -> Unit, onPlay: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 24.dp),
    ) {
        ScreenHeader("How to play", onBack)
        Spacer(Modifier.height(22.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            for (step in STEPS) StepCard(step)
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Winning")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Hold the largest territory when the clock runs out, or eliminate every rival for an " +
                        "early victory. Touching your own trail wipes it (nothing captured), so plan your loops. " +
                        "Turn on Capture enemy territory in Settings to steal rival land, or play friends in an online room.",
                    style = TcType.Body,
                    color = TcColors.TextSecondary,
                )
            }
            Spacer(Modifier.width(24.dp))
            PrimaryButton("Play", onPlay, Modifier.width(180.dp), glyph = Glyph.PLAY)
        }
    }
}

private enum class Tile { NEUTRAL, YOU, YOU_NEW, EMBER }

/**
 * One illustrated step. Trails and heads name a player id (0 = you, 1 = a rival) rather than a
 * colour, so the pictures follow the current theme.
 */
private class Step(
    val number: String,
    val title: String,
    val body: String,
    val map: List<String>,
    val trails: List<Pair<Int, List<Pair<Float, Float>>>>,
    val heads: List<Pair<Int, Pair<Float, Float>>>,
)

private const val YOU = 0
private const val RIVAL = 1

private val STEPS = listOf(
    Step(
        "01", "Leave home",
        "Drag on the left side of the screen to steer. Outside your zone you leave a glowing trail.",
        listOf("........", ".YYY....", ".YYY....", ".YYY....", "........"),
        listOf(YOU to listOf(3.5f to 2f, 6f to 2f)),
        listOf(YOU to (6f to 2f)),
    ),
    Step(
        "02", "Close the loop",
        "Head back into your territory. Everything you enclosed becomes yours.",
        listOf("........", ".YYY....", ".YYYnn..", ".YYY....", "........"),
        listOf(YOU to listOf(3.5f to 1f, 6f to 1f, 6f to 3f, 3.5f to 3f)),
        listOf(YOU to (4f to 3f)),
    ),
    Step(
        "03", "Cut your rivals",
        "Touch a rival's exposed trail to eliminate them. Their land is freed.",
        listOf("EE......", "EE......", "........", ".....YYY", ".....YYY"),
        listOf(RIVAL to listOf(1.5f to 1f, 6f to 1f), YOU to listOf(4f to 3.5f, 4f to 2f)),
        listOf(RIVAL to (6f to 1f), YOU to (4f to 1.6f)),
    ),
    Step(
        "04", "Guard your trail",
        "While you are outside, your trail is your weak spot. It pulses when a rival gets close.",
        listOf("........", ".YY.....", ".YY.....", "........", "......EE"),
        listOf(YOU to listOf(2.5f to 1f, 6f to 1f, 6f to 2.5f)),
        listOf(YOU to (6f to 2.5f), RIVAL to (5f to 4f)),
    ),
)

@Composable
private fun StepCard(step: Step) {
    Panel(Modifier.width(230.dp), padding = 18.dp) {
        MiniBoard(step, Modifier.fillMaxWidth().aspectRatio(8f / 5f))
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(step.number, style = TcType.Label, color = TcColors.playerInk(YOU))
            Spacer(Modifier.width(8.dp))
            Text(step.title, style = TcType.Heading, color = TcColors.TextPrimary)
        }
        Spacer(Modifier.height(6.dp))
        Text(step.body, style = TcType.Small, color = TcColors.TextSecondary)
    }
}

/** A tiny illustrative board: tiles from a character map, trails as glowing polylines, heads as dots. */
@Composable
private fun MiniBoard(step: Step, modifier: Modifier = Modifier) {
    // Read the theme colours here: they cannot be read inside the draw block.
    val you = TcColors.Human
    val rival = TcColors.Ember
    fun colorOf(player: Int) = if (player == YOU) you else rival
    val empty = TcColors.Tint.copy(alpha = 0.06f)
    Canvas(modifier) {
        val columns = step.map.first().length
        val rows = step.map.size
        val cell = size.width / columns
        val inset = cell * 0.08f
        val radius = CornerRadius(cell * 0.24f, cell * 0.24f)
        val tile = Size(cell - inset * 2, cell - inset * 2)
        step.map.forEachIndexed { r, line ->
            line.forEachIndexed { c, ch ->
                val color = when (ch) {
                    'Y' -> you.copy(alpha = 0.55f)
                    'n' -> you.copy(alpha = 0.85f)
                    'E' -> rival.copy(alpha = 0.55f)
                    else -> empty
                }
                drawRoundRect(color, Offset(c * cell + inset, r * cell + inset), tile, radius)
            }
        }
        fun point(p: Pair<Float, Float>) = Offset((p.first + 0.5f) * cell, (p.second + 0.5f) * cell)
        for ((player, points) in step.trails) {
            val color = colorOf(player)
            val path = Path().apply {
                val first = point(points.first())
                moveTo(first.x, first.y)
                for (p in points.drop(1)) point(p).let { lineTo(it.x, it.y) }
            }
            drawPath(path, color.copy(alpha = 0.25f), style = Stroke(cell * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, color, style = Stroke(cell * 0.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        for ((player, position) in step.heads) {
            val color = colorOf(player)
            val c = point(position)
            drawCircle(color.copy(alpha = 0.25f), cell * 0.85f, c)
            drawCircle(color, cell * 0.48f, c)
            drawCircle(Color.White, cell * 0.17f, c)
        }
    }
}

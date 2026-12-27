package com.genoma.territoryconqueror.ui.instructions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.R
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.drawPlayerHead
import com.genoma.territoryconqueror.ui.components.smoothPath
import com.genoma.territoryconqueror.ui.home.ScreenHeader
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

@Composable
fun InstructionsScreen(onBack: () -> Unit, onPlay: () -> Unit, onReplayTutorial: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 40.dp, vertical = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ScreenHeader("How to play", onBack) }
            SecondaryButton(stringResource(R.string.tutorial_replay), onReplayTutorial, glyph = Glyph.RESTART)
        }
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
                    "Hold the most land when the clock runs out, or eliminate every rival for an early victory. " +
                        "Crossing your own trail wipes it (nothing captured), so plan your loops. " +
                        "Loops take rival land too; switch that off in Settings, or play friends in an online room.",
                    style = TcType.Body,
                    color = TcColors.TextSecondary,
                )
            }
            Spacer(Modifier.width(24.dp))
            PrimaryButton("Start", onPlay, Modifier.width(180.dp), glyph = Glyph.PLAY)
        }
    }
}

/**
 * One illustrated step, drawn on an 80 x 50 page. Land, trails and heads name a player id (0 = you,
 * 1 = a rival) rather than a colour, so the pictures follow the current theme.
 */
private class Step(
    val number: String,
    val title: String,
    val body: String,
    val land: List<Blob>,
    val trails: List<Pair<Int, List<Offset>>>,
)

/** A smooth patch of land through these points. [fresh] land was captured just now. */
private class Blob(val player: Int, val points: List<Offset>, val fresh: Boolean = false)

private const val YOU = 0
private const val RIVAL = 1

private fun points(vararg xy: Float) = List(xy.size / 2) { Offset(xy[it * 2], xy[it * 2 + 1]) }

private val STEPS = listOf(
    Step(
        "01", "Leave home",
        "Touch the left side of the screen and drag to steer (Settings has a right thumb option). Outside your land you draw a trail.",
        listOf(Blob(YOU, points(6f, 24f, 14f, 10f, 28f, 10f, 34f, 24f, 28f, 40f, 12f, 40f))),
        listOf(YOU to points(32f, 22f, 42f, 14f, 54f, 18f, 62f, 28f)),
    ),
    Step(
        "02", "Close the loop",
        "Come back to your own land. Everything you circled becomes yours.",
        listOf(
            Blob(YOU, points(28f, 12f, 44f, 8f, 62f, 12f, 68f, 26f, 58f, 40f, 40f, 42f, 28f, 36f), fresh = true),
            Blob(YOU, points(6f, 24f, 14f, 10f, 28f, 10f, 34f, 24f, 28f, 40f, 12f, 40f)),
        ),
        listOf(YOU to points(31f, 14f, 46f, 9f, 61f, 13f, 66f, 26f, 57f, 38f, 42f, 41f, 34f, 37f)),
    ),
    Step(
        "03", "Cut your rivals",
        "Run into a rival's trail to take them out. All their land becomes yours.",
        listOf(
            Blob(RIVAL, points(4f, 10f, 12f, 4f, 24f, 6f, 26f, 18f, 16f, 24f, 6f, 20f)),
            Blob(YOU, points(46f, 46f, 50f, 34f, 62f, 32f, 74f, 38f, 74f, 48f)),
        ),
        listOf(
            RIVAL to points(24f, 12f, 36f, 10f, 50f, 14f, 66f, 12f),
            YOU to points(52f, 36f, 46f, 28f, 44f, 18f),
        ),
    ),
    Step(
        "04", "Guard your trail",
        "While you are out, your trail is your weak spot. It pulses when a rival gets close.",
        listOf(
            Blob(YOU, points(6f, 22f, 12f, 8f, 26f, 8f, 30f, 22f, 22f, 32f, 10f, 32f)),
            Blob(RIVAL, points(50f, 50f, 54f, 42f, 66f, 40f, 76f, 44f, 76f, 50f)),
        ),
        listOf(
            YOU to points(28f, 14f, 42f, 8f, 58f, 12f, 64f, 24f),
            RIVAL to points(56f, 43f, 48f, 34f, 46f, 24f),
        ),
    ),
)

@Composable
private fun StepCard(step: Step) {
    Panel(Modifier.width(230.dp), padding = 18.dp) {
        MiniPage(step, Modifier.fillMaxWidth().aspectRatio(8f / 5f).clip(RoundedCornerShape(14.dp)))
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

/** A tiny piece of the page: smooth land, trails and the players at the end of them. */
@Composable
private fun MiniPage(step: Step, modifier: Modifier = Modifier) {
    val theme = LocalGameTheme.current
    Canvas(modifier) {
        val unit = size.width / 80f
        drawRect(Color(theme.board.neutralTile))
        scale(unit, unit, pivot = Offset.Zero) {
            for (blob in step.land) {
                val shades = theme.players[blob.player]
                val path = smoothPath(blob.points, closed = true)
                translate(0f, 1.6f) { drawPath(path, Color(shades.dark)) }
                drawPath(path, Color(if (blob.fresh) shades.light else shades.land))
                drawPath(path, Color(shades.base), style = Stroke(0.7f))
            }
            for ((player, line) in step.trails) {
                val color = Color(theme.players[player].base)
                drawPath(smoothPath(line, closed = false), color.copy(alpha = 0.8f), style = Stroke(3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPlayerHead(theme.players[player], line.last(), radius = 4.6f, looking = line.last() - line[line.size - 2])
            }
        }
    }
}

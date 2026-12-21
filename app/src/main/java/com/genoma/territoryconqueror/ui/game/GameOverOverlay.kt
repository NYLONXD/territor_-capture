package com.genoma.territoryconqueror.ui.game

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.PlayerStanding
import com.genoma.territoryconqueror.data.CoinReward
import com.genoma.territoryconqueror.data.Mission
import com.genoma.territoryconqueror.ui.components.CharacterImage
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SecondaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.formatCoins
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * End of a match, as a short show (about four seconds; a tap anywhere skips to the end):
 * - your character pops into a medal with light spinning behind it (and a crown for a win), the
 *   title bounces in letter by letter, and confetti falls on a victory;
 * - the final standings slide in and their bars fill, your numbers count up;
 * - the coins you earned arrive line by line, then fly from the total into your wallet, which
 *   counts up with a clink for each.
 *
 * Solo: play again or go home. Online: back to the room (the host starts the next match) or leave.
 * With animations switched off on the phone, it shows the end straight away.
 */
@Composable
fun GameOverOverlay(
    state: GameOverlay.GameOver,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onCoinLanded: (index: Int, count: Int) -> Unit = { _, _ -> },
) {
    val result = state.result
    val me = state.localPlayerId
    val outcome = result.outcomeFor(me)
    // The outcome borrows a player colour: blue for a win, red for a loss, yellow for a draw.
    val (title, colorId) = when (outcome) {
        MatchOutcome.VICTORY -> "Victory!" to 0
        MatchOutcome.DEFEAT -> "Defeat" to 1
        MatchOutcome.DRAW -> "Draw" to 2
    }
    val accent = TcColors.player(colorId)
    val accentInk = TcColors.playerInk(colorId)
    val ranked = remember(result) { result.ranked() }
    val place = ranked.indexOfFirst { it.playerId == me } + 1
    val total = state.reward.total
    val coins = flyingCoins(total)
    val show = remember(state) { Show(rows = ranked.size, lines = state.reward.lines.size, coins = coins) }

    val resolver = LocalContext.current.contentResolver
    val still = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val clock = remember(state) { Animatable(if (still) show.end else 0f) }
    val time: () -> Float = { clock.value }
    val scope = rememberCoroutineScope()
    val skip: () -> Unit = { scope.launch { clock.snapTo(show.end) } }

    LaunchedEffect(clock) {
        if (clock.value < show.end) clock.animateTo(show.end, tween(show.end.roundToInt(), easing = LinearEasing))
    }
    // A clink for every coin that lands (just one when the show is skipped).
    LaunchedEffect(clock) {
        var landed = show.landed(clock.value)
        snapshotFlow { show.landed(clock.value) }.collect { now ->
            if (now > landed) onCoinLanded(if (now - landed == 1) now - 1 else coins - 1, coins)
            landed = now
        }
    }

    // Where the flying coins start (the total's coin) and land (the wallet's). Kept as live
    // coordinates and read while drawing, so the cards sliding in can't leave them out of date.
    val coinFrom = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val coinTo = remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .background(TcColors.Scrim)
            .pointerInput(state) {
                // Touches never reach the game below; a fresh tap outside the buttons skips the show.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.changedToDown() }) skip()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        if (outcome == MatchOutcome.VICTORY) Confetti(time, show, Modifier.fillMaxSize())

        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .widthIn(max = 1080.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Hero(
                    title = title,
                    subtitle = subtitleFor(result, me, state.names),
                    characterId = state.characters.getOrElse(me) { "" },
                    playerId = me,
                    outcome = outcome,
                    place = place,
                    accent = accent,
                    accentInk = accentInk,
                    online = state.online,
                    onPrimary = onPrimary,
                    onSecondary = onSecondary,
                    still = still,
                    time = time,
                    show = show,
                    modifier = Modifier.weight(1f),
                )
                StandingsCard(state, ranked, place, time, show, Modifier.weight(1.12f))
                CoinsCard(
                    reward = state.reward,
                    missions = state.completedMissions,
                    coinsBefore = state.coinsBefore,
                    time = time,
                    show = show,
                    onWallet = { coinTo.value = it },
                    onTotal = { coinFrom.value = it },
                    modifier = Modifier.weight(0.95f),
                )
            }
        }

        FlyingCoins(time, show, coinFrom, coinTo, Modifier.fillMaxSize())
    }
}

// -------------------------------------------------------------------------------------------------
// The show's timetable
// -------------------------------------------------------------------------------------------------

/**
 * When everything happens, in milliseconds from the moment the card appears. Everything on the card
 * is drawn from one clock, so skipping is just moving the clock to [end].
 */
private class Show(rows: Int, lines: Int, val coins: Int) {
    val medal = 60f
    val title = 260f
    val letter = 55f
    val subtitle = 700f
    val buttons = 800f

    val board = 240f
    val row = 420f
    val rowGap = 90f
    val bars = row + rows * rowGap
    val stats = bars + 200f

    val purse = 420f
    val line = 950f
    val lineGap = 260f
    val fly = line + lines * lineGap + 250f
    val coinGap = 85f
    val flight = 640f

    val confetti = 200f

    fun landsAt(coin: Int): Float = fly + coin * coinGap + flight

    val end: Float = max(if (coins > 0) landsAt(coins - 1) + 450f else fly, confetti + CONFETTI_LIFE_MS)

    /** How many of the flying coins have reached the wallet at [t]. */
    fun landed(t: Float): Int = if (coins == 0) 0 else (floor((t - fly - flight) / coinGap).toInt() + 1).coerceIn(0, coins)
}

/** How many coins fly to the wallet: one per five earned, at least a handful, never a flood. */
private fun flyingCoins(total: Int): Int = if (total <= 0) 0 else (total / 5).coerceIn(4, 14).coerceAtMost(total)

/** 0 before [start], 1 from [start] + [length] on, eased in between. */
private fun Float.phase(start: Float, length: Float, easing: Easing = FastOutSlowInEasing): Float =
    easing.transform(((this - start) / length).coerceIn(0f, 1f))

/** Overshoots a little, then settles: things pop in. */
private val PopEasing = Easing { t ->
    val s = 1.9f
    val u = t - 1f
    u * u * ((s + 1f) * u + s) + 1f
}

// -------------------------------------------------------------------------------------------------
// Left: the medal, the title and the buttons
// -------------------------------------------------------------------------------------------------

@Composable
private fun Hero(
    title: String,
    subtitle: String,
    characterId: String,
    playerId: Int,
    outcome: MatchOutcome,
    place: Int,
    accent: Color,
    accentInk: Color,
    online: Boolean,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    still: Boolean,
    time: () -> Float,
    show: Show,
    modifier: Modifier,
) {
    // The buttons wake up once they can be seen, so a finger still on the screen from the match
    // can't press them by accident.
    val ready by remember { derivedStateOf { time() >= show.buttons + 200f } }
    Column(
        modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Medal(characterId, playerId, outcome, place, accent, still, time, show)
        Spacer(Modifier.height(6.dp))
        BouncyTitle(title, accentInk, time, show)
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = TcType.Body,
            color = TcColors.TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
                val p = time().phase(show.subtitle, 420f)
                alpha = p
                translationY = 10.dp.toPx() * (1f - p)
            },
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = time().phase(show.buttons, 420f)
                    alpha = p
                    translationY = 16.dp.toPx() * (1f - p)
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (online) {
                PrimaryButton("Back to room", onPrimary, Modifier.weight(1.25f), color = accent, glyph = Glyph.PLAY, enabled = ready)
                SecondaryButton("Leave", onSecondary, Modifier.weight(1f), glyph = Glyph.HOME, enabled = ready)
            } else {
                PrimaryButton("Play again", onPrimary, Modifier.weight(1.25f), color = accent, glyph = Glyph.RESTART, enabled = ready)
                SecondaryButton("Menu", onSecondary, Modifier.weight(1f), glyph = Glyph.HOME, enabled = ready)
            }
        }
    }
}

/** Your character in a medal, with light spinning behind it, a crown on a win and your place below. */
@Composable
private fun Medal(
    characterId: String,
    playerId: Int,
    outcome: MatchOutcome,
    place: Int,
    accent: Color,
    still: Boolean,
    time: () -> Float,
    show: Show,
) {
    val spin: State<Float> = if (still) {
        remember { mutableStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "rays").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(RAYS_TURN_MS, easing = LinearEasing)),
            label = "raysTurn",
        )
    }
    val rays = when (outcome) {
        MatchOutcome.VICTORY -> Gold
        MatchOutcome.DRAW -> accent
        MatchOutcome.DEFEAT -> null
    }
    val ring = Brush.linearGradient(listOf(lerp(accent, Color.White, 0.35f), accent, lerp(accent, Color.Black, 0.3f)))
    val pillText = TcColors.contentOn(accent)
    Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .size(150.dp)
                .graphicsLayer {
                    val p = time().phase(show.medal, 520f)
                    scaleX = p
                    scaleY = p
                    alpha = p
                    rotationZ = spin.value
                },
        ) {
            val reach = size.minDimension * 0.9f
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.42f), Color.Transparent), center, reach), reach)
            if (rays != null) {
                val light = Brush.radialGradient(listOf(rays.copy(alpha = 0.55f), Color.Transparent), center, reach)
                for (k in 0 until RAYS) {
                    drawArc(
                        light,
                        startAngle = k * 360f / RAYS,
                        sweepAngle = 360f / RAYS / 2,
                        useCenter = true,
                        topLeft = Offset(center.x - reach, center.y - reach),
                        size = Size(reach * 2, reach * 2),
                    )
                }
            }
        }
        Box(
            Modifier
                .size(104.dp)
                .graphicsLayer {
                    val p = time().phase(show.medal, 620f, PopEasing)
                    scaleX = p
                    scaleY = p
                    // A loss leaves your character a little shaken.
                    rotationZ = if (outcome == MatchOutcome.DEFEAT) -9f * p else 0f
                }
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(ring)
                .padding(6.dp)
                .clip(CircleShape)
                .background(TcColors.SurfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            CharacterImage(characterId, Modifier.size(74.dp), playerId)
        }
        if (outcome == MatchOutcome.VICTORY) {
            Canvas(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 4.dp)
                    .size(48.dp, 34.dp)
                    .graphicsLayer {
                        val p = time().phase(show.medal + 380f, 520f, PopEasing)
                        scaleX = p
                        scaleY = p
                        alpha = time().phase(show.medal + 380f, 120f)
                        rotationZ = -10f * (1f - p)
                    },
            ) { drawCrown() }
        }
        Text(
            "${ordinal(place)} place".uppercase(),
            style = TcType.Label,
            color = pillText,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = (-6).dp)
                .graphicsLayer {
                    val p = time().phase(show.medal + 520f, 480f, PopEasing)
                    scaleX = p
                    scaleY = p
                    alpha = time().phase(show.medal + 520f, 120f)
                }
                .shadow(4.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(accent)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

private fun DrawScope.drawCrown() {
    val w = size.width
    val h = size.height
    val crown = Path().apply {
        moveTo(w * 0.08f, h * 0.92f)
        lineTo(w * 0.04f, h * 0.3f)
        lineTo(w * 0.3f, h * 0.58f)
        lineTo(w * 0.5f, h * 0.1f)
        lineTo(w * 0.7f, h * 0.58f)
        lineTo(w * 0.96f, h * 0.3f)
        lineTo(w * 0.92f, h * 0.92f)
        close()
    }
    drawPath(crown, Gold)
    drawPath(crown, GoldRim, style = Stroke(width = 2.dp.toPx()))
    drawLine(GoldRim, Offset(w * 0.1f, h * 0.78f), Offset(w * 0.9f, h * 0.78f), strokeWidth = 1.5.dp.toPx())
    drawCircle(Color(0xFFE2483D), 3.dp.toPx(), Offset(w * 0.5f, h * 0.1f))
    drawCircle(Color(0xFF3A7BD5), 2.5.dp.toPx(), Offset(w * 0.04f, h * 0.3f))
    drawCircle(Color(0xFF3FA36B), 2.5.dp.toPx(), Offset(w * 0.96f, h * 0.3f))
}

/** The title, its letters dropping in one after another and bouncing into place. */
@Composable
private fun BouncyTitle(title: String, color: Color, time: () -> Float, show: Show) {
    val style = TcType.Hero.copy(
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.5.sp,
        shadow = Shadow(Color.Black.copy(alpha = 0.22f), Offset(0f, 6f), blurRadius = 0f),
    )
    Row(Modifier.clearAndSetSemantics { heading(); contentDescription = title }) {
        title.uppercase().forEachIndexed { i, letter ->
            val start = show.title + i * show.letter
            Text(
                letter.toString(),
                style = style,
                color = color,
                modifier = Modifier.graphicsLayer {
                    val p = time().phase(start, 460f, PopEasing)
                    alpha = time().phase(start, 140f)
                    translationY = -40.dp.toPx() * (1f - p)
                    scaleX = 0.5f + 0.5f * p
                    scaleY = 0.5f + 0.5f * p
                },
            )
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Middle: the standings and your numbers
// -------------------------------------------------------------------------------------------------

@Composable
private fun StandingsCard(
    state: GameOverlay.GameOver,
    ranked: List<PlayerStanding>,
    place: Int,
    time: () -> Float,
    show: Show,
    modifier: Modifier,
) {
    val result = state.result
    val me = state.localPlayerId
    val mine = result.standing(me)
    val leader = ranked.maxOf { it.percent }
    ResultCard(time, show.board, modifier) {
        SectionLabel("Final territory")
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ranked.forEachIndexed { rank, standing ->
                StandingRow(
                    rank = rank + 1,
                    standing = standing,
                    name = nameOf(standing.playerId, state.names),
                    characterId = state.characters.getOrElse(standing.playerId) { "" },
                    isLocal = standing.playerId == me,
                    tagYou = state.online,
                    leader = leader,
                    time = time,
                    appearAt = show.row + rank * show.rowGap,
                    barsAt = show.bars,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CountTile(mine.capturedCells * 100f / result.totalCells, ::formatPercent, "Captured", time, show.stats, Modifier.weight(1f))
            CountTile(mine.eliminations.toFloat(), ::wholeNumber, "Takedowns", time, show.stats + 120f, Modifier.weight(1f))
            val stats = state.stats
            if (stats != null) {
                CountTile(
                    stats.bestPercent,
                    ::formatPercent,
                    if (state.isNewBest) "New best!" else "Best",
                    time,
                    show.stats + 240f,
                    Modifier.weight(1f),
                    accent = if (state.isNewBest) TcColors.playerInk(2) else TcColors.TextPrimary,
                    celebrate = state.isNewBest,
                )
            } else {
                CountTile(place.toFloat(), { ordinal(place) }, "Place", time, show.stats + 240f, Modifier.weight(1f)) // a place doesn't count up
            }
        }
    }
}

/** One player\'s line: their rank, character and name over a bar that fills with their share. */
@Composable
private fun StandingRow(
    rank: Int,
    standing: PlayerStanding,
    name: String,
    characterId: String,
    isLocal: Boolean,
    tagYou: Boolean,
    leader: Float,
    time: () -> Float,
    appearAt: Float,
    barsAt: Float,
) {
    val color = TcColors.player(standing.playerId)
    val track = TcColors.Tint.copy(alpha = 0.04f)
    val fill = color.copy(alpha = if (isLocal) 0.34f else 0.2f)
    val shape = RoundedCornerShape(12.dp)
    val share = if (leader > 0f) standing.percent / leader else 0f
    val out = if (standing.alive) "" else ", out"
    Row(
        Modifier
            .fillMaxWidth()
            .height(40.dp)
            .graphicsLayer {
                val p = time().phase(appearAt, 380f)
                alpha = p * if (standing.alive) 1f else 0.62f
                translationX = 40.dp.toPx() * (1f - p)
            }
            .clip(shape)
            .drawBehind {
                drawRect(track)
                drawRect(fill, size = Size(size.width * share * time().phase(barsAt, BAR_MS), size.height))
            }
            .then(if (isLocal) Modifier.border(2.dp, color, shape) else Modifier)
            .padding(horizontal = 8.dp)
            .clearAndSetSemantics { contentDescription = "$rank. $name, ${formatPercent(standing.percent)}$out" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RankBadge(rank)
        Spacer(Modifier.width(8.dp))
        CharacterImage(characterId, Modifier.size(26.dp), standing.playerId)
        Spacer(Modifier.width(8.dp))
        Text(
            name,
            style = TcType.BodyStrong,
            color = TcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLocal && tagYou) {
            Text("YOU", style = TcType.Label, color = TcColors.playerInk(standing.playerId))
            Spacer(Modifier.width(6.dp))
        }
        if (!standing.alive) {
            Text("OUT", style = TcType.Label, color = TcColors.TextMuted)
            Spacer(Modifier.width(6.dp))
        }
        CountUpText(standing.percent, ::formatPercent, time, barsAt, BAR_MS, TcType.Number, TcColors.TextPrimary)
    }
}

/** 1, 2 and 3 get gold, silver and bronze. */
@Composable
private fun RankBadge(rank: Int) {
    val (fill, ink) = when (rank) {
        1 -> Gold to Color(0xFF4A3300)
        2 -> Color(0xFFD3DAE3) to Color(0xFF2E3640)
        3 -> Color(0xFFE3A675) to Color(0xFF45240C)
        else -> TcColors.Tint.copy(alpha = 0.1f) to TcColors.TextSecondary
    }
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(fill),
        contentAlignment = Alignment.Center,
    ) {
        Text("$rank", style = TcType.Label.copy(letterSpacing = 0.sp), color = ink)
    }
}

/** A number that counts up from zero, with its name below. */
@Composable
private fun CountTile(
    value: Float,
    format: (Float) -> String,
    label: String,
    time: () -> Float,
    start: Float,
    modifier: Modifier,
    accent: Color = TcColors.TextPrimary,
    celebrate: Boolean = false,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .graphicsLayer {
                val t = time()
                alpha = t.phase(start, 260f)
                // A new best bumps once its number has counted up.
                val bump = if (celebrate) sin(PI.toFloat() * t.phase(start + STATS_MS, 420f, LinearEasing)) else 0f
                scaleX = 1f + 0.1f * bump
                scaleY = 1f + 0.1f * bump
            }
            .clip(shape)
            .background(if (celebrate) accent.copy(alpha = 0.12f) else TcColors.Tint.copy(alpha = 0.035f))
            .border(1.dp, if (celebrate) accent else TcColors.Stroke, shape)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = "$label: ${format(value)}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CountUpText(value, format, time, start, STATS_MS, TcType.Title.copy(fontSize = 21.sp, lineHeight = 24.sp), accent)
        Text(label, style = TcType.Small, color = if (celebrate) accent else TcColors.TextMuted, maxLines = 1)
    }
}

// -------------------------------------------------------------------------------------------------
// Right: the coins
// -------------------------------------------------------------------------------------------------

@Composable
private fun CoinsCard(
    reward: CoinReward,
    missions: List<Mission>,
    coinsBefore: Int,
    time: () -> Float,
    show: Show,
    onWallet: (LayoutCoordinates) -> Unit,
    onTotal: (LayoutCoordinates) -> Unit,
    modifier: Modifier,
) {
    val total = reward.total
    val after = coinsBefore + total
    val summary = "You earned ${formatCoins(total)} coins: " +
        reward.lines.joinToString(", ") { "${it.label}, ${it.coins}" } +
        ". You now have ${formatCoins(after)} coins." +
        missions.joinToString("") { " Mission done: ${it.title}. Collect ${it.reward} coins on the home screen." }
    ResultCard(time, show.purse, modifier.clearAndSetSemantics { contentDescription = summary }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Coins", Modifier.weight(1f))
            Wallet(coinsBefore, total, time, show, onWallet)
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            reward.lines.forEachIndexed { i, line -> RewardRow(line, time, show.line + i * show.lineGap) }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(TcColors.Stroke),
        )
        Spacer(Modifier.height(8.dp))
        // The total climbs as each line arrives.
        val counted by remember(reward) {
            derivedStateOf {
                val t = time()
                reward.lines.withIndex().sumOf { (i, line) -> (line.coins * t.phase(show.line + i * show.lineGap, LINE_MS)).toDouble() }.roundToInt()
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.graphicsLayer { alpha = time().phase(show.line, 300f) },
        ) {
            Text("Total", style = TcType.Heading, color = TcColors.TextPrimary, modifier = Modifier.weight(1f))
            Text("+${formatCoins(counted)}", style = TcType.Title, color = TcColors.TextPrimary)
            Spacer(Modifier.width(6.dp))
            CoinIcon(Modifier.onGloballyPositioned(onTotal), size = 24.dp)
        }
        missions.forEachIndexed { k, mission ->
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    val p = time().phase(show.fly + k * 200f, 360f)
                    alpha = p
                    translationY = 8.dp.toPx() * (1f - p)
                },
            ) {
                GlyphIcon(Glyph.CHECK, TcColors.playerInk(0), size = 15.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Mission done: ${mission.title}. +${mission.reward} on the home screen.",
                    style = TcType.Small,
                    color = TcColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** "Territory 23%   +23 (coin)", sliding in. */
@Composable
private fun RewardRow(line: CoinReward.Line, time: () -> Float, start: Float) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.graphicsLayer {
            val p = time().phase(start, LINE_MS)
            alpha = p
            translationX = -24.dp.toPx() * (1f - p)
        },
    ) {
        Text(
            line.label,
            style = TcType.Body,
            color = TcColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            "+${formatCoins(line.coins)}",
            style = TcType.Number,
            color = TcColors.TextPrimary,
            modifier = Modifier.graphicsLayer {
                val p = time().phase(start + 80f, 360f, PopEasing)
                scaleX = 0.6f + 0.4f * p
                scaleY = 0.6f + 0.4f * p
            },
        )
        Spacer(Modifier.width(4.dp))
        CoinIcon(size = 14.dp)
    }
}

/** Your coins, counting up as the flying coins land, with a little bump for each. */
@Composable
private fun Wallet(before: Int, total: Int, time: () -> Float, show: Show, onPlaced: (LayoutCoordinates) -> Unit) {
    val balance by remember(before, total) {
        derivedStateOf {
            val landed = show.landed(time())
            before + if (show.coins == 0) 0 else total * landed / show.coins
        }
    }
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .graphicsLayer {
                val t = time()
                val landed = show.landed(t)
                val since = if (landed > 0) t - show.landsAt(landed - 1) else Float.MAX_VALUE
                val bump = (1f - since / 180f).coerceIn(0f, 1f)
                scaleX = 1f + 0.16f * bump
                scaleY = 1f + 0.16f * bump
            }
            .clip(shape)
            .background(TcColors.Tint.copy(alpha = 0.06f))
            .border(1.dp, TcColors.Stroke, shape)
            .padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinIcon(Modifier.onGloballyPositioned(onPlaced), size = 18.dp)
        Spacer(Modifier.width(6.dp))
        Text(formatCoins(balance), style = TcType.Number, color = TcColors.TextPrimary)
    }
}

/** Coins bursting out of the total and curving into the wallet, each landing with a ring of light. */
@Composable
private fun FlyingCoins(
    time: () -> Float,
    show: Show,
    from: State<LayoutCoordinates?>,
    to: State<LayoutCoordinates?>,
    modifier: Modifier,
) {
    if (show.coins == 0) return
    // Each coin first bursts out in its own direction, upwards-ish, then homes in.
    val bursts = remember(show) {
        val random = Random(5)
        List(show.coins) {
            val angle = (-160f + random.nextFloat() * 140f) * PI.toFloat() / 180f
            val reach = 50f + random.nextFloat() * 70f
            Offset(cos(angle) * reach, sin(angle) * reach)
        }
    }
    val self = remember { mutableStateOf<LayoutCoordinates?>(null) }
    Canvas(modifier.onGloballyPositioned { self.value = it }) {
        val t = time()
        if (t < show.fly) return@Canvas
        val canvas = self.value ?: return@Canvas
        val a = centreOf(from.value, canvas) ?: return@Canvas
        val b = centreOf(to.value, canvas) ?: return@Canvas
        for (i in 0 until show.coins) {
            val p = (t - (show.fly + i * show.coinGap)) / show.flight
            if (p <= 0f || p >= 1f) continue
            val control = a + bursts[i] * density
            val eased = FastOutSlowInEasing.transform(p)
            val trail = FastOutSlowInEasing.transform((p - 0.07f).coerceAtLeast(0f))
            val radius = (11f - 3f * eased) * density
            val appear = (p * 6f).coerceAtMost(1f)
            drawCoin(bezier(a, control, b, trail), radius, abs(cos(p * 3f * PI.toFloat() + i)), 0.25f * appear)
            drawCoin(bezier(a, control, b, eased), radius, abs(cos(p * 3f * PI.toFloat() + i)), appear)
        }
        for (i in 0 until show.coins) {
            val since = t - show.landsAt(i)
            if (since < 0f || since > RING_MS) continue
            val k = since / RING_MS
            drawCircle(Gold.copy(alpha = 1f - k), radius = (10f + 18f * k) * density, center = b, style = Stroke(width = 2.dp.toPx() * (1f - k) + 0.5f))
        }
    }
}

/** The centre of [item], in [canvas]'s own coordinates, or null while either is not on screen. */
private fun centreOf(item: LayoutCoordinates?, canvas: LayoutCoordinates): Offset? {
    if (item == null || !item.isAttached || !canvas.isAttached) return null
    return canvas.localPositionOf(item, Offset(item.size.width / 2f, item.size.height / 2f))
}

private fun bezier(a: Offset, c: Offset, b: Offset, t: Float): Offset {
    val u = 1f - t
    return a * (u * u) + c * (2f * u * t) + b * (t * t)
}

/** A gold coin turning as it flies: [turn] 1 = face on, near 0 = edge on. */
private fun DrawScope.drawCoin(center: Offset, radius: Float, turn: Float, alpha: Float) {
    scale(scaleX = 0.25f + 0.75f * turn, scaleY = 1f, pivot = center) {
        drawCircle(GoldRim.copy(alpha = alpha), radius, center)
        drawCircle(Gold.copy(alpha = alpha), radius * 0.8f, center)
        drawCircle(Color.White.copy(alpha = 0.6f * alpha), radius * 0.22f, center + Offset(-radius * 0.3f, -radius * 0.3f))
    }
}

// -------------------------------------------------------------------------------------------------
// Confetti (victories)
// -------------------------------------------------------------------------------------------------

@Composable
private fun Confetti(time: () -> Float, show: Show, modifier: Modifier) {
    val colors = listOf(TcColors.player(0), TcColors.player(1), TcColors.player(2), TcColors.player(3), Gold, Color.White)
    val pieces = remember {
        val random = Random(11)
        List(CONFETTI_PIECES) {
            // across, delay (ms), fall speed (dp/s), sway (dp), sway speed, spin (degrees/s), colour
            floatArrayOf(
                random.nextFloat(), // across
                random.nextFloat() * 500f, // delay, ms
                220f + random.nextFloat() * 170f, // fall speed, dp/s
                8f + random.nextFloat() * 18f, // sway, dp
                2f + random.nextFloat() * 3f, // sway speed
                120f + random.nextFloat() * 360f, // spin, degrees/s
                random.nextInt(colors.size).toFloat(),
            )
        }
    }
    Canvas(modifier) {
        val t = time() - show.confetti
        if (t < 0f) return@Canvas
        val w = 9.dp.toPx()
        val h = 5.dp.toPx()
        pieces.forEachIndexed { i, piece ->
            val s = (t - piece[1]) / 1000f
            if (s < 0f) return@forEachIndexed
            val y = -12.dp.toPx() + piece[2] * density * s
            if (y > size.height + 12.dp.toPx()) return@forEachIndexed
            val x = piece[0] * size.width + piece[3] * density * sin(piece[4] * s + i)
            val at = Offset(x, y)
            rotate(piece[5] * s * if (i % 2 == 0) 1f else -1f, pivot = at) {
                scale(scaleX = 0.3f + 0.7f * abs(cos(3f * s + i)), scaleY = 1f, pivot = at) {
                    drawRect(colors[piece[6].toInt()], topLeft = at - Offset(w / 2, h / 2), size = Size(w, h))
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Shared bits
// -------------------------------------------------------------------------------------------------

/** A card that slides in from the right. */
@Composable
private fun ResultCard(time: () -> Float, appearAt: Float, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxHeight()
            .graphicsLayer {
                val p = time().phase(appearAt, 480f)
                alpha = p
                translationX = 56.dp.toPx() * (1f - p)
            }
            .shadow(12.dp, shape)
            .clip(shape)
            .background(TcColors.Surface)
            .border(1.dp, TcColors.Stroke, shape)
            .padding(16.dp),
        content = content,
    )
}

/** [target] formatted, counting up from zero between [start] and [start] + [length]. */
@Composable
private fun CountUpText(
    target: Float,
    format: (Float) -> String,
    time: () -> Float,
    start: Float,
    length: Float,
    style: TextStyle,
    color: Color,
) {
    val text by remember(target) { derivedStateOf { format(target * time().phase(start, length)) } }
    Text(text, style = style, color = color, maxLines = 1)
}

private fun wholeNumber(value: Float): String = value.roundToInt().toString()

private fun nameOf(id: Int, names: List<String>): String = names.getOrElse(id) { "Player ${id + 1}" }

private fun ordinal(n: Int): String = when (n) {
    1 -> "1st"
    2 -> "2nd"
    3 -> "3rd"
    else -> "${n}th"
}

/** How the local player went out, if they did. */
private fun howYouFell(result: MatchResult, me: Int, names: List<String>): String? {
    val mine = result.standing(me)
    if (mine.alive) return null
    val by = mine.eliminatedBy
    return when {
        by == me -> "You ran into your own trail."
        by >= 0 -> "${nameOf(by, names)} caught you away from home."
        else -> "You were eliminated."
    }
}

private fun subtitleFor(result: MatchResult, me: Int, names: List<String>): String {
    val outcome = result.outcomeFor(me)
    val leader = result.winners.firstOrNull()?.let { nameOf(it, names) } ?: "A rival"
    return when (result.reason) {
        EndReason.ALL_OPPONENTS_ELIMINATED -> "Every rival eliminated. The page is yours."
        EndReason.HUMAN_ELIMINATED -> howYouFell(result, me, names) ?: "You were eliminated."

        EndReason.LAST_STANDING -> when (outcome) {
            MatchOutcome.VICTORY -> "Last one standing. The page is yours."
            MatchOutcome.DRAW -> "The last players fell together. A draw."
            MatchOutcome.DEFEAT -> listOfNotNull(howYouFell(result, me, names), "$leader was the last one standing.").joinToString(" ")
        }

        EndReason.ALL_HUMANS_ELIMINATED ->
            listOfNotNull(howYouFell(result, me, names), "No players left: the bots take this one.").joinToString(" ")

        EndReason.TIME_UP -> when (outcome) {
            MatchOutcome.VICTORY -> "Time's up. You held the most ground."
            MatchOutcome.DEFEAT -> howYouFell(result, me, names) ?: "Time's up. $leader held more ground."
            MatchOutcome.DRAW -> "Time's up. Dead even at the top."
        }
    }
}

/** The same gold as the coins, in every theme. */
private val Gold = Color(0xFFFFC83D)
private val GoldRim = Color(0xFFC98A0B)

private const val RAYS = 12
private const val RAYS_TURN_MS = 24_000
private const val BAR_MS = 800f
private const val STATS_MS = 650f
private const val LINE_MS = 240f
private const val RING_MS = 260f
private const val CONFETTI_PIECES = 70
private const val CONFETTI_LIFE_MS = 2_700f

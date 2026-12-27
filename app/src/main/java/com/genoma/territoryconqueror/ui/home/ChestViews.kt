package com.genoma.territoryconqueror.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.data.ChestReward
import com.genoma.territoryconqueror.data.ChestStatus
import com.genoma.territoryconqueror.data.formatCountdown
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.ui.components.ChestImage
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.ItemPicture
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.PrimaryButton
import com.genoma.territoryconqueror.ui.components.SectionLabel
import com.genoma.territoryconqueror.ui.components.blockTouches
import com.genoma.territoryconqueror.ui.components.dimsIn
import com.genoma.territoryconqueror.ui.components.gameClickable
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The 24-hour chest on the home screen: a countdown while it is locked; a glow, a gentle shake and
 * "Open" when it is ready.
 *
 * @param openedAt when it was last opened; @param now the real time, or null while unknown.
 */
@Composable
fun HomeChest(openedAt: Long, now: () -> Long?, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    var time by remember { mutableStateOf(now()) }
    LaunchedEffect(openedAt) {
        while (true) {
            time = now()
            val locked = ChestStatus.of(openedAt, time) as? ChestStatus.Locked
            delay(locked?.let { it.remainingMs % 1000 + 1 } ?: 500L) // right as the next second begins
        }
    }
    val status = ChestStatus.of(openedAt, time)
    val ready = status == ChestStatus.Ready
    val label = when (status) {
        ChestStatus.Ready -> "Open"
        ChestStatus.Checking -> "Checking time…"
        is ChestStatus.Locked -> formatCountdown(status.remainingMs)
    }
    val spoken = when (status) {
        ChestStatus.Ready -> "Treasure chest, ready to open"
        ChestStatus.Checking -> "Treasure chest, checking the time"
        is ChestStatus.Locked -> "Treasure chest, opens in ${status.remainingMs / 3_600_000} hours ${status.remainingMs / 60_000 % 60} minutes"
    }
    val nudge = remember { Animatable(0f) } // a locked chest rattles when tapped
    val scope = rememberCoroutineScope()
    val tap: () -> Unit = {
        if (ready) onOpen() else scope.launch {
            nudge.snapTo(1f)
            nudge.animateTo(0f, tween(420))
        }
    }
    val loop by rememberInfiniteTransition(label = "chest").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), label = "chestLoop",
    )
    val sunny = Color(LocalGameTheme.current.players[2].base)
    Column(modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .drawBehind {
                    if (!ready) return@drawBehind
                    val pulse = 0.5f + 0.5f * sin(loop * 2 * PI.toFloat())
                    val reach = size.minDimension * (0.72f + 0.1f * pulse)
                    drawCircle(Brush.radialGradient(listOf(sunny.copy(alpha = 0.75f + 0.2f * pulse), Color.Transparent), center, reach), reach)
                }
                .size(96.dp)
                .gameClickable(RoundedCornerShape(24.dp), onClick = tap)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    onClick(if (ready) "open" else null) { tap(); true }
                }
                .graphicsLayer {
                    // Ready: a short shiver, then a rest, over and over.
                    val shiver = if (ready && loop < 0.3f) sin(loop / 0.3f * 6 * PI.toFloat()) * 5f * (1f - loop / 0.3f) else 0f
                    rotationZ = shiver + nudge.value * sin(nudge.value * 5 * PI.toFloat()) * 5f
                },
        ) { ChestImage(Modifier.fillMaxSize()) }
        Text(
            label,
            style = if (ready) TcType.Heading else TcType.Number,
            color = if (ready) TcColors.contentOn(sunny) else TcColors.TextPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (ready) sunny else TcColors.Surface.copy(alpha = 0.9f))
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .clearAndSetSemantics { },
        )
    }
}

/**
 * The chest being opened, over the whole home screen: it shakes, the lid swings up, light and gold
 * burst out, then a card shows what was inside. (The reward is already saved when this starts.)
 */
@Composable
fun ChestOpening(reward: ChestReward, onLidOpen: () -> Unit, onDone: () -> Unit) {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { clock.animateTo(END_MS, tween(END_MS.toInt(), easing = LinearEasing)) }
    val lidOpen by remember { derivedStateOf { clock.value >= SHAKE_MS } }
    LaunchedEffect(lidOpen) { if (lidOpen) onLidOpen() }
    val showReward by remember { derivedStateOf { clock.value >= REWARD_MS } }
    BackHandler { if (showReward) onDone() }

    val gold = Color(0xFFFFC83D)
    val sparks = remember {
        val random = Random(3)
        List(SPARKS) {
            // direction (degrees, up), speed, size, spin
            floatArrayOf(-90f + (random.nextFloat() - 0.5f) * 150f, 0.55f + random.nextFloat() * 0.75f, 3f + random.nextFloat() * 6f, random.nextFloat() * 6f)
        }
    }
    Box(
        Modifier.fillMaxSize().dimsIn().blockTouches().semantics { paneTitle = "Opening the chest" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val since = clock.value - SHAKE_MS
            if (since <= 0f) return@Canvas
            val mouth = center - Offset(0f, 6.dp.toPx())
            val burst = (since / 500f).coerceAtMost(1f)
            val fade = 1f - 0.55f * ((since - 500f) / 900f).coerceIn(0f, 1f)
            val reach = max(size.width, size.height) * 0.62f * burst
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f * fade), gold.copy(alpha = 0.6f * fade), Color.Transparent), mouth, reach.coerceAtLeast(1f)), reach, mouth)
            for (k in 0 until RAYS) {
                val light = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f * fade), Color.Transparent), mouth, reach.coerceAtLeast(1f))
                drawArc(light, k * 360f / RAYS + since * 0.02f, 360f / RAYS / 2.4f, true, mouth - Offset(reach, reach), Size(reach * 2, reach * 2))
            }
            val s = since / 1000f
            sparks.forEachIndexed { i, (direction, speed, dp, spin) ->
                val alpha = (1.7f - s).coerceIn(0f, 1f)
                if (alpha <= 0f) return@forEachIndexed
                val angle = direction * PI.toFloat() / 180f
                val far = size.height * speed
                val at = mouth + Offset(cos(angle) * far * s, sin(angle) * far * 1.15f * s + size.height * 0.75f * s * s)
                val turn = 0.3f + 0.7f * kotlin.math.abs(cos(s * 7f + spin))
                val r = dp.dp.toPx()
                drawOval((if (i % 4 == 0) Color.White else gold).copy(alpha = alpha), at - Offset(r * turn, r), Size(r * 2 * turn, r * 2))
            }
        }
        ChestImage(
            Modifier
                .size(230.dp)
                .graphicsLayer {
                    val t = clock.value
                    if (t < SHAKE_MS) {
                        val p = t / SHAKE_MS // harder and harder
                        rotationZ = sin(p * 16 * PI.toFloat()) * 9f * p
                        scaleX = 1f + 0.08f * p
                        scaleY = 1f - 0.05f * p
                    } else {
                        val settle = ((t - SHAKE_MS) / 420f).coerceAtMost(1f)
                        val jump = sin(settle * PI.toFloat())
                        translationY = -26.dp.toPx() * jump
                        scaleX = 1f - 0.06f * jump
                        scaleY = 1f + 0.12f * jump
                        // Then it makes room for the card, which comes in beside it.
                        val aside = ((t - REWARD_MS + 350f) / 350f).coerceIn(0f, 1f)
                        translationX = -165.dp.toPx() * aside * aside * (3f - 2f * aside)
                    }
                },
            open = {
                val p = ((clock.value - SHAKE_MS) / LID_MS).coerceIn(0f, 1f)
                1f - (1f - p) * (1f - p)
            },
        )
        if (showReward) RewardCard(reward, onDone, Modifier.offset(x = 135.dp))
    }
}

@Composable
private fun RewardCard(reward: ChestReward, onDone: () -> Unit, modifier: Modifier) {
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 380f)) }
    val item = (reward as? ChestReward.Item)?.let { StoreCatalog.byId(it.itemId) }
    val coins = (reward as? ChestReward.Coins)?.amount ?: 0
    Panel(
        modifier
            .widthIn(max = 330.dp)
            .padding(16.dp)
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = ((pop.value - 0.4f) * 3f).coerceIn(0f, 1f) }
            .semantics { paneTitle = "Chest reward" },
        padding = 22.dp,
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            SectionLabel("You found")
            Spacer(Modifier.height(10.dp))
            if (item != null) ItemPicture(item, Modifier.size(width = 180.dp, height = 110.dp).clip(RoundedCornerShape(18.dp))) else CoinIcon(size = 76.dp)
            Spacer(Modifier.height(10.dp))
            Text(item?.name ?: "+$coins coins", style = TcType.Title, color = TcColors.TextPrimary)
            Text("The next chest is ready in 24 hours.", style = TcType.Small, color = TcColors.TextSecondary)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("Great!", onDone, Modifier.fillMaxWidth())
        }
    }
}

private const val SHAKE_MS = 800f
private const val LID_MS = 380f
private const val REWARD_MS = 2_000f
private const val END_MS = 2_600f
private const val SPARKS = 34
private const val RAYS = 12

package com.genoma.territoryconqueror.ui.unlock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.data.UnlockMission
import com.genoma.territoryconqueror.data.UnlockReward
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.store.StoreItem
import com.genoma.territoryconqueror.ui.components.CONFETTI_LIFE_MS
import com.genoma.territoryconqueror.ui.components.CoinIcon
import com.genoma.territoryconqueror.ui.components.Confetti
import com.genoma.territoryconqueror.ui.components.Glyph
import com.genoma.territoryconqueror.ui.components.GlyphIcon
import com.genoma.territoryconqueror.ui.components.ItemPicture
import com.genoma.territoryconqueror.ui.components.Panel
import com.genoma.territoryconqueror.ui.components.RaisedButton
import com.genoma.territoryconqueror.ui.components.blockTouches
import com.genoma.territoryconqueror.ui.components.dimsIn
import com.genoma.territoryconqueror.ui.components.gameClickable
import com.genoma.territoryconqueror.ui.components.popsUp
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlinx.coroutines.delay

/**
 * The celebrations for finished unlock missions, one after another.
 *
 * @param pending finished missions whose popup hasn't been closed yet (saved, so an app that was
 *   closed before the player saw it shows it next time).
 * @param visible false during a match: they wait.
 * @param onSeen the player answered this one: never show it again.
 * @param onAllSeen the last one waiting was closed.
 */
@Composable
fun UnlockPopups(
    pending: List<UnlockMission>,
    visible: Boolean,
    onShown: () -> Unit,
    onApply: (StoreItem) -> Unit,
    onSeen: (UnlockMission) -> Unit,
    onAllSeen: () -> Unit,
) {
    // Answered here, but the saved profile may take a moment to say so.
    val answered = remember { mutableStateListOf<String>() }
    // Kept on screen while its "Applied!" shows, though it already counts as seen.
    var current by remember { mutableStateOf<UnlockMission?>(null) }
    LaunchedEffect(pending) { answered.removeAll { id -> id != current?.id && pending.none { it.id == id } } }
    LaunchedEffect(visible) { if (!visible) current = null }
    if (!visible) return

    val mission = current ?: pending.firstOrNull { it.id !in answered } ?: return
    key(mission.id) {
        LaunchedEffect(Unit) { onShown() }
        UnlockPopup(
            mission = mission,
            onAnswer = { item ->
                current = mission
                answered += mission.id
                onSeen(mission)
                item?.let(onApply)
            },
            onClose = {
                current = null
                if (pending.none { it.id !in answered }) onAllSeen()
            },
        )
    }
}

/** @param onAnswer called once: with the item to equip it, with null to leave everything as it is. */
@Composable
private fun UnlockPopup(mission: UnlockMission, onAnswer: (StoreItem?) -> Unit, onClose: () -> Unit) {
    val item = mission.itemId?.let(StoreCatalog::byId)
    val coins = (mission.reward as? UnlockReward.Coins)?.amount ?: 0
    val title = when {
        item?.characterId != null -> "New character unlocked!"
        item?.themeId != null -> "New theme unlocked!"
        item?.mapId != null -> "New map unlocked!"
        else -> "Mission complete!"
    }
    var applied by remember { mutableStateOf(false) }
    val close by rememberUpdatedState(onClose)
    val confetti = remember { Animatable(0f) }
    val pop = remember { Animatable(0.2f) }
    LaunchedEffect(Unit) { confetti.animateTo(CONFETTI_LIFE_MS, tween(CONFETTI_LIFE_MS.toInt(), easing = LinearEasing)) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
    LaunchedEffect(applied) {
        if (applied) {
            delay(APPLIED_MS)
            close()
        }
    }
    fun continueOn() {
        if (applied) return
        onAnswer(null)
        close()
    }
    BackHandler(onBack = ::continueOn)

    Box(
        Modifier.fillMaxSize().dimsIn().blockTouches().semantics { paneTitle = title },
        contentAlignment = Alignment.Center,
    ) {
        Panel(Modifier.popsUp().widthIn(max = 640.dp).padding(16.dp), padding = 20.dp) {
            Row(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val glow = Color(LocalGameTheme.current.players[2].base)
                Box(
                    Modifier
                        .weight(1f)
                        .height(216.dp)
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.6f), TcColors.Tint.copy(alpha = 0.06f)))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item != null) ItemPicture(item, Modifier.fillMaxSize()) else CoinIcon(size = 120.dp)
                }
                Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, style = TcType.Heading, color = TcColors.TextSecondary, modifier = Modifier.semantics { heading() })
                    Text(item?.name ?: "+$coins coins", style = TcType.Display, color = TcColors.TextPrimary, maxLines = 1)
                    Spacer(Modifier.height(18.dp))
                    Box(Modifier.fillMaxWidth().height(134.dp), contentAlignment = Alignment.TopCenter) {
                        if (applied) {
                            Row(
                                Modifier.padding(top = 26.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GlyphIcon(Glyph.CHECK, TcColors.playerInk(0), size = 30.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Applied!", style = TcType.Title, color = TcColors.TextPrimary)
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (item != null) {
                                    ApplyButton(item) {
                                        applied = true
                                        onAnswer(item)
                                    }
                                    Spacer(Modifier.height(14.dp))
                                }
                                ContinueButton(::continueOn)
                            }
                        }
                    }
                }
            }
        }
        Confetti({ confetti.value }, Modifier.fillMaxSize())
    }
}

/** The one to press: the home screen's sunny button, with a softly pulsing glow. */
@Composable
private fun ApplyButton(item: StoreItem, onClick: () -> Unit) {
    val sunny = LocalGameTheme.current.players[2]
    val color = Color(sunny.base)
    val pulse by rememberInfiniteTransition(label = "apply").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "applyGlow",
    )
    RaisedButton(
        "Apply now", Glyph.CHECK, onClick, color, Color(sunny.dark),
        Modifier
            .fillMaxWidth()
            .drawBehind {
                // Three soft layers outside the button, breathing in and out.
                for (layer in 3 downTo 1) {
                    val reach = (2.dp.toPx() + 2.2.dp.toPx() * pulse) * layer
                    drawRoundRect(
                        color.copy(alpha = 0.16f + 0.1f * pulse),
                        topLeft = Offset(-reach, -reach),
                        size = Size(size.width + reach * 2, size.height + reach * 2),
                        cornerRadius = CornerRadius(size.height / 2 + reach),
                    )
                }
            }
            .semantics { contentDescription = "Apply ${item.name} now" },
        height = 68.dp, style = TcType.Title.copy(fontWeight = FontWeight.Bold), iconSize = 24.dp,
    )
}

/** Smaller and plain white, in every theme. */
@Composable
private fun ContinueButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .size(width = 150.dp, height = 48.dp)
            .gameClickable(shape, onClick = onClick)
            .background(Color.White)
            .border(1.dp, Color(0x33000000), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text("Continue", style = TcType.Button, color = Color(0xFF241F3A))
    }
}

private const val APPLIED_MS = 900L

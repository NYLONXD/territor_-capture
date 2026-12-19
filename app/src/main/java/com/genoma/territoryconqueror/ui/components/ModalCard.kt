package com.genoma.territoryconqueror.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors

/** Swallows all touches so nothing underneath (e.g. the joystick) reacts while an overlay is shown. */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent().changes.forEach { it.consume() }
    }
}

/**
 * A card over a dimmed screen, for short questions such as "Buy this theme?". Back, or a tap on
 * the dimmed area, calls [onDismiss]. Drawn inside the screen rather than as a separate dialog
 * window, so the game's full-screen mode is not interrupted.
 *
 * @param title announced by screen readers when the card appears.
 */
@Composable
fun ModalCard(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val dismiss by rememberUpdatedState(onDismiss) // the touch handler below lives across recompositions
    Box(
        Modifier
            .fillMaxSize()
            .background(TcColors.Scrim)
            .pointerInput(Unit) {
                // A tap outside the card dismisses it; nothing reaches the screen underneath.
                // Touches on the card were already consumed by it (children see events first).
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val outsideCard = event.changes.none { it.isConsumed }
                        event.changes.forEach { it.consume() }
                        if (outsideCard && event.changes.all { !it.pressed }) dismiss()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Panel(
            Modifier
                .widthIn(max = 460.dp)
                .padding(20.dp)
                .blockTouches()
                .semantics { paneTitle = title },
            padding = 26.dp,
            content = content,
        )
    }
}

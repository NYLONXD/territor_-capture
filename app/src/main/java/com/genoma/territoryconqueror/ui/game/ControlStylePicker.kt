package com.genoma.territoryconqueror.ui.game

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/**
 * Joystick or swipe anywhere, with a line on how the chosen one works, and which thumb the joystick is
 * for. In Settings and the pause menu.
 */
@Composable
fun ControlStylePicker(
    selected: ControlStyle,
    onSelect: (ControlStyle) -> Unit,
    thumbSide: ThumbSide,
    onThumbSide: (ThumbSide) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SegmentedControl(
            options = ControlStyle.entries,
            selected = selected,
            label = ::controlStyleLabel,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
        if (selected == ControlStyle.JOYSTICK) {
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                options = ThumbSide.entries,
                selected = thumbSide,
                label = { if (it == ThumbSide.LEFT) "Left thumb" else "Right thumb" },
                onSelect = onThumbSide,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when (selected) {
                ControlStyle.JOYSTICK -> "Touch the ${if (thumbSide == ThumbSide.LEFT) "left" else "right"} half of the screen: the stick appears under your thumb."
                ControlStyle.SWIPE -> "Touch anywhere and drag: the direction you swipe is where you go."
            },
            style = TcType.Small,
            color = TcColors.TextMuted,
        )
    }
}

fun controlStyleLabel(style: ControlStyle): String = when (style) {
    ControlStyle.JOYSTICK -> "Joystick"
    ControlStyle.SWIPE -> "Swipe anywhere"
}

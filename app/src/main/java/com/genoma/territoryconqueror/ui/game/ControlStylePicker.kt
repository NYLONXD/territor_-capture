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
import com.genoma.territoryconqueror.ui.components.SegmentedControl
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType

/** Joystick or swipe anywhere, with a line on how the chosen one works. In Settings and the pause menu. */
@Composable
fun ControlStylePicker(selected: ControlStyle, onSelect: (ControlStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        SegmentedControl(
            options = ControlStyle.entries,
            selected = selected,
            label = ::controlStyleLabel,
            onSelect = onSelect,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            when (selected) {
                ControlStyle.JOYSTICK -> "A thumb stick on the left half of the screen."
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

package com.territoryconqueror.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TcType

/**
 * The player's picture: their initial on a rounded square in their colour, like their head on the
 * board. Decorative: the name next to it is what screen readers read.
 */
@Composable
fun PlayerAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val color = TcColors.Human
    val initial = name.trim().take(1).uppercase().ifEmpty { "?" }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(color)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initial,
            style = TcType.Title.copy(fontSize = TcType.Title.fontSize * (size / 56.dp)),
            color = TcColors.contentOn(color),
        )
    }
}

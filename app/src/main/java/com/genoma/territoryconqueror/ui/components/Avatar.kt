package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme

/**
 * The player's picture: their character on a patch of their land. Decorative: the name next to it is
 * what screen readers read.
 */
@Composable
fun PlayerAvatar(characterId: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Color(LocalGameTheme.current.players[0].land))
            .clearAndSetSemantics { },
    ) {
        CharacterImage(characterId, Modifier.fillMaxSize())
    }
}

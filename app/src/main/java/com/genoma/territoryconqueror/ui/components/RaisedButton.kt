package com.genoma.territoryconqueror.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import kotlin.math.roundToInt

/**
 * A chunky key that stands on a darker edge ([lipColor]) and sinks into it when pressed. The building
 * block of the home screen's buttons. Give it a size through [modifier].
 */
@Composable
fun RaisedSurface(
    onClick: () -> Unit,
    color: Color,
    lipColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    lip: Dp = 5.dp,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val sunk by animateFloatAsState(if (pressed) 0.8f else 0f, tween(80), label = "press")
    val click = LocalClickSound.current
    Box(
        modifier
            .squash(interaction)
            .focusRing(focused, shape, TcColors.TextPrimary)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, enabled = enabled) {
                click()
                onClick()
            },
    ) {
        Box(Modifier.fillMaxSize().padding(top = lip).clip(shape).background(lipColor))
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = lip)
                .offset { IntOffset(0, (sunk * lip.toPx()).roundToInt()) }
                .clip(shape)
                .background(color)
                .hoverWash(hovered, TcColors.Tint),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/** A raised pill with an icon and a word. */
@Composable
fun RaisedButton(
    text: String,
    glyph: Glyph,
    onClick: () -> Unit,
    color: Color,
    lipColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    style: TextStyle = TcType.Heading,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true,
) {
    val ink = TcColors.contentOn(color)
    RaisedSurface(onClick, color, lipColor, modifier.height(height), enabled = enabled) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            GlyphIcon(glyph, ink, size = iconSize)
            Spacer(Modifier.width(10.dp))
            Text(text, style = style, color = ink, maxLines = 1)
        }
    }
}

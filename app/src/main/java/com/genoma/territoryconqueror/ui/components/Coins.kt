package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TcType
import java.text.NumberFormat

/**
 * A gold coin. The same gold in every theme (a coin should always look like a coin); the darker
 * rim keeps it visible on pale and yellow backgrounds.
 */
@Composable
fun CoinIcon(modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(CoinRim, radius = r)
        drawCircle(CoinGold, radius = r * 0.8f)
        drawCircle(CoinRim.copy(alpha = 0.55f), radius = r * 0.52f, style = Stroke(width = r * 0.14f))
        // A small shine on the upper left.
        drawRoundRect(
            Color.White.copy(alpha = 0.7f),
            topLeft = Offset(r * 0.52f, r * 0.42f),
            size = Size(r * 0.2f, r * 0.5f),
            cornerRadius = CornerRadius(r * 0.1f, r * 0.1f),
        )
    }
}

/** 12345 -> "12,345" in the phone's language. */
fun formatCoins(amount: Int): String = NumberFormat.getIntegerInstance().format(amount)

/**
 * A coin balance in a small pill. Screen readers hear "1,250 coins".
 */
@Composable
fun CoinBadge(
    amount: Int,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    fontSize: TextUnit = TcType.Number.fontSize,
) {
    val shape = RoundedCornerShape(50)
    val text = formatCoins(amount)
    Row(
        modifier
            .clip(shape)
            .background(TcColors.Tint.copy(alpha = 0.06f))
            .border(1.dp, TcColors.Stroke, shape)
            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
            .clearAndSetSemantics { contentDescription = "$text coins" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoinIcon(size = iconSize)
        Spacer(Modifier.width(8.dp))
        Text(text, style = TcType.Number.copy(fontSize = fontSize), color = TcColors.TextPrimary)
    }
}

private val CoinGold = Color(0xFFFFC83D)
private val CoinRim = Color(0xFFC98A0B)

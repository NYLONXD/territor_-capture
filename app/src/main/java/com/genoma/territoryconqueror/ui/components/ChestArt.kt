package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform

/**
 * The treasure chest: oak planks, gold bands and a lock, with the white sticker edge the characters
 * have. [open] swings the lid back: 0 = closed, 1 = wide open, showing the red lining and the gold.
 */
@Composable
fun ChestImage(modifier: Modifier = Modifier, open: () -> Float = { 0f }) {
    Canvas(modifier) {
        val unit = size.minDimension / 112f
        translate((size.width - 100f * unit) / 2, (size.height - 100f * unit) / 2) {
            scale(unit, unit, Offset.Zero) { drawChest(open().coerceIn(0f, 1f)) }
        }
    }
}

/** On a 100 x 100 square. The lid's front turns up and away for the first half, then its inside shows. */
private fun DrawScope.drawChest(open: Float) {
    val front = (1f - open * 2f).coerceAtLeast(0f) // how much of the lid's front is seen
    val inside = (open * 2f - 1f).coerceAtLeast(0f) // and of its lining
    val line = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val sticker = Stroke(9f, join = StrokeJoin.Round)

    // The white edge behind everything.
    drawPath(BODY, Color.White, style = sticker)
    if (front > 0f) lidFront(front) { drawPath(LID, Color.White, style = sticker) }
    if (open > 0f) drawPath(MOUTH, Color.White, style = sticker)
    if (inside > 0f) lidInside(inside) { drawPath(LINING, Color.White, style = sticker) }

    if (inside > 0f) {
        lidInside(inside) {
            drawPath(LINING, WoodDark)
            drawPath(LINING, Gold, style = Stroke(5f, join = StrokeJoin.Round))
            scale(0.84f, 0.8f, Offset(50f, 43f)) {
                drawPath(LINING, Brush.verticalGradient(listOf(Color(0xFFB8323C), Color(0xFF7A1C2A)), 6f, 43f))
            }
            for (x in listOf(33f, 67f)) drawLine(Gold, Offset(x, 10f), Offset(x, 42f), 4f)
            drawPath(LINING, Outline, style = line)
        }
    }
    if (open > 0f) {
        drawPath(MOUTH, Color(0xFF2A1408))
        treasure()
        drawPath(MOUTH, Outline, style = line)
    }

    // The box.
    drawPath(BODY, Brush.verticalGradient(listOf(Wood, WoodDeep), 52f, 92f))
    for (y in listOf(65f, 78f)) drawLine(WoodDark, Offset(12f, y), Offset(88f, y), 1.8f)
    for ((x, y) in GRAIN) drawLine(WoodDark.copy(alpha = 0.55f), Offset(x, y), Offset(x + 9f, y), 1.3f, StrokeCap.Round)
    for (x in listOf(20f, 72f)) band(Offset(x, 52f), Size(8f, 40f))
    band(Offset(10f, 52f), Size(80f, 6f))
    drawRect(GoldDeep, Offset(12.5f, 87f), Size(75f, 4.5f))
    for (x in listOf(24f, 76f)) for (y in listOf(66f, 80f)) rivet(x, y)
    drawPath(BODY, Outline, style = line)

    if (front > 0f) {
        lidFront(front) {
            drawPath(LID, Brush.verticalGradient(listOf(Color(0xFFC98144), Wood), 18f, 52f))
            drawLine(WoodDark, Offset(12f, 36f), Offset(88f, 36f), 1.8f)
            drawLine(Color.White.copy(alpha = 0.28f), Offset(33f, 24.5f), Offset(66f, 24.5f), 3f, StrokeCap.Round)
            for (x in listOf(20f, 72f)) band(Offset(x, 20f), Size(8f, 32f))
            band(Offset(9f, 46f), Size(82f, 6f))
            for (x in listOf(24f, 76f)) rivet(x, 33f)
            drawPath(LID, Outline, style = line)
        }
    }

    // The lock hangs on the box.
    drawRoundRect(Outline, Offset(40f, 44.5f), Size(20f, 23f), androidx.compose.ui.geometry.CornerRadius(5f))
    drawRoundRect(Brush.verticalGradient(listOf(GoldLight, Gold, GoldDeep), 46f, 66f), Offset(42f, 46.5f), Size(16f, 19f), androidx.compose.ui.geometry.CornerRadius(3.6f))
    drawCircle(Outline, 3f, Offset(50f, 54f))
    drawLine(Outline, Offset(50f, 54f), Offset(50f, 60.5f), 2.8f, StrokeCap.Round)
}

private inline fun DrawScope.lidFront(seen: Float, crossinline draw: DrawScope.() -> Unit) = withTransform({
    translate(0f, -8f * (1f - seen))
    scale(1f - 0.08f * (1f - seen), seen.coerceAtLeast(0.02f), Offset(50f, 52f))
}) { draw() }

private inline fun DrawScope.lidInside(seen: Float, crossinline draw: DrawScope.() -> Unit) = withTransform({
    scale(1f, seen.coerceAtLeast(0.02f), Offset(50f, 43f))
}) { draw() }

/** Gold heaped up to the brim. */
private fun DrawScope.treasure() {
    for ((x, y) in COINS) {
        drawOval(Outline, Offset(x - 6.6f, y - 4.4f), Size(13.2f, 8.8f))
        drawOval(GoldDeep, Offset(x - 5.8f, y - 3.6f), Size(11.6f, 7.6f))
        drawOval(Gold, Offset(x - 5.8f, y - 3.8f), Size(11.6f, 6.4f))
        drawOval(GoldLight, Offset(x - 3f, y - 2.7f), Size(5f, 2.2f))
    }
}

private fun DrawScope.band(at: Offset, size: Size) {
    val across = size.width < size.height
    val brush = if (across) {
        Brush.horizontalGradient(listOf(GoldLight, Gold, GoldDeep), at.x, at.x + size.width)
    } else {
        Brush.verticalGradient(listOf(GoldLight, Gold, GoldDeep), at.y, at.y + size.height)
    }
    drawRect(Outline, at - Offset(0.9f, 0.9f), Size(size.width + 1.8f, size.height + 1.8f))
    drawRect(brush, at, size)
}

private fun DrawScope.rivet(x: Float, y: Float) {
    drawCircle(Outline, 2.1f, Offset(x, y))
    drawCircle(GoldLight, 1.3f, Offset(x - 0.2f, y - 0.2f))
}

private val Outline = Color(0xFF3B1F0E)
private val Wood = Color(0xFFB06A33)
private val WoodDeep = Color(0xFF8A4C22)
private val WoodDark = Color(0xFF6B3818)
private val Gold = Color(0xFFFFC83D)
private val GoldLight = Color(0xFFFFE79A)
private val GoldDeep = Color(0xFFD9930F)

private val BODY = Path().apply {
    moveTo(10f, 52f)
    lineTo(90f, 52f)
    lineTo(87.5f, 89f)
    quadraticTo(87.3f, 92f, 84f, 92f)
    lineTo(16f, 92f)
    quadraticTo(12.7f, 92f, 12.5f, 89f)
    close()
}
private val LID = Path().apply {
    moveTo(9f, 52f)
    lineTo(9f, 38f)
    cubicTo(9f, 26f, 18f, 19f, 30f, 19f)
    lineTo(70f, 19f)
    cubicTo(82f, 19f, 91f, 26f, 91f, 38f)
    lineTo(91f, 52f)
    close()
}

/** The lid standing open, seen from inside. */
private val LINING = Path().apply {
    moveTo(15f, 43f)
    lineTo(13f, 24f)
    cubicTo(13f, 11f, 22f, 5f, 33f, 5f)
    lineTo(67f, 5f)
    cubicTo(78f, 5f, 87f, 11f, 87f, 24f)
    lineTo(85f, 43f)
    close()
}

/** The opening between the back edge and the front edge. */
private val MOUTH = Path().apply {
    moveTo(15f, 43f)
    lineTo(85f, 43f)
    lineTo(90f, 53f)
    lineTo(10f, 53f)
    close()
}
private val GRAIN = listOf(33f to 71f, 58f to 73f, 45f to 84f, 60f to 61.5f)
private val COINS = listOf(
    27f to 46f, 40f to 44.5f, 52f to 43f, 64f to 44.5f, 75f to 46.5f, 33f to 42f, 46f to 39.5f, 59f to 40f, 69f to 42f,
    22f to 50f, 34f to 49f, 47f to 48f, 60f to 48.5f, 72f to 50f, 80f to 51f,
)

package com.genoma.territoryconqueror.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Small geometric icons drawn in code (keeps dependencies minimal and the style consistent). */
enum class Glyph { PAUSE, PLAY, BACK, NEXT, RESTART, HOME, SLIDERS, HELP, PEOPLE, STORE, PROFILE, LOCK, CHECK, GIFT, FLAG }

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Glyph.PAUSE -> {
                val barW = w * 0.2f
                val r = CornerRadius(barW / 2, barW / 2)
                drawRoundRect(color, Offset(w * 0.24f, w * 0.18f), Size(barW, w * 0.64f), r)
                drawRoundRect(color, Offset(w * 0.56f, w * 0.18f), Size(barW, w * 0.64f), r)
            }

            Glyph.PLAY -> {
                val path = Path().apply {
                    moveTo(w * 0.3f, w * 0.18f)
                    lineTo(w * 0.82f, w * 0.5f)
                    lineTo(w * 0.3f, w * 0.82f)
                    close()
                }
                drawPath(path, color)
                drawPath(path, color, style = Stroke(width = w * 0.08f, join = StrokeJoin.Round))
            }

            Glyph.BACK -> {
                val path = Path().apply {
                    moveTo(w * 0.6f, w * 0.2f)
                    lineTo(w * 0.3f, w * 0.5f)
                    lineTo(w * 0.6f, w * 0.8f)
                }
                drawPath(path, color, style = stroke)
            }

            Glyph.NEXT -> {
                val path = Path().apply {
                    moveTo(w * 0.4f, w * 0.2f)
                    lineTo(w * 0.7f, w * 0.5f)
                    lineTo(w * 0.4f, w * 0.8f)
                }
                drawPath(path, color, style = stroke)
            }

            Glyph.RESTART -> {
                drawArc(color, startAngle = -60f, sweepAngle = 300f, useCenter = false,
                    topLeft = Offset(w * 0.2f, w * 0.2f), size = Size(w * 0.6f, w * 0.6f), style = stroke)
                val path = Path().apply {
                    moveTo(w * 0.62f, w * 0.12f)
                    lineTo(w * 0.68f, w * 0.27f)
                    lineTo(w * 0.52f, w * 0.32f)
                }
                drawPath(path, color, style = stroke)
            }

            Glyph.HOME -> {
                val path = Path().apply {
                    moveTo(w * 0.18f, w * 0.48f)
                    lineTo(w * 0.5f, w * 0.2f)
                    lineTo(w * 0.82f, w * 0.48f)
                    moveTo(w * 0.28f, w * 0.42f)
                    lineTo(w * 0.28f, w * 0.8f)
                    lineTo(w * 0.72f, w * 0.8f)
                    lineTo(w * 0.72f, w * 0.42f)
                }
                drawPath(path, color, style = stroke)
            }

            Glyph.SLIDERS -> {
                val ys = floatArrayOf(0.28f, 0.5f, 0.72f)
                val knobs = floatArrayOf(0.62f, 0.36f, 0.56f)
                for (i in ys.indices) {
                    val y = w * ys[i]
                    drawLine(color, Offset(w * 0.18f, y), Offset(w * 0.82f, y), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                    drawCircle(color, radius = w * 0.09f, center = Offset(w * knobs[i], y))
                }
            }

            Glyph.HELP -> {
                drawCircle(color, radius = w * 0.4f, style = Stroke(width = w * 0.09f))
                val path = Path().apply {
                    moveTo(w * 0.38f, w * 0.4f)
                    cubicTo(w * 0.38f, w * 0.26f, w * 0.62f, w * 0.26f, w * 0.62f, w * 0.4f)
                    cubicTo(w * 0.62f, w * 0.5f, w * 0.5f, w * 0.5f, w * 0.5f, w * 0.6f)
                }
                drawPath(path, color, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
                drawCircle(color, radius = w * 0.055f, center = Offset(w * 0.5f, w * 0.72f))
            }

            Glyph.PEOPLE -> {
                // Two heads and shoulders: a friend standing just behind you.
                val thin = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.66f, w * 0.3f), style = thin)
                drawArc(color, startAngle = 200f, sweepAngle = 140f, useCenter = false,
                    topLeft = Offset(w * 0.5f, w * 0.5f), size = Size(w * 0.36f, w * 0.36f), style = thin)
                drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.38f, w * 0.36f))
                drawArc(color, startAngle = 180f, sweepAngle = 180f, useCenter = true,
                    topLeft = Offset(w * 0.14f, w * 0.56f), size = Size(w * 0.48f, w * 0.48f))
            }

            Glyph.STORE -> {
                // A shopping cart: handle, basket and two wheels.
                val handle = Path().apply {
                    moveTo(w * 0.08f, w * 0.2f)
                    lineTo(w * 0.22f, w * 0.2f)
                    lineTo(w * 0.32f, w * 0.62f)
                }
                drawPath(handle, color, style = Stroke(width = stroke.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                val basket = Path().apply {
                    moveTo(w * 0.25f, w * 0.3f)
                    lineTo(w * 0.9f, w * 0.3f)
                    lineTo(w * 0.8f, w * 0.62f)
                    lineTo(w * 0.32f, w * 0.62f)
                    close()
                }
                drawPath(basket, color)
                drawCircle(color, radius = w * 0.075f, center = Offset(w * 0.38f, w * 0.81f))
                drawCircle(color, radius = w * 0.075f, center = Offset(w * 0.74f, w * 0.81f))
            }

            Glyph.PROFILE -> {
                // One head and shoulders.
                drawCircle(color, radius = w * 0.17f, center = Offset(w * 0.5f, w * 0.34f))
                drawArc(color, startAngle = 180f, sweepAngle = 180f, useCenter = true,
                    topLeft = Offset(w * 0.2f, w * 0.58f), size = Size(w * 0.6f, w * 0.5f))
            }

            Glyph.GIFT -> {
                // A box with a ribbon and a bow.
                drawRoundRect(color, Offset(w * 0.14f, w * 0.34f), Size(w * 0.32f, w * 0.16f), CornerRadius(w * 0.04f))
                drawRoundRect(color, Offset(w * 0.54f, w * 0.34f), Size(w * 0.32f, w * 0.16f), CornerRadius(w * 0.04f))
                drawRoundRect(color, Offset(w * 0.2f, w * 0.56f), Size(w * 0.26f, w * 0.3f), CornerRadius(w * 0.05f))
                drawRoundRect(color, Offset(w * 0.54f, w * 0.56f), Size(w * 0.26f, w * 0.3f), CornerRadius(w * 0.05f))
                val bow = Stroke(width = w * 0.09f, cap = StrokeCap.Round)
                drawCircle(color, radius = w * 0.1f, center = Offset(w * 0.37f, w * 0.2f), style = bow)
                drawCircle(color, radius = w * 0.1f, center = Offset(w * 0.63f, w * 0.2f), style = bow)
            }

            Glyph.FLAG -> {
                drawLine(color, Offset(w * 0.26f, w * 0.14f), Offset(w * 0.26f, w * 0.88f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
                val flag = Path().apply {
                    moveTo(w * 0.26f, w * 0.16f)
                    quadraticTo(w * 0.45f, w * 0.06f, w * 0.6f, w * 0.18f)
                    quadraticTo(w * 0.72f, w * 0.27f, w * 0.88f, w * 0.18f)
                    lineTo(w * 0.88f, w * 0.52f)
                    quadraticTo(w * 0.72f, w * 0.62f, w * 0.58f, w * 0.52f)
                    quadraticTo(w * 0.44f, w * 0.43f, w * 0.26f, w * 0.54f)
                    close()
                }
                drawPath(flag, color)
            }

            Glyph.LOCK -> {
                drawArc(color, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(w * 0.32f, w * 0.16f), size = Size(w * 0.36f, w * 0.4f), style = stroke)
                drawLine(color, Offset(w * 0.32f, w * 0.36f), Offset(w * 0.32f, w * 0.46f), strokeWidth = stroke.width)
                drawLine(color, Offset(w * 0.68f, w * 0.36f), Offset(w * 0.68f, w * 0.46f), strokeWidth = stroke.width)
                drawRoundRect(color, Offset(w * 0.2f, w * 0.44f), Size(w * 0.6f, w * 0.42f), CornerRadius(w * 0.08f, w * 0.08f))
            }

            Glyph.CHECK -> {
                val path = Path().apply {
                    moveTo(w * 0.2f, w * 0.52f)
                    lineTo(w * 0.42f, w * 0.72f)
                    lineTo(w * 0.8f, w * 0.3f)
                }
                drawPath(path, color, style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

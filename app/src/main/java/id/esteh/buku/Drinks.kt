package id.esteh.buku

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*

data class Flavor(val name: String, val light: Color, val ink: Color, val drink: Color, val base: Color)
val flavors = listOf(
    Flavor("Teh", Color(0xFFFFEFC7), Color(0xFF904609), Color(0xFFFFBF43), Color(0xFFDD580D)),
    Flavor("Kopi", Color(0xFFFFE1CC), Color(0xFF74371F), Color(0xFFB86538), Color(0xFF502615)),
    Flavor("Stroberi", Color(0xFFFFDEEB), Color(0xFF9E275D), Color(0xFFFF97BA), Color(0xFFD93375)),
    Flavor("Taro", Color(0xFFEAE4FF), Color(0xFF56409A), Color(0xFFB3A6FF), Color(0xFF7050CE)),
    Flavor("Melon", Color(0xFFDFF4D0), Color(0xFF2D6721), Color(0xFFABE069), Color(0xFF258A59)),
    Flavor("Soda", Color(0xFFD5F1FF), Color(0xFF0A5F86), Color(0xFF68D8F6), Color(0xFF1578CC))
)

// Draw at any density without downloading product pictures.
@Composable
fun DrinkArt(style: Int, modifier: Modifier = Modifier) {
    val f = flavors[style]
    Canvas(modifier) {
        val scale = size.minDimension / 100f
        withTransform({
            translate((size.width - size.minDimension) / 2, (size.height - size.minDimension) / 2)
            scale(scale, scale, Offset.Zero)
        }) {
            fun rect(c: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
                drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))
            val cream = Color(0xFFFFFAEF)
            val shade = f.ink.copy(alpha = .18f)
            drawOval(shade, Offset(22f, 88f), Size(58f, 8f))
            rotate(8f, Offset(50f, 50f)) {
                val cup = Path().apply {
                    moveTo(21f, 29f); lineTo(79f, 29f); lineTo(72f, 82f)
                    quadraticBezierTo(71f, 90f, 63f, 90f); lineTo(37f, 90f)
                    quadraticBezierTo(29f, 90f, 28f, 82f); close()
                }
                drawPath(cup, cream)
                val liquid = Path().apply {
                    moveTo(25f, 38f); cubicTo(43f, 33f, 53f, 45f, 75f, 36f)
                    lineTo(69f, 82f); quadraticBezierTo(68f, 87f, 62f, 87f)
                    lineTo(38f, 87f); quadraticBezierTo(32f, 87f, 31f, 82f); close()
                }
                drawPath(liquid, Brush.verticalGradient(listOf(f.drink, f.base), 35f, 87f))
                rotate(16f, Offset(62f, 22f)) {
                    rect(Color(0xFF153F3C), 59f, 1f, 7f, 46f, 2f)
                    rect(Color.White.copy(alpha = .3f), 60f, 2f, 2f, 36f, 1f)
                }
                if (style == 1 || style == 3) {
                    drawCircle(cream, 12f, Offset(36f, 25f))
                    drawCircle(cream, 14f, Offset(53f, 19f))
                    drawCircle(cream, 10f, Offset(67f, 25f))
                    repeat(5) { drawCircle(f.base, 1.5f, Offset(36f + it * 7, 17f - it % 2 * 6)) }
                } else {
                    val fruit = Offset(29f, 22f)
                    drawCircle(cream, 15f, fruit)
                    drawCircle(if (style == 2) f.base else Color(0xFFB3DE39), 13f, fruit)
                    repeat(4) {
                        rotate(45f * it, fruit) {
                            drawLine(cream, Offset(17f, 22f), Offset(41f, 22f), 1.7f)
                        }
                    }
                }
                rect(shade, 21f, 28f, 58f, 6f, 3f)
                rect(cream, 17f, 22f, 66f, 9f, 4.5f)
                rect(shade, 21f, 28f, 58f, 2f, 1f)
                for ((x, y, angle) in listOf(Triple(36f, 44f, 15f), Triple(51f, 47f, -17f), Triple(66f, 42f, 25f))) {
                    rotate(angle, Offset(x, y)) {
                        rect(Color.White.copy(alpha = .55f), x-6f, y-6f, 12f, 12f, 3f)
                        rect(Color.White.copy(alpha = .6f), x-4f, y-4f, 7f, 2f, 1f)
                    }
                }
                if (style == 2 || style == 3 || style == 1) repeat(5) {
                    drawCircle(Color(0xFF402236), 3.1f, Offset(36f + it*7, 81f - (it%2)*3))
                }
                val face = if (style == 1) cream else Color(0xFF362024)
                for (x in listOf(40f, 60f)) rect(face, x-1.8f, 59f, 3.6f, 6f, 2f)
                drawArc(face, 15f, 150f, false, Offset(45f, 62f), Size(10f, 8f),
                    style = Stroke(2.7f, cap = StrokeCap.Round))
                drawLine(Color.White.copy(alpha = .42f), Offset(29f, 52f), Offset(32f, 75f), 3f, StrokeCap.Round)
            }
            for ((x, y, r) in listOf(Triple(13f, 59f, 5f), Triple(91f, 31f, 6f), Triple(80f, 72f, 4f))) {
                drawLine(cream, Offset(x-r,y), Offset(x+r,y), 2.6f, StrokeCap.Round)
                drawLine(cream, Offset(x,y-r), Offset(x,y+r), 2.6f, StrokeCap.Round)
            }
        }
    }
}

@Composable
fun Cup(style: Int, side: Dp = 54.dp) {
    Box(Modifier.size(side).background(flavors[style].light, RoundedCornerShape(side * .32f)),
        contentAlignment = Alignment.Center) {
        DrinkArt(style, Modifier.size(side * .85f))
    }
}

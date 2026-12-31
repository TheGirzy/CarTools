package app.odo.ui.parts

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import app.odo.data.BodyShape
import app.odo.ui.theme.Odo
import app.odo.ui.theme.OdoColors
import kotlin.math.PI
import kotlin.math.sin

val CarColors: List<Pair<String, Color>> = listOf(
    "Blue" to Color(0xFF3E8EDE),
    "Red" to Color(0xFFE5484D),
    "Green" to Color(0xFF3FAE74),
    "Yellow" to Color(0xFFF2B51D),
    "Orange" to Color(0xFFE8793A),
    "Purple" to Color(0xFF8B6BD9),
    "Brown" to Color(0xFF9A6B4B),
    "White" to Color(0xFFF1F1EE),
    "Silver" to Color(0xFFA9AFBC),
    "Black" to Color(0xFF4A4E5C),
)

private val Ink = Color(0xFF0C0D11)
private const val CAR_WIDTH = 240f
private const val CAR_HEIGHT = 116f

@Composable
fun CarScene(color: Color, shape: BodyShape, driving: Boolean, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "scene")
    val travel by loop.animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (driving) 1600 else 5200, easing = LinearEasing)), label = "travel",
    )
    val blink by loop.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                1f at 0
                1f at 3800
                0.1f at 3930
                1f at 4060
            },
            RepeatMode.Restart,
        ),
        label = "blink",
    )
    val colors = Odo.colors
    Canvas(modifier.clipToBounds()) {
        drawScenery(colors, if (driving) travel else 0f)
        val unit = minOf(size.width * 0.72f / CAR_WIDTH, size.height * 0.68f / CAR_HEIGHT)
        val bounce = if (driving) sin(travel * 2 * PI * 4).toFloat() * 1.2f else sin(travel * 2 * PI).toFloat() * 0.8f
        val left = (size.width - CAR_WIDTH * unit) / 2
        val top = size.height * 0.9f - CAR_HEIGHT * unit
        translate(left, top) {
            scale(unit, unit, Offset.Zero) { drawCar(color, shape, blink, if (driving) travel * 720f else 0f, bounce) }
        }
    }
}

@Composable
fun SmallCar(color: Color, shape: BodyShape, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = minOf(size.width / CAR_WIDTH, size.height / CAR_HEIGHT)
        translate((size.width - CAR_WIDTH * unit) / 2, (size.height - CAR_HEIGHT * unit) / 2) {
            scale(unit, unit, Offset.Zero) { drawCar(color, shape, 1f, 0f, 0f) }
        }
    }
}

private fun DrawScope.drawScenery(colors: OdoColors, travel: Float) {
    drawRect(colors.sky)
    val sun = Offset(size.width * 0.84f, size.height * 0.24f)
    val sunRadius = size.height * 0.1f
    if (colors.dark) {
        drawCircle(Color(0xFFFFF0C2), sunRadius, sun)
        drawCircle(colors.sky, sunRadius * 0.85f, sun + Offset(-sunRadius * 0.5f, -sunRadius * 0.25f))
        listOf(0.08f to 0.2f, 0.22f to 0.1f, 0.37f to 0.24f, 0.55f to 0.09f, 0.68f to 0.2f, 0.95f to 0.12f).forEach { (x, y) ->
            drawCircle(Color(0xFFFFF0C2), size.height * 0.009f, Offset(size.width * x, size.height * y))
        }
    } else {
        drawCircle(colors.brand, sunRadius, sun)
        listOf(0.12f to 0.2f, 0.42f to 0.13f).forEach { (x, y) ->
            val at = Offset(size.width * x, size.height * y)
            drawCircle(Color.White, size.height * 0.06f, at)
            drawCircle(Color.White, size.height * 0.08f, at + Offset(size.height * 0.08f, -size.height * 0.02f))
            drawCircle(Color.White, size.height * 0.055f, at + Offset(size.height * 0.16f, 0f))
        }
    }
    val width = size.width
    translate(-travel * width / 2, 0f) {
        repeat(4) { index ->
            val x = index * width / 2
            drawOval(colors.hill, Offset(x - width * 0.1f, size.height * 0.52f), Size(width * 0.42f, size.height * 0.7f))
            drawOval(lerp(colors.hill, colors.sky, 0.35f), Offset(x + width * 0.17f, size.height * 0.62f), Size(width * 0.36f, size.height * 0.5f))
        }
    }
    drawRect(colors.road, Offset(0f, size.height * 0.84f), Size(width, size.height * 0.16f))
    drawRect(Ink, Offset(0f, size.height * 0.84f), Size(width, size.height * 0.012f))
    val dash = width / 6
    repeat(9) { index ->
        drawRoundRect(
            Color(0xFFFFF0C2).copy(alpha = 0.7f),
            Offset((index - travel * 3) * dash, size.height * 0.935f),
            Size(dash * 0.5f, size.height * 0.018f),
            CornerRadius(size.height * 0.01f),
        )
    }
}

private class CabinLine(val rearBase: Offset, val rearTop: Offset, val frontTop: Offset, val frontBase: Offset, val deck: Float)

private fun cabin(shape: BodyShape) = when (shape) {
    BodyShape.HATCHBACK -> CabinLine(Offset(28f, 58f), Offset(46f, 22f), Offset(138f, 22f), Offset(178f, 58f), 56f)
    BodyShape.ESTATE -> CabinLine(Offset(16f, 58f), Offset(26f, 24f), Offset(138f, 24f), Offset(176f, 58f), 56f)
    BodyShape.SEDAN -> CabinLine(Offset(48f, 58f), Offset(78f, 24f), Offset(136f, 24f), Offset(174f, 58f), 56f)
    BodyShape.SUV -> CabinLine(Offset(18f, 52f), Offset(30f, 12f), Offset(142f, 12f), Offset(176f, 52f), 48f)
    BodyShape.VAN -> CabinLine(Offset(13f, 54f), Offset(15f, 8f), Offset(152f, 8f), Offset(196f, 54f), 50f)
}

private fun DrawScope.drawCar(color: Color, shape: BodyShape, eyesOpen: Float, wheelTurn: Float, bounce: Float) {
    val line = cabin(shape)
    val shade = lerp(color, Ink, 0.22f)
    val outline = Stroke(4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawOval(Ink.copy(alpha = 0.35f), Offset(16f, 104f), Size(212f, 12f))
    translate(0f, bounce) {
        val roof = Path().apply {
            moveTo(line.rearBase.x, line.rearBase.y + 8)
            quadraticTo(line.rearTop.x - 6, line.rearTop.y, line.rearTop.x + 16, line.rearTop.y)
            lineTo(line.frontTop.x - 10, line.frontTop.y)
            quadraticTo(line.frontTop.x + 6, line.frontTop.y, line.frontBase.x, line.frontBase.y + 8)
            close()
        }
        drawPath(roof, color)
        drawPath(roof, Ink, style = outline)

        val body = Path().apply {
            moveTo(22f, line.deck)
            lineTo(196f, line.deck)
            quadraticTo(230f, line.deck + 3, 232f, line.deck + 24)
            lineTo(232f, 86f)
            quadraticTo(232f, 96f, 222f, 96f)
            lineTo(18f, 96f)
            quadraticTo(8f, 96f, 8f, 86f)
            lineTo(8f, line.deck + 14)
            quadraticTo(8f, line.deck, 22f, line.deck)
            close()
        }
        drawPath(body, color)
        drawRoundRect(shade, Offset(10f, 82f), Size(220f, 12f), CornerRadius(6f))
        drawPath(body, Ink, style = outline)

        drawGlass(line, shape)
        drawFace(line, eyesOpen)
        drawLine(Ink.copy(alpha = 0.55f), Offset(98f, line.deck + 4), Offset(98f, 84f), 2.5f, StrokeCap.Round)
        drawLine(Ink, Offset(108f, line.deck + 12), Offset(120f, line.deck + 12), 3.5f, StrokeCap.Round)
        drawRoundRect(Color(0xFFE5484D), Offset(7f, line.deck + 13), Size(9f, 14f), CornerRadius(4f))
        drawRoundRect(Ink, Offset(7f, line.deck + 13), Size(9f, 14f), CornerRadius(4f), style = Stroke(2.5f))
        drawCircle(Color(0xFFFFF3C4), 8f, Offset(221f, line.deck + 17))
        drawCircle(Ink, 8f, Offset(221f, line.deck + 17), style = Stroke(3f))
        val smile = Path().apply {
            moveTo(203f, 80f)
            quadraticTo(214f, 91f, 226f, 81f)
        }
        drawPath(smile, Ink, style = Stroke(3.5f, cap = StrokeCap.Round))
        drawCircle(Color(0xFFFF8A8A).copy(alpha = 0.6f), 4.5f, Offset(199f, 76f))
    }
    listOf(58f, 176f).forEach { drawWheel(Offset(it, 94f), wheelTurn) }
}

private fun DrawScope.drawGlass(line: CabinLine, shape: BodyShape) {
    val glass = Color(0xFFD8F0FF)
    val top = line.rearTop.y + 7
    val bottom = line.deck - 1
    val frontWindow = Path().apply {
        moveTo(104f, bottom)
        lineTo(104f, top + 4)
        quadraticTo(104f, top, 108f, top)
        lineTo(line.frontTop.x - 8, top)
        quadraticTo(line.frontTop.x, top, line.frontBase.x - 11, bottom)
        close()
    }
    val rearWindow = Path().apply {
        moveTo(line.rearBase.x + 13, bottom)
        quadraticTo(line.rearTop.x + 4, top, line.rearTop.x + 18, top)
        lineTo(90f, top)
        quadraticTo(94f, top, 94f, top + 4)
        lineTo(94f, bottom)
        close()
    }
    val windows = if (shape == BodyShape.VAN) listOf(frontWindow) else listOf(rearWindow, frontWindow)
    windows.forEach {
        drawPath(it, glass)
        drawPath(it, Ink, style = Stroke(3.5f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawFace(line: CabinLine, open: Float) {
    val top = line.rearTop.y + 7
    val centerY = (top + line.deck) / 2 + 1
    listOf(122f, 141f).forEach { x ->
        val height = 21f * open
        drawOval(Color.White, Offset(x - 8, centerY - height / 2), Size(16f, height))
        drawOval(Ink, Offset(x - 8, centerY - height / 2), Size(16f, height), style = Stroke(2.8f))
        if (open > 0.5f) {
            drawCircle(Ink, 4.4f, Offset(x + 2.6f, centerY + 1))
            drawCircle(Color.White, 1.5f, Offset(x + 4.2f, centerY - 1))
        }
    }
}

private fun DrawScope.drawWheel(center: Offset, turn: Float) {
    drawCircle(Ink, 20f, center)
    drawCircle(Color(0xFF3A3E4D), 15.5f, center)
    drawCircle(Color(0xFFD9DCE5), 10f, center)
    rotate(turn, center) {
        repeat(5) { index ->
            rotate(index * 72f, center) { drawLine(Color(0xFF7A7F90), center, center + Offset(0f, -8.5f), 3f, StrokeCap.Round) }
        }
    }
    drawCircle(Ink, 2.8f, center)
}

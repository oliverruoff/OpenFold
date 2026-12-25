package dev.openfold

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val patternCount = 8
private const val columns = 48
private const val rows = 32
private const val glyphs = "   .,:-+o*"

@Composable
internal fun AsciiBackground(modifier: Modifier) {
    val dark = LocalTones.current.dark
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val phase = if (lifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
        rememberInfiniteTransition(label = "ASCII").animateFloat(
            initialValue = 0f, targetValue = patternCount.toFloat(),
            animationSpec = infiniteRepeatable(tween(144_000, easing = LinearEasing)),
            label = "Pattern and drift"
        )
    } else null

    Spacer(modifier.drawWithCache {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            textSize = 11.dp.toPx()
            color = if (dark) android.graphics.Color.WHITE else android.graphics.Color.BLACK
        }
        val cellWidth = paint.measureText("M").roundToInt().coerceAtLeast(1)
        val cellHeight = 14.dp.roundToPx().coerceAtLeast(1)
        val width = cellWidth * columns
        val height = cellHeight * rows
        val baseline = (cellHeight - paint.ascent() - paint.descent()) / 2f
        val brushes = List(patternCount) { index ->
            val tile = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
            val canvas = Canvas(tile)
            for (row in 0 until rows) {
                val line = CharArray(columns) { col -> patternGlyph(index, col, row) }
                canvas.drawText(line, 0, line.size, 0f, row * cellHeight + baseline, paint)
            }
            ShaderBrush(ImageShader(tile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
        }
        val ink = androidx.compose.ui.graphics.ColorFilter.tint(if (dark) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Black)
        val opacity = if (dark) 0.095f else 0.075f
        onDrawBehind {
            val position = phase?.value ?: 0f
            val index = position.toInt() % patternCount
            val fraction = position - position.toInt()
            val fade = ((fraction - 0.58f) / 0.42f).coerceIn(0f, 1f)
            val mix = fade * fade * (3f - 2f * fade)
            val dx = -width * position / patternCount
            val dy = -height * position / patternCount
            translate(dx, dy) {
                val origin = Offset(-dx, -dy)
                drawRect(brushes[index], topLeft = origin, size = size, alpha = opacity * (1f - mix), colorFilter = ink)
                if (mix > 0f) {
                    drawRect(brushes[(index + 1) % patternCount], topLeft = origin, size = size, alpha = opacity * mix, colorFilter = ink)
                }
            }
        }
    })
}

private fun patternGlyph(pattern: Int, column: Int, row: Int): Char {
    val x = column * (2 * PI / columns)
    val y = row * (2 * PI / rows)
    val radius = sqrt((column - columns / 2.0) * (column - columns / 2.0) + (row - rows / 2.0) * (row - rows / 2.0))
    val value = when (pattern) {
        0 -> sin(3 * y + 1.8 * sin(x)) * cos(x - y)
        1 -> cos(radius * 0.86) * (1 - radius / 30).coerceAtLeast(0.0)
        2 -> sin(2 * x + 3 * y) * cos(4 * x - y)
        3 -> (cos(6 * x) + cos(4 * y) + cos(2 * x - 2 * y)) / 3
        4 -> cos(4 * y + 2.6 * abs(sin(2 * x)))
        5 -> sin(column * 23.17 + row * 17.41) * cos(row * 2.73 - column * 7.31)
        6 -> sin(2 * x + 2.4 * cos(2 * y)) * sin(2 * y + x)
        else -> cos(7 * x - 4 * y) * cos(x + 2 * y)
    }
    val density = ((value + 1) * 0.5 * (glyphs.length - 1)).toInt()
    return glyphs[density.coerceIn(glyphs.indices)]
}

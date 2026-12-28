package app.gymtracker.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import app.gymtracker.domain.Exercise

/** One stroke of a drawing on a 100 × 100 square; `tools/exercise_icons.py` writes them and says what each letter is. */
class IconStroke(val kind: Char, val color: Char, val size: Float, val width: Float, val points: List<Pair<Float, Float>>)

fun parseIcons(text: String): List<List<IconStroke>> = text.trim().lines().map { line ->
    line.split(';').map { item ->
        val parts = item.split(' ')
        val sizes = parts[1].split('/').map(String::toFloat)
        IconStroke(parts[0][0], parts[0][1], sizes[0], sizes.getOrElse(1) { 0f }, parts.drop(2).map { p -> p.split(',').let { it[0].toFloat() to it[1].toFloat() } })
    }
}

private var icons: List<List<IconStroke>>? = null
private fun icons(context: Context) = icons ?: parseIcons(context.assets.open("exercise-icons.txt").use { it.readBytes().decodeToString() }).also { icons = it }

private val light = mapOf('b' to Color(0xFF8FA3B8), 'f' to Color(0xFFBCC9D6), 'm' to Color(0xFFFF6B4A), 'e' to Color(0xFF33455A), 'g' to Color(0xFFA9B8C8), 'h' to Color(0xFFDCE4EC))
private val dark = mapOf('b' to Color(0xFF8FA3B8), 'f' to Color(0xFF5F748A), 'm' to Color(0xFFFF6B4A), 'e' to Color(0xFFDCE6F0), 'g' to Color(0xFF5A6F86), 'h' to Color(0xFF33455A))

/** The exercise's own drawing, with the muscle it works in orange; one the user created shows its muscle instead. */
@Composable
fun ExerciseIcon(exercise: Exercise, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val strokes = remember(exercise.id, exercise.custom) { if (exercise.custom) null else icons(context).getOrNull((exercise.id - 1).toInt()) }
    if (strokes == null) return BadgeIcon(badgeOf(exercise.bodyPart), HIGHLIGHT, size, modifier)
    val night = MaterialTheme.colorScheme.background.luminance() < .5f
    val colors = if (night) dark else light
    Box(modifier.size(size).clip(RoundedCornerShape(size * .33f)).background(if (night) Color(0xFF1D3247) else Color(0xFFE3F2FE)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * .88f)) { strokes.forEach { draw(it, colors.getValue(it.color)) } }
    }
}

private fun DrawScope.draw(stroke: IconStroke, color: Color) {
    val unit = size.width / 100
    val points = stroke.points.map { (x, y) -> Offset(x * unit, y * unit) }
    when (stroke.kind) {
        'C' -> drawCircle(color, stroke.size * unit, points[0])
        'O' -> drawCircle(color, stroke.size * unit, points[0], style = Stroke(stroke.width * unit))
        else -> {
            val path = Path().apply {
                points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                if (stroke.kind == 'G') close()
            }
            if (stroke.kind == 'G') drawPath(path, color, style = Fill)
            drawPath(path, color, style = Stroke(stroke.size * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

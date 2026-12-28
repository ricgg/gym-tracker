package app.gymtracker.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import app.gymtracker.domain.Exercise
import app.gymtracker.domain.t

/** One stroke of a drawing on a 100 × 100 square; `tools/exercise_icons.py` writes them and says what each letter is. */
class IconStroke(val kind: Char, val color: Char, val size: Float, val width: Float, val points: List<Pair<Float, Float>>)

fun parseIcons(text: String): List<List<IconStroke>> = text.trim().lines().map(::parseIcon)

private fun parseIcon(line: String): List<IconStroke> = line.split(';').map { item ->
    val parts = item.split(' ')
    val sizes = parts[1].split('/').map(String::toFloat)
    IconStroke(parts[0][0], parts[0][1], sizes[0], sizes.getOrElse(1) { 0f }, parsePoints(parts.drop(2)))
}

private fun parsePoints(texts: List<String>) = texts.map { p -> p.split(',').let { it[0].toFloat() to it[1].toFloat() } }

/** A drawing at several moments: back and forth, or round and round, in `periodMs`. */
class Motion(val turns: Boolean, val periodMs: Int, val frames: List<List<IconStroke>>) {
    /** Left, top and side of the square that holds every moment. */
    val box: Triple<Float, Float, Float>

    init {
        val reach = frames.flatMap { f -> f.flatMap { s -> val r = if (s.kind == 'C') s.size else if (s.kind == 'O') s.size + s.width / 2 else s.size / 2; s.points.map { (x, y) -> floatArrayOf(x - r, y - r, x + r, y + r) } } }
        val left = reach.minOf { it[0] }; val top = reach.minOf { it[1] }; val right = reach.maxOf { it[2] }; val bottom = reach.maxOf { it[3] }
        val side = maxOf(right - left, bottom - top)
        box = Triple((left + right - side) / 2, (top + bottom - side) / 2, side)
    }

    fun at(ms: Long): List<IconStroke> {
        val turn = (ms % periodMs) / periodMs.toFloat()
        val place = if (turns) turn * frames.size else (1 - kotlin.math.cos(turn * 2 * Math.PI.toFloat())) / 2 * (frames.size - 1)
        val i = place.toInt().coerceAtMost(frames.size - 1)
        val from = frames[i]
        val to = frames[if (turns) (i + 1) % frames.size else minOf(i + 1, frames.size - 1)]
        val share = place - i
        return from.mapIndexed { n, s -> IconStroke(s.kind, s.color, s.size, s.width, s.points.mapIndexed { m, p -> val q = to[n].points[m]; p.first + (q.first - p.first) * share to p.second + (q.second - p.second) * share }) }
    }
}

fun parseMotion(line: String): Motion {
    val parts = line.split('|')
    val first = parseIcon(parts[1])
    val rest = parts.drop(2).map { frame ->
        val points = parsePoints(frame.split(' ')).iterator()
        first.map { s -> IconStroke(s.kind, s.color, s.size, s.width, s.points.map { points.next() }) }
    }
    return Motion(parts[0][0] == 'c', parts[0].drop(1).toInt(), listOf(first) + rest)
}

/** Its own drawing or, for a custom exercise, the one it borrows, if any. */
private val Exercise.drawnAs: Long? get() = if (custom) drawing else id

private fun motion(context: Context, exercise: Exercise): Motion? = exercise.drawnAs?.let { line ->
    context.assets.open("exercise-motion.txt").bufferedReader().useLines { it.drop((line - 1).toInt()).firstOrNull() }?.takeIf { it.isNotBlank() }?.let(::parseMotion)
}

/** The drawing doing the exercise; a tap stops it. Still when the phone has animations turned off. */
@Composable
fun ExerciseMotion(exercise: Exercise, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val motion = remember(exercise.drawnAs) { motion(context, exercise) } ?: return ExerciseIcon(exercise, size, modifier)
    val allowed = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
    var playing by remember { mutableStateOf(allowed) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playing) {
        var last = 0L
        while (playing) withFrameMillis { now -> if (last != 0L) elapsed += now - last; last = now }
    }
    val night = MaterialTheme.colorScheme.background.luminance() < .5f
    val colors = if (night) dark else light
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * .2f)).background(if (night) Color(0xFF1D3247) else Color(0xFFE3F2FE))
            .clickable(onClickLabel = if (playing) t("Parar", "Stop") else t("Mover", "Play")) { playing = !playing },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * .88f)) {
            val (left, top, side) = motion.box
            val unit = this.size.width / side
            translate(-left * unit, -top * unit) { motion.at(elapsed).forEach { draw(it, colors.getValue(it.color), unit) } }
        }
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
    val strokes = remember(exercise.drawnAs) { exercise.drawnAs?.let { icons(context).getOrNull((it - 1).toInt()) } }
    if (strokes == null) return BadgeIcon(badgeOf(exercise.bodyPart), HIGHLIGHT, size, modifier)
    val night = MaterialTheme.colorScheme.background.luminance() < .5f
    val colors = if (night) dark else light
    Box(modifier.size(size).clip(RoundedCornerShape(size * .33f)).background(if (night) Color(0xFF1D3247) else Color(0xFFE3F2FE)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * .88f)) { val unit = this.size.width / 100; strokes.forEach { draw(it, colors.getValue(it.color), unit) } }
    }
}

private fun DrawScope.draw(stroke: IconStroke, color: Color, unit: Float) {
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

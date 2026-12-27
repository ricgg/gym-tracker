package app.gymtracker.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import app.gymtracker.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

const val CELEBRATION_MS = 2600L
private val Gold = Color(0xFFF8C630)

/** Through the media volume, as a silenced phone would otherwise swallow it; there is a setting to turn it off. */
fun playChime(context: Context) {
    val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    val player = MediaPlayer.create(context.applicationContext, R.raw.chime, attributes, 0) ?: return
    player.setOnCompletionListener { it.release() }
    player.start()
}

/** Three stars that pop in one after another. */
@Composable
fun Stars(animate: Boolean) = Row(verticalAlignment = Alignment.Bottom) {
    listOf(Triple(44, -12f, 0L), Triple(76, 0f, 180L), Triple(44, 12f, 360L)).forEach { (size, tilt, wait) ->
        val scale = remember { Animatable(if (animate) 0f else 1f) }
        LaunchedEffect(Unit) {
            if (!animate) return@LaunchedEffect
            delay(wait)
            scale.animateTo(1f, spring(dampingRatio = .38f, stiffness = 260f))
        }
        Icon(Icons.Default.Star, null, Modifier.size(size.dp).scale(scale.value).rotate(tilt + (1 - scale.value) * 120), tint = Gold)
    }
}

private class Piece(val angle: Double, val speed: Float, val size: Float, val spin: Float, val color: Color)

private val star = Path().apply {
    repeat(10) { i ->
        val r = if (i % 2 == 0) 1.0 else .45
        val a = -PI / 2 + i * PI / 5
        if (i == 0) moveTo((r * cos(a)).toFloat(), (r * sin(a)).toFloat()) else lineTo((r * cos(a)).toFloat(), (r * sin(a)).toFloat())
    }
    close()
}

/** Little stars bursting from the big ones and falling off the screen. It takes no touches. */
@Composable
fun Confetti() {
    val pieces = remember {
        val colors = listOf(Gold, Color(0xFF35A7FF), Green, Color(0xFFFF6470), Color(0xFF9B51E0))
        List(70) { Piece(Random.nextDouble(-PI, 0.0), Random.nextFloat() * .9f + .35f, Random.nextFloat() * 6 + 5, Random.nextFloat() * 900 - 450, colors[it % colors.size]) }
    }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(3f, tween(3000, easing = LinearEasing)) }
    val t = time.value
    if (t >= 3f) return
    Canvas(Modifier.fillMaxSize()) {
        val origin = Offset(size.width / 2, 130.dp.toPx())
        for (p in pieces) {
            val x = origin.x + (cos(p.angle) * p.speed * t * size.width * .75f).toFloat()
            val y = origin.y + (sin(p.angle) * p.speed * t * size.height * .45f).toFloat() + t * t * size.height * .22f
            val scale = p.size.dp.toPx()
            drawContext.canvas.save()
            drawContext.canvas.translate(x, y)
            drawContext.canvas.rotate(p.spin * t)
            drawContext.canvas.scale(scale, scale)
            drawPath(star, p.color.copy(alpha = ((3f - t) / .8f).coerceIn(0f, 1f)))
            drawContext.canvas.restore()
        }
    }
}

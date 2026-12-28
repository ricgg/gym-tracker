package app.gymtracker.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gymtracker.domain.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/** The flame heats up with the days: yellow, orange, red, magenta and, from a month on, purple. */
private val HEAT = listOf(1 to Color(0xFFFFC93C), 3 to Color(0xFFFF9A2E), 7 to Color(0xFFFF5A36), 14 to Color(0xFFE83E8C), 30 to Color(0xFF8E3DF5))
private val GOALS = listOf(3, 7, 14, 30, 50, 100, 200, 365)

fun heatOf(days: Int): Color {
    if (days <= 0) return Color(0xFF8794A1)
    val next = HEAT.indexOfFirst { it.first > days }
    if (next < 0) return HEAT.last().second
    val (from, a) = HEAT[next - 1]
    val (to, b) = HEAT[next]
    return lerp(a, b, (days - from).toFloat() / (to - from))
}

@Composable
fun StreakCard(history: List<Workout>) {
    val today = LocalDate.now()
    val days = remember(history) { history.map { dayOf(it.startedAt) }.toSet() }
    val (current, best) = remember(days, today) { streak(days, today) }
    val heat = heatOf(current)
    val done = today in days
    val goal = GOALS.firstOrNull { it > current }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(heat.copy(alpha = .30f), heat.copy(alpha = .08f))))
            .border(1.5.dp, heat.copy(alpha = .55f), RoundedCornerShape(26.dp)).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Flame(heat, lit = current > 0, Modifier.size(82.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$current", fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.Black)
                    Text(if (current == 1) t("día de racha", "day streak") else t("días de racha", "day streak"), Modifier.padding(start = 8.dp, bottom = 7.dp), fontWeight = FontWeight.SemiBold)
                }
                Text(
                    when {
                        current == 0 -> t("Entrena hoy y enciende la llama", "Train today and light the flame")
                        !done -> t("Entrena hoy para no perderla", "Train today to keep it")
                        current >= 30 -> t("Llama morada. Imparable.", "Purple flame. Unstoppable.")
                        else -> t("¡Hoy ya has cumplido!", "Today is done!")
                    },
                    fontSize = 14.sp,
                )
                if (best > 0) Muted(t("Mejor racha: $best ${if (best == 1) "día" else "días"}", "Best streak: $best ${if (best == 1) "day" else "days"}"))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            (0L..6L).map(monday::plusDays).forEach { day ->
                val trained = day in days
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.dayOfWeek.getDisplayName(TextStyle.NARROW, Lang.locale), fontSize = 12.sp, fontWeight = if (day == today) FontWeight.Black else FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(if (trained) heatOf(current.coerceAtLeast(1)) else MaterialTheme.colorScheme.surfaceVariant)
                            .then(if (day == today && !trained) Modifier.border(2.dp, heat, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) { if (trained) Icon(Icons.Default.Check, t("Entrenado", "Trained"), Modifier.size(18.dp), tint = Color.White) }
                }
            }
        }
        if (goal != null) {
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator({ current.toFloat() / goal }, Modifier.fillMaxWidth().height(9.dp).clip(CircleShape), color = heat, trackColor = MaterialTheme.colorScheme.surfaceVariant, gapSize = 0.dp, drawStopIndicator = {})
            Spacer(Modifier.height(4.dp))
            Muted(t("Próxima meta: $goal días", "Next goal: $goal days"))
        }
    }
}

private fun flame(sway: Float) = Path().apply {
    moveTo(.50f + sway, .02f)
    cubicTo(.56f + sway * .6f, .22f, .86f, .36f, .86f, .64f)
    cubicTo(.86f, .85f, .70f, .98f, .50f, .98f)
    cubicTo(.30f, .98f, .14f, .85f, .14f, .64f)
    cubicTo(.14f, .50f, .22f, .40f, .30f, .32f)
    cubicTo(.32f, .42f, .37f, .46f, .42f, .46f)
    cubicTo(.48f, .34f, .40f, .18f, .50f + sway, .02f)
    close()
}

@Composable
private fun Flame(color: Color, lit: Boolean, modifier: Modifier) {
    val flicker = rememberInfiniteTransition(label = "flame")
    val sway by flicker.animateFloat(-.045f, .045f, infiniteRepeatable(tween(620, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
    val breath by flicker.animateFloat(.95f, 1.04f, infiniteRepeatable(tween(430, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    Canvas(modifier) {
        val outer = flame(if (lit) sway else 0f)
        val stretch = if (lit) breath else 1f
        withTransform({ scale(size.width, size.height * stretch, Offset(0f, 0f)); translate(0f, (1 - stretch) / stretch) }) {
            drawPath(outer, Brush.verticalGradient(listOf(color, lerp(color, Color.Black, .18f)), 0f, 1f))
        }
        withTransform({ translate(size.width * .25f, size.height * .46f); scale(size.width * .5f, size.height * .5f * stretch, Offset(0f, 0f)); translate(0f, (1 - stretch) / stretch) }) {
            drawPath(flame(if (lit) -sway else 0f), lerp(color, Color.White, .62f))
        }
    }
}

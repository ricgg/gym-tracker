package app.gymtracker.ui

import app.gymtracker.domain.t
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.gymtracker.domain.BodyPart
import app.gymtracker.domain.Category

/** x, y, width, height on a 100 × 200 figure; mirrored for the other side unless centred. */
class Muscle(val part: BodyPart?, val x: Float, val y: Float, val w: Float, val h: Float, val centred: Boolean = false)

val FRONT = listOf(
    Muscle(null, 40f, 2f, 20f, 24f, true), Muscle(null, 45f, 26f, 10f, 8f, true),
    Muscle(BodyPart.SHOULDERS, 20f, 35f, 14f, 15f), Muscle(BodyPart.CHEST, 35f, 36f, 14.5f, 19f), Muscle(BodyPart.BICEPS, 17f, 52f, 11f, 23f),
    Muscle(BodyPart.FOREARMS, 13f, 77f, 10f, 26f), Muscle(BodyPart.CORE, 37f, 57f, 26f, 38f, true),
    Muscle(BodyPart.QUADS, 33f, 98f, 16f, 48f), Muscle(BodyPart.CALVES, 35f, 152f, 11f, 42f),
)
val BACKSIDE = listOf(
    Muscle(null, 40f, 2f, 20f, 24f, true), Muscle(null, 45f, 26f, 10f, 8f, true),
    Muscle(BodyPart.SHOULDERS, 20f, 35f, 14f, 15f), Muscle(BodyPart.BACK, 35f, 36f, 14.5f, 48f), Muscle(BodyPart.TRICEPS, 17f, 52f, 11f, 23f),
    Muscle(BodyPart.FOREARMS, 13f, 77f, 10f, 26f), Muscle(BodyPart.GLUTES, 33f, 87f, 16f, 20f),
    Muscle(BodyPart.HAMSTRINGS, 33f, 109f, 16f, 38f), Muscle(BodyPart.CALVES, 35f, 152f, 11f, 42f),
)

fun DrawScope.drawFigure(figure: List<Muscle>, unit: Float, origin: Offset = Offset.Zero, color: (BodyPart?) -> Color) = figure.forEach { m ->
    val round = CornerRadius(minOf(m.w, m.h) * unit * .45f)
    val shape = Size(m.w * unit, m.h * unit)
    drawRoundRect(color(m.part), origin + Offset(m.x * unit, m.y * unit), shape, round)
    if (!m.centred) drawRoundRect(color(m.part), origin + Offset((100 - m.x - m.w) * unit, m.y * unit), shape, round)
}

/** A template's icon. `id` is what is saved: never rename one. */
class Badge(val id: String, private val es: String, private val en: String, val parts: Set<BodyPart> = emptySet(), val back: Boolean = false, val top: Float = 0f, val vector: ImageVector? = null, val draw: (DrawScope.(Color) -> Unit)? = null) {
    val label: String get() = t(es, en)
}

private val LEGS = setOf(BodyPart.QUADS, BodyPart.CALVES)

val BODY_BADGES = listOf(
    Badge("chest", "Pecho", "Chest", setOf(BodyPart.CHEST)),
    Badge("back", "Espalda", "Back", setOf(BodyPart.BACK), back = true),
    Badge("shoulders", "Hombros", "Shoulders", setOf(BodyPart.SHOULDERS)),
    Badge("biceps", "Bíceps", "Biceps", setOf(BodyPart.BICEPS)),
    Badge("arms", "Brazos", "Arms", setOf(BodyPart.TRICEPS, BodyPart.FOREARMS), back = true),
    Badge("core", "Core", "Core", setOf(BodyPart.CORE), top = 10f),
    Badge("push", "Empuje", "Push", setOf(BodyPart.CHEST, BodyPart.SHOULDERS)),
    Badge("upper", "Tren superior", "Upper body", setOf(BodyPart.CHEST, BodyPart.SHOULDERS, BodyPart.BICEPS, BodyPart.FOREARMS, BodyPart.CORE)),
    Badge("glutes", "Glúteos", "Glutes", setOf(BodyPart.GLUTES), back = true, top = 60f),
    Badge("legs", "Piernas", "Legs", LEGS, top = 96f),
    Badge("hamstrings", "Femorales", "Hamstrings", setOf(BodyPart.HAMSTRINGS), back = true, top = 90f),
)

val GYM_BADGES = listOf(
    Badge("dumbbell", "Mancuerna", "Dumbbell", vector = Icons.Default.FitnessCenter),
    Badge("barbell", "Barra", "Barbell", draw = { color ->
        val u = size.width / 100
        fun bar(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(3 * u))
        bar(4f, 46f, 92f, 8f)
        listOf(14f, 78f).forEach { bar(it, 22f, 8f, 56f) }
        listOf(25f, 68f).forEach { bar(it, 32f, 7f, 36f) }
    }),
    Badge("kettlebell", "Kettlebell", "Kettlebell", draw = { color ->
        val u = size.width / 100
        drawCircle(color, 29 * u, Offset(50 * u, 63 * u))
        drawRoundRect(color, Offset(32 * u, 12 * u), Size(36 * u, 42 * u), CornerRadius(14 * u), Stroke(9 * u))
    }),
    Badge("plate", "Disco", "Plate", draw = { color ->
        val u = size.width / 100
        drawCircle(color, 33 * u, style = Stroke(17 * u))
        drawCircle(color, 11 * u, style = Stroke(6 * u))
    }),
    Badge("body", "Cuerpo", "Body", vector = Icons.Default.AccessibilityNew),
    Badge("gymnastics", "Gimnasia", "Gymnastics", vector = Icons.Default.SportsGymnastics),
    Badge("run", "Correr", "Running", vector = Icons.AutoMirrored.Filled.DirectionsRun),
    Badge("bike", "Bicicleta", "Bike", vector = Icons.AutoMirrored.Filled.DirectionsBike),
    Badge("row", "Remo", "Rowing", vector = Icons.Default.Rowing),
    Badge("swim", "Natación", "Swimming", vector = Icons.Default.Pool),
    Badge("fight", "Combate", "Combat", vector = Icons.Default.SportsMartialArts),
    Badge("stretch", "Estirar", "Stretching", vector = Icons.Default.SelfImprovement),
    Badge("heart", "Pulso", "Pulse", vector = Icons.Default.MonitorHeart),
    Badge("fire", "Fuego", "Fire", vector = Icons.Default.LocalFireDepartment),
    Badge("bolt", "Rayo", "Lightning", vector = Icons.Default.Bolt),
    Badge("trophy", "Trofeo", "Trophy", vector = Icons.Default.EmojiEvents),
    Badge("timer", "Cronómetro", "Stopwatch", vector = Icons.Default.Timer),
    Badge("star", "Estrella", "Star", vector = Icons.Default.Star),
)
/** Only for filters and the exercise list: too fine, or too plain, for a template. */
private val FILTER_BADGES = listOf(
    Badge("triceps", "Tríceps", "Triceps", setOf(BodyPart.TRICEPS), back = true),
    Badge("forearms", "Antebrazos", "Forearms", setOf(BodyPart.FOREARMS), top = 14f),
    Badge("quads", "Cuádriceps", "Quads", setOf(BodyPart.QUADS), top = 84f),
    Badge("calves", "Gemelos", "Calves", setOf(BodyPart.CALVES), top = 100f),
    Badge("machine", "Máquina", "Machine", draw = { color ->
        val u = size.width / 100
        fun bar(x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f) = drawRoundRect(color.copy(alpha = alpha), Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(3 * u))
        bar(12f, 6f, 7f, 88f)
        bar(81f, 6f, 7f, 88f)
        bar(12f, 6f, 76f, 7f)
        bar(47f, 10f, 6f, 40f)
        listOf(38f, 52f, 66f, 80f).forEachIndexed { i, y -> bar(26f, y, 48f, 10f, if (i < 2) 1f else .4f) }
    }),
    Badge("cable", "Polea", "Cable", draw = { color ->
        val u = size.width / 100
        drawCircle(color, 15 * u, Offset(32 * u, 24 * u), style = Stroke(8 * u))
        drawLine(color, Offset(47 * u, 24 * u), Offset(68 * u, 66 * u), 6 * u)
        drawLine(color, Offset(32 * u, 2 * u), Offset(32 * u, 10 * u), 8 * u)
        drawRoundRect(color, Offset(46 * u, 66 * u), Size(46 * u, 11 * u), CornerRadius(5 * u))
    }),
)
private val badges = (BODY_BADGES + GYM_BADGES + FILTER_BADGES).associateBy { it.id }

fun badgeOf(part: BodyPart): String = when (part) {
    BodyPart.FULL_BODY -> "body"
    BodyPart.CARDIO -> "run"
    else -> part.name.lowercase()
}

fun badgeOf(category: Category): String = when (category) {
    Category.BARBELL -> "barbell"
    Category.DUMBBELL -> "dumbbell"
    Category.MACHINE -> "machine"
    Category.CABLE -> "cable"
    Category.OTHER -> "kettlebell"
    Category.WEIGHTED_BODYWEIGHT -> "plate"
    Category.ASSISTED_BODYWEIGHT -> "body"
    Category.REPS -> "gymnastics"
    Category.CARDIO -> "heart"
    Category.TIME_SPEED -> "run"
    Category.DURATION -> "timer"
}

val BADGE_COLORS = listOf(0xFFEF5350, 0xFFFF7043, 0xFFF5A623, 0xFF2EBD6B, 0xFF26A69A, 0xFF35A7FF, 0xFF5C6BC0, 0xFF9B51E0, 0xFFEC407A, 0xFF8D6E63)

/** The icon on its tinted square; nothing without an icon. No colour means neutral grey. */
@Composable
fun BadgeIcon(id: String?, color: Long?, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    val badge = badges[id] ?: return
    val tint = color?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.size(size).clip(RoundedCornerShape(size * .34f)).background(tint.copy(alpha = .16f)).semantics { contentDescription = badge.label }, contentAlignment = Alignment.Center) {
        when {
            badge.vector != null -> Icon(badge.vector, null, Modifier.size(size * .6f), tint = tint)
            badge.draw != null -> Canvas(Modifier.size(size * .62f)) { badge.draw.invoke(this, tint) }
            // Half the figure, from `top` down, so the part can be told apart at this size.
            else -> Canvas(Modifier.size(size * .86f)) {
                clipRect {
                    drawFigure(if (badge.back) BACKSIDE else FRONT, this.size.width / 100, Offset(0f, -badge.top * this.size.width / 100)) { if (it in badge.parts) tint else tint.copy(alpha = .25f) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgeDialog(icon: String?, color: Long?, onDismiss: () -> Unit, onSave: (String?, Long?) -> Unit) {
    var chosen by remember { mutableStateOf(icon) }
    var tint by remember { mutableStateOf(color) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Icono y color", "Icon and colour")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Muted(t("Color (opcional)", "Colour (optional)"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf<Long?>(null) + BADGE_COLORS).forEachIndexed { i, option ->
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(option?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant)
                                .then(if (tint == option) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { tint = option }.semantics { contentDescription = if (option == null) t("Sin color", "No colour") else t("Color $i", "Colour $i") },
                            contentAlignment = Alignment.Center,
                        ) { if (option == null) Icon(Icons.Default.FormatColorReset, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                listOf(t("Partes del cuerpo", "Body parts") to BODY_BADGES, t("Gimnasio", "Gym") to GYM_BADGES).forEach { (title, group) ->
                    Muted(title)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.forEach { badge ->
                            Box(
                                Modifier.clip(RoundedCornerShape(20.dp)).border(2.dp, if (chosen == badge.id) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(20.dp))
                                    .clickable { chosen = if (chosen == badge.id) null else badge.id }.padding(4.dp),
                            ) { BadgeIcon(badge.id, tint, 48.dp) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onDismiss(); onSave(chosen, tint.takeIf { chosen != null }) }) { Text(t("Guardar", "Save")) } },
        dismissButton = {
            if (icon != null) TextButton({ onDismiss(); onSave(null, null) }) { Text(t("Quitar icono", "Remove icon"), color = MaterialTheme.colorScheme.error) }
            TextButton(onDismiss) { Text(t("Cancelar", "Cancel")) }
        },
    )
}

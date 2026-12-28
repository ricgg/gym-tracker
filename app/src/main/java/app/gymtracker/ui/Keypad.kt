package app.gymtracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gymtracker.domain.*

enum class Field(private val es: String, private val en: String, val step: Double) { WEIGHT("KG", "KG", 2.5), REPS("REPS", "REPS", 1.0), KM("KM", "KM", 0.1), TIME("TIEMPO", "TIME", 5.0), SPEED("KM/H", "KM/H", 0.5);

    val title: String get() = t(es, en)
}

fun fieldsOf(category: Category): List<Field> = when (category.fields) {
    Fields.WEIGHT_REPS -> listOf(Field.WEIGHT, Field.REPS)
    Fields.REPS -> listOf(Field.REPS)
    Fields.DISTANCE_TIME -> listOf(Field.KM, Field.TIME)
    Fields.TIME_SPEED -> listOf(Field.TIME, Field.SPEED)
    Fields.TIME -> listOf(Field.TIME)
}

fun SetEntry.read(field: Field): Double? = when (field) {
    Field.WEIGHT -> weight
    Field.REPS -> reps?.toDouble()
    Field.KM -> km
    Field.TIME -> seconds?.toDouble()
    Field.SPEED -> kmh
}

fun SetEntry.write(field: Field, value: Double?): SetEntry = when (field) {
    Field.WEIGHT -> copy(weight = value)
    Field.REPS -> copy(reps = value?.toInt())
    Field.KM -> copy(km = value)
    Field.TIME -> copy(seconds = value?.toInt())
    Field.SPEED -> copy(kmh = value)
}

fun Field.text(value: Double?): String = when {
    value == null -> ""
    this == Field.TIME -> formatClock(value.toLong())
    else -> formatNumber(value)
}

/** What the keys pressed so far mean: "22," is 22 kg and "130" on a clock is 1:30. */
fun Field.parse(typed: String): Double? = when {
    typed.isEmpty() -> null
    this == Field.TIME -> typed.filter(Char::isDigit).ifEmpty { "0" }.toInt().let { (it / 100 * 60 + it % 100).toDouble() }
    else -> typed.replace(',', '.').toDoubleOrNull()
}

/** The keys after one more; unchanged when it would not fit. */
fun Field.press(typed: String, key: Char): String = when {
    this == Field.TIME -> if (key.isDigit() && typed.length < 5) (typed + key).trimStart('0') else typed
    key == ',' -> if (this == Field.REPS || ',' in typed) typed else typed.ifEmpty { "0" } + ","
    ',' in typed && typed.substringAfter(',').length >= 2 -> typed
    typed.substringBefore(',').length >= 4 && ',' !in typed -> typed
    else -> (if (typed == "0") "" else typed) + key
}

fun Field.typedFrom(value: Double?): String = when {
    value == null -> ""
    this == Field.TIME -> (value.toInt() / 60 * 100 + value.toInt() % 60).toString()
    else -> formatNumber(value).replace('.', ',')
}

/** The keys always hold a comma; English shows a point. */
fun decimal(typed: String): String = if (Lang.english) typed.replace(',', '.') else typed

private val PadColor = Color(0xFF1B2530)
private val KeyColor = Color(0xFF2C3742)
private val RPE = listOf(6.0, 6.5, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0)

@Composable
fun PadSurface(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().background(PadColor).navigationBarsPadding().padding(8.dp), content = content)

@Composable
private fun RowScope.Key(onClick: () -> Unit, weight: Float = 1f, color: Color = Color.Transparent, content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.weight(weight).height(52.dp).padding(3.dp).clip(RoundedCornerShape(17.dp)).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center, content = content)

@Composable
private fun White(text: String, size: Int = 21) = Text(text, color = Color.White, fontSize = size.sp, fontWeight = FontWeight.Medium, maxLines = 1)

@Composable
fun Keypad(
    field: Field, rpe: Double?, showPlates: Boolean,
    onKey: (Char) -> Unit, onErase: () -> Unit, onStep: (Double) -> Unit,
    onRpe: (Double?) -> Unit, onPlates: () -> Unit, onNext: () -> Unit, onHide: () -> Unit,
) = PadSurface {
    var pickingRpe by remember(field) { mutableStateOf(false) }
    if (pickingRpe) {
        Text(t("RPE: lo dura que fue la serie. 10 es que no salía ni una repetición más; 8, que quedaban dos.", "RPE: how hard the set was. 10 means not one more rep; 8, two left."), Modifier.padding(8.dp), color = Color(0xFFB8C4D0), fontSize = 14.sp)
        RPE.chunked(5).forEach { row ->
            Row { row.forEach { value -> Key({ pickingRpe = false; onRpe(if (rpe == value) null else value) }, color = if (rpe == value) MaterialTheme.colorScheme.primary else KeyColor) { White(formatNumber(value), 17) } } }
        }
        Row { Key({ pickingRpe = false }, color = KeyColor) { White(t("Volver al teclado", "Back to the keypad"), 15) } }
        return@PadSurface
    }
    val rows = listOf("123", "456", "789", ",0<")
    rows.forEachIndexed { i, keys ->
        Row {
            keys.forEach { key ->
                when (key) {
                    '<' -> Key(onErase) { Icon(Icons.AutoMirrored.Outlined.Backspace, t("Borrar", "Clear"), tint = Color.White) }
                    ',' -> Key({ onKey(',') }) { if (field == Field.WEIGHT || field == Field.KM || field == Field.SPEED) White(decimal(",")) }
                    else -> Key({ onKey(key) }) { White(key.toString()) }
                }
            }
            when (i) {
                0 -> Key(onHide, color = KeyColor) { Icon(Icons.Default.KeyboardHide, t("Ocultar teclado", "Hide keypad"), tint = Color.White) }
                1 -> {
                    Key({ onStep(-field.step) }, .5f, KeyColor) { White("−") }
                    Key({ onStep(field.step) }, .5f, KeyColor) { White("+") }
                }
                2 -> when {
                    field == Field.WEIGHT && showPlates -> Key(onPlates, color = KeyColor) { White(t("DISCOS", "PLATES"), 13) }
                    field == Field.WEIGHT || field == Field.KM || field == Field.SPEED -> Key({}) {}
                    else -> Key({ pickingRpe = true }, color = KeyColor) { White(if (rpe == null) "RPE" else "RPE ${formatNumber(rpe)}", 13) }
                }
                else -> Key(onNext, color = MaterialTheme.colorScheme.primary) { White(t("SIGUIENTE", "NEXT"), 12) }
            }
        }
    }
}

@Composable
fun RestPad(paused: Boolean, onPause: () -> Unit, onAdd: (Int) -> Unit, onReset: () -> Unit, onSkip: () -> Unit, onHide: () -> Unit) = PadSurface {
    Row {
        Key({ onAdd(-10) }, color = KeyColor) { White("−10 s", 16) }
        Key({ onAdd(10) }, color = KeyColor) { White("+10 s", 16) }
        Key({ onAdd(30) }, color = KeyColor) { White("+30 s", 16) }
        Key(onHide, color = KeyColor) { Icon(Icons.Default.KeyboardHide, t("Ocultar", "Hide"), tint = Color.White) }
    }
    Row {
        Key(onPause, color = KeyColor) { White(if (paused) t("Seguir", "Resume") else t("Pausa", "Pause"), 16) }
        Key(onReset, color = KeyColor) { White(t("Reiniciar", "Restart"), 16) }
        Key(onSkip, color = MaterialTheme.colorScheme.primary) { White(t("Omitir", "Skip"), 16) }
    }
}

@Composable
fun PlatesDialog(weight: Double, bar: Double, available: List<Double>, onDismiss: () -> Unit) {
    val plates = platesFor(weight, bar, available)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${formatNumber(weight)} kg") },
        text = {
            Column {
                Text(t("Barra de ${formatNumber(bar)} kg. En cada lado:", "${formatNumber(bar)} kg bar. On each side:"))
                Spacer(Modifier.height(12.dp))
                if (plates.perSide.isEmpty()) Muted(t("Sin discos", "No plates"))
                plates.perSide.groupingBy { it }.eachCount().forEach { (plate, count) -> Text("$count × ${formatNumber(plate)} kg", fontSize = 18.sp, fontWeight = FontWeight.Medium) }
                if (plates.missing > 0) {
                    Spacer(Modifier.height(12.dp))
                    Text(t("Con tus discos faltan ${formatNumber(plates.missing)} kg.", "Your plates are ${formatNumber(plates.missing)} kg short."), color = MaterialTheme.colorScheme.error)
                } else if (plates.missing < 0) {
                    Spacer(Modifier.height(12.dp))
                    Text(t("La barra ya pesa más.", "The bar alone is heavier."), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(t("Cerrar", "Close")) } },
    )
}

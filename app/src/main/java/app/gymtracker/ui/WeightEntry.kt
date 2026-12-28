package app.gymtracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.domain.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The day's weight in one tap: it starts from the last one, − and + move it 100 g, and the day can be changed. */
@Composable
fun WeightEntry(modifier: Modifier = Modifier, typing: Boolean = false, onSaved: () -> Unit = {}) {
    val app = LocalApp.current
    val focus = LocalFocusManager.current
    val all by app.store.readings.collectAsStateWithLifecycle()
    val weights = remember(all) { all.filter { it.measure == Measure.WEIGHT } }
    val today = LocalDate.now()
    var day by remember { mutableStateOf(today) }
    val saved = weights.firstOrNull { dayOf(it.at) == day }
    val start = saved?.value ?: weights.firstOrNull { dayOf(it.at) <= day }?.value ?: weights.lastOrNull()?.value
    var field by remember(day, start) { mutableStateOf(start?.let { formatNumber(it) }.orEmpty().let { TextFieldValue(it, if (typing) TextRange(0, it.length) else TextRange(it.length)) }) }
    val value = parseNumber(field.text)?.takeIf { it in 1.0..500.0 }?.let { Math.round(it * 100) / 100.0 }
    val requester = remember { FocusRequester() }
    fun step(by: Double) { field = TextFieldValue(formatNumber(Math.round(((value ?: 70.0) + by) * 100) / 100.0)) }
    fun save() {
        val kg = value ?: return
        focus.clearFocus()
        app.store.run { saveWeight(kg, day) }
        onSaved()
    }
    if (typing) LaunchedEffect(Unit) { requester.requestFocus() }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, t("Día anterior", "Previous day")) }
            Text(
                when (day) { today -> t("Hoy", "Today"); today.minusDays(1) -> t("Ayer", "Yesterday"); else -> DateTimeFormatter.ofPattern("EEE d MMM", Lang.locale).format(day) },
                Modifier.width(120.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
            )
            IconButton({ day = day.plusDays(1) }, enabled = day < today) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, t("Día siguiente", "Next day")) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton({ step(-.1) }, Modifier.size(52.dp), shape = MaterialTheme.shapes.small) { Icon(Icons.Default.Remove, t("100 gramos menos", "100 grams less")) }
            OutlinedTextField(
                field, { field = it }, Modifier.padding(horizontal = 12.dp).weight(1f).focusRequester(requester)
                    .onFocusChanged { if (it.isFocused) field = field.copy(selection = TextRange(0, field.text.length)) },
                singleLine = true, suffix = { Text("kg") }, textStyle = LocalTextStyle.current.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { save() },
            )
            FilledTonalIconButton({ step(.1) }, Modifier.size(52.dp), shape = MaterialTheme.shapes.small) { Icon(Icons.Default.Add, t("100 gramos más", "100 grams more")) }
        }
        Spacer(Modifier.height(12.dp))
        val same = saved != null && saved.value == value
        Button({ save() }, Modifier.fillMaxWidth().height(50.dp), enabled = value != null && !same, shape = MaterialTheme.shapes.small) {
            if (same) Icon(Icons.Default.Check, null, Modifier.padding(end = 8.dp))
            Text(if (same) t("GUARDADO", "SAVED") else if (saved != null) t("CAMBIAR", "CHANGE") else t("GUARDAR", "SAVE"), letterSpacing = 1.sp)
        }
    }
}

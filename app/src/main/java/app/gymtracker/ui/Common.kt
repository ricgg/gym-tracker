package app.gymtracker.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gymtracker.domain.*
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Marks the muscle in small body icons. */
const val HIGHLIGHT = 0xFF35A7FF
val Green = Color(0xFF2ECC71)

private val dark = darkColorScheme(
    primary = Color(0xFF35A7FF), onPrimary = Color.White, primaryContainer = Color(0xFF17324A), onPrimaryContainer = Color(0xFFBFE3FF),
    background = Color(0xFF0D1421), surface = Color(0xFF0D1421), onBackground = Color.White, onSurface = Color.White,
    surfaceVariant = Color(0xFF1C2636), onSurfaceVariant = Color(0xFF94A6BA), outline = Color(0xFF526476), outlineVariant = Color(0xFF263245),
    surfaceContainer = Color(0xFF171D2A), surfaceContainerHigh = Color(0xFF1C2433), surfaceContainerHighest = Color(0xFF242E40),
    surfaceContainerLow = Color(0xFF131A28), surfaceContainerLowest = Color(0xFF0B111C),
    secondaryContainer = Color(0xFF17324A), onSecondaryContainer = Color.White, error = Color(0xFFFF6470),
)
private val light = lightColorScheme(
    primary = Color(0xFF1583D8), onPrimary = Color.White, primaryContainer = Color(0xFFE3F2FE), onPrimaryContainer = Color(0xFF0B4A7D),
    background = Color.White, surface = Color.White, onBackground = Color(0xFF0D1421), onSurface = Color(0xFF0D1421),
    surfaceVariant = Color(0xFFE9ECEC), onSurfaceVariant = Color(0xFF5E6C7A), outline = Color(0xFF8794A1), outlineVariant = Color(0xFFDDE2E6),
    surfaceContainer = Color(0xFFF4F6F8), surfaceContainerHigh = Color(0xFFEEF1F4), surfaceContainerHighest = Color(0xFFE6EAEE),
    surfaceContainerLow = Color(0xFFF8F9FB), surfaceContainerLowest = Color.White,
    secondaryContainer = Color(0xFFE3F2FE), onSecondaryContainer = Color(0xFF0B4A7D), error = Color(0xFFE03E4C),
)

/** Well rounded, a step short of a pill. */
private val shapes = Shapes(
    extraSmall = RoundedCornerShape(18.dp), small = RoundedCornerShape(18.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun isDark(setting: Boolean?): Boolean = setting ?: isSystemInDarkTheme()

@Composable
fun GymColors(darkTheme: Boolean, content: @Composable () -> Unit) = MaterialTheme(colorScheme = if (darkTheme) dark else light, shapes = shapes, content = content)

@Composable
fun GymTheme(darkTheme: Boolean, content: @Composable () -> Unit) = GymColors(darkTheme) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
}

/** The time, again every `everyMs`. */
@Composable
fun now(everyMs: Long = 1000): Long {
    val time by produceState(System.currentTimeMillis(), everyMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(everyMs)
        }
    }
    return time
}

private fun format(pattern: String) = DateTimeFormatter.ofPattern(pattern, Lang.locale)
fun millisText(millis: Long, pattern: String = t("EEEE, d 'de' MMMM 'de' yyyy H:mm", "EEEE, d MMMM yyyy H:mm")): String =
    format(pattern).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())).replaceFirstChar { it.uppercase(Lang.locale) }

fun durationText(millis: Long): String {
    val minutes = millis / 60_000
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
}

/** "22,5" or "22.5" as a number; null when it isn't one. */
fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, content: @Composable (PaddingValues) -> Unit) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t("Volver", "Back")) } },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
    },
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0),
    content = content,
)

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp),
    content = content,
)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) =
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 19.sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) = Text(text, modifier, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun Empty(title: String, text: String, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
fun Confirm(title: String, text: String?, action: String, danger: Boolean = false, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = text?.let { { Text(it) } },
    confirmButton = {
        TextButton({ onDismiss(); onConfirm() }) { Text(action, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
    },
    dismissButton = { TextButton(onDismiss) { Text(t("Cancelar", "Cancel")) } },
)

@Composable
fun TextPrompt(title: String, initial: String, label: String = "", number: Boolean = false, singleLine: Boolean = true, allowEmpty: Boolean = false, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val valid = if (number) parseNumber(text)?.let { it > 0 } == true else allowEmpty || text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(), singleLine = singleLine, label = if (label.isEmpty()) null else ({ Text(label) }),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = if (number) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Text,
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
                ),
            )
        },
        confirmButton = { TextButton({ onDismiss(); onSave(text.trim()) }, enabled = valid) { Text(t("Guardar", "Save")) } },
        dismissButton = { TextButton(onDismiss) { Text(t("Cancelar", "Cancel")) } },
    )
}

@Composable
fun <T> Choose(title: String, options: List<T>, selected: T?, label: (T) -> String, onDismiss: () -> Unit, badge: ((T) -> String?)? = null, onPick: (T) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                Row(Modifier.fillMaxWidth().clickable { onDismiss(); onPick(option) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(option == selected, null)
                    Spacer(Modifier.width(12.dp))
                    if (badge != null) Box(Modifier.width(50.dp)) { BadgeIcon(badge(option), HIGHLIGHT, 38.dp) }
                    Text(label(option))
                }
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(t("Cerrar", "Close")) } },
)

@Composable
fun MenuItem(text: String, icon: ImageVector, danger: Boolean = false, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    DropdownMenuItem({ Text(text, color = if (danger) color else Color.Unspecified) }, onClick, leadingIcon = { Icon(icon, null, tint = color) })
}

@Composable
fun SwitchRow(title: String, text: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(title)
        if (text != null) Muted(text)
    }
    Spacer(Modifier.width(12.dp))
    Switch(checked, onChange)
}

/** The small native chart: a line, its latest value, the range below and the button that opens the TradingView one. */
@Composable
fun MiniChart(title: String, all: List<Point>, unit: String, key: String, modifier: Modifier = Modifier, height: Int = 130) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val picked = app.store.prefs.collectAsStateWithLifecycle().value.chartRanges[key]
    val range = ChartRange.entries.firstOrNull { it.id == picked } ?: ChartRange.ALL
    val points = remember(all, range) { all.within(range) }
    val onExpand = { nav.go(Screen.Chart(key)) }
    Panel(modifier, onClick = onExpand) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                points.lastOrNull()?.let { last ->
                    val change = last.value - points.first().value
                    Muted("${formatNumber(last.value)} $unit" + if (points.size > 1) "  ·  ${if (change >= 0) "+" else ""}${formatNumber(change)}" else "")
                }
            }
            IconButton(onExpand) { Icon(Icons.Default.OpenInFull, t("Ampliar gráfico", "Expand chart"), tint = MaterialTheme.colorScheme.primary) }
        }
        Spacer(Modifier.height(8.dp))
        if (points.size < 2) Box(Modifier.fillMaxWidth().height(height.dp), contentAlignment = Alignment.Center) {
            Muted(if (points.isEmpty()) t("Aún no hay datos", "No data yet") else t("Hace falta otro dato, de otro día, para dibujar la línea", "One more reading, from another day, is needed to draw the line"))
        } else {
            val color = MaterialTheme.colorScheme.primary
            val grid = MaterialTheme.colorScheme.outlineVariant
            Canvas(Modifier.fillMaxWidth().height(height.dp)) {
                val from = points.first().time
                val span = (points.last().time - from).toFloat()
                val low = points.minOf { it.value }
                val high = points.maxOf { it.value }
                val range = (high - low).takeIf { it > 0 } ?: 1.0
                val pad = 6.dp.toPx()
                fun at(p: Point) = Offset(
                    pad + (p.time - from) / span * (size.width - 2 * pad),
                    if (high == low) size.height / 2 else pad + ((high - p.value) / range).toFloat() * (size.height - 2 * pad),
                )
                for (i in 0..3) (pad + i * (size.height - 2 * pad) / 3).let { y -> drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f) }
                val line = Path().apply { points.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
                val area = Path().apply {
                    addPath(line)
                    lineTo(at(points.last()).x, size.height)
                    lineTo(at(points.first()).x, size.height)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = .28f), Color.Transparent)))
                drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(color, 3.5.dp.toPx(), at(points.last()))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Muted(chartDay(points.first().time))
                Muted(chartDay(points.last().time))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup()) {
                ChartRange.entries.forEach { option ->
                    val on = option == range
                    Box(
                        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(13.dp)).background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .selectable(on, role = Role.RadioButton) { app.store.setPrefs { it.copy(chartRanges = it.chartRanges + (key to option.id)) } },
                        contentAlignment = Alignment.Center,
                    ) { Text(option.label, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

private fun chartDay(seconds: Long) = format("d MMM yy").format(Instant.ofEpochSecond(seconds).atZone(java.time.ZoneOffset.UTC))

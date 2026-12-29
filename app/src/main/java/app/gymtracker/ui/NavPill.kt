package app.gymtracker.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/** What floats over the bottom of a tab: its list ends with this much room, so the last row can be reached. */
val LocalBarSpace = compositionLocalOf { 0.dp }

private val EASE = CubicBezierEasing(.2f, .8f, .2f, 1f)

/** Folds the bar while a list goes down and opens it again on the way up. */
class PillScroll : NestedScrollConnection {
    var folded by mutableStateOf(false)

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y < -4) folded = true else if (consumed.y > 4 || available.y > 0) folded = false
        return Offset.Zero
    }
}

/** Eraria's bottom bar: a floating pill whose blue window glides to the tab on screen. */
@Composable
fun NavPill(tab: Int, folded: Boolean, items: List<Pair<ImageVector, String>>, onTab: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val fold by animateFloatAsState(if (folded) 1f else 0f, tween(260, easing = EASE), label = "fold")
    val window by animateFloatAsState(tab.toFloat(), tween(260, easing = EASE), label = "window")
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.BottomCenter) {
        fun mix(open: Dp, shut: Dp) = open + (shut - open) * fold
        val width = mix(maxWidth, 280.dp)
        Box(
            Modifier.size(width, mix(64.dp, 48.dp)).shadow(12.dp, CircleShape).clip(CircleShape)
                .background(colors.surfaceContainer.copy(alpha = .96f)).border(1.dp, colors.outlineVariant, CircleShape).padding(horizontal = 6.dp),
        ) {
            val item = (width - 12.dp) / items.size
            Box(Modifier.offset(x = item * window).width(item).fillMaxHeight().padding(vertical = 5.dp).clip(CircleShape).background(colors.primaryContainer))
            Row(Modifier.fillMaxSize().selectableGroup()) {
                items.forEachIndexed { i, (icon, label) ->
                    val color = lerp(colors.primary, colors.onSurfaceVariant, abs(window - i).coerceAtMost(1f))
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                            .selectable(tab == i, remember { MutableInteractionSource() }, indication = null, role = Role.Tab) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTab(i)
                            }.semantics { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, null, Modifier.size(22.dp).scale(1 - .1f * fold), tint = color)
                        if (fold < 1) Text(
                            label, Modifier.height(16.dp * (1 - fold)).graphicsLayer { alpha = (1 - 1.6f * fold).coerceAtLeast(0f) },
                            color = color, fontSize = 10.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

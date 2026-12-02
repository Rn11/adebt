package de.adebt.ui

import de.adebt.data.Debt
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import de.adebt.data.PERSON_ICONS
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.adebt.L
import de.adebt.money

/** Multi-colour ring; each segment = one person's open amount. Animates in on start. */
@Composable
fun DonutRing(
    segments: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
    stroke: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    val total = segments.sumOf { it.first.toDouble() }.toFloat()
    val fracs = segments.mapIndexed { i, (v, _) ->
        key(i) {
            animateFloatAsState(if (total > 0) v / total else 0f, spring(stiffness = Spring.StiffnessLow), label = "seg").value
        }
    }
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val glow = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val d = size.minDimension - sw
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            val arc = Size(d, d)
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), radius = size.minDimension / 2), radius = size.minDimension / 2)
            drawArc(track, 0f, 360f, false, tl, arc, style = Stroke(sw))
            val gap = if (segments.size > 1) 2.5f else 0f
            val limit = -90f + 360f * reveal.value
            var start = -90f
            fracs.forEachIndexed { i, f ->
                val sweep = 360f * f
                val visible = minOf(start + sweep, limit) - start
                if (visible > gap) {
                    drawArc(
                        segments[i].second, start + gap / 2, visible - gap, false, tl, arc,
                        style = Stroke(sw, cap = if (segments.size == 1) StrokeCap.Round else StrokeCap.Butt),
                    )
                }
                start += sweep
            }
        }
        content()
    }
}

/** Amount that smoothly counts up/down when it changes. */
@Composable
fun AnimatedAmount(cents: Long, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(cents) { anim.animateTo(cents.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
    Text(anim.value.toLong().money(), style = style.tabular, modifier = modifier, color = color, maxLines = 1)
}

@Composable
fun SoftProgress(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, height: Dp = 8.dp) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(progress) { anim.animateTo(progress.coerceIn(0f, 1f), spring(dampingRatio = 0.85f, stiffness = 60f)) }
    Box(
        modifier.fillMaxWidth().height(height).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        if (anim.value > 0.001f) Box(
            Modifier.fillMaxHeight().fillMaxWidth(anim.value).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color)))
        )
    }
}

/**
 * Built-in pictograms a person can get as profile picture (index + 1 is stored in Person.icon).
 * Vector icons from the icon set the app already uses, so they add next to nothing to the APK.
 * Only append: the position is what the database stores.
 */
val PersonIcons: List<ImageVector> = listOf(
    Icons.Rounded.Face, Icons.Rounded.Mood, Icons.Rounded.EmojiEmotions, Icons.Rounded.ChildCare,
    Icons.Rounded.Pets, Icons.Rounded.Favorite, Icons.Rounded.Star, Icons.Rounded.Home,
    Icons.Rounded.Work, Icons.Rounded.School, Icons.Rounded.SportsSoccer, Icons.Rounded.SportsEsports,
    Icons.Rounded.MusicNote, Icons.Rounded.LocalCafe, Icons.Rounded.LocalPizza, Icons.Rounded.LocalBar,
    Icons.Rounded.DirectionsCar, Icons.Rounded.DirectionsBike, Icons.Rounded.Flight, Icons.Rounded.BeachAccess,
    Icons.Rounded.LocalFlorist, Icons.Rounded.Palette, Icons.Rounded.CameraAlt, Icons.Rounded.Bolt,
).also { check(it.size == PERSON_ICONS) }

@Composable
fun Avatar(name: String, color: Color, size: Dp = 44.dp, icon: Int = 0) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.65f)))),
        contentAlignment = Alignment.Center,
    ) {
        val vector = PersonIcons.getOrNull(icon - 1)
        if (vector != null) Icon(vector, null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
        else Text(
            name.trim().take(1).uppercase(), color = Color.White, fontWeight = FontWeight.SemiBold,
            style = if (size > 50.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        )
    }
}

/** Grid of the pictograms plus "initial" (0). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerDialog(name: String, color: Color, current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.profilePicture) },
        text = {
            FlowRow(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                (0..PERSON_ICONS).forEach { i ->
                    Box(
                        Modifier.size(56.dp).clip(CircleShape)
                            .border(if (i == current) 3.dp else 0.dp, if (i == current) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                            .clickable { onPick(i); onDismiss() }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) { Avatar(name, color, 48.dp, i) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(L.close) } },
    )
}

/** Cumulative step line; [points] normalized to 0..1. Draws itself from left to right. */
@Composable
fun StepChart(points: List<Pair<Float, Float>>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(points) { reveal.snapTo(0f); reveal.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val h = size.height; val w = size.width
        for (i in 0..3) {
            val y = h * i / 3f
            drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        }
        if (points.size < 2) return@Canvas
        val line = Path()
        points.forEachIndexed { i, (x, y) ->
            val px = x * w; val py = h - y * (h - 6.dp.toPx())
            if (i == 0) line.moveTo(px, py) else {
                line.lineTo(px, h - points[i - 1].second * (h - 6.dp.toPx()))
                line.lineTo(px, py)
            }
        }
        val fill = Path().apply { addPath(line); lineTo(points.last().first * w, h); lineTo(points.first().first * w, h); close() }
        clipRect(right = w * reveal.value) {
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.0f))))
            drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val last = points.last()
        if (reveal.value > 0.98f) drawCircle(color, 5.dp.toPx(), Offset(last.first * w, h - last.second * (h - 6.dp.toPx())))
    }
}

/** Round check button with a springy animation. */
@Composable
fun CheckToggle(checked: Boolean, enabled: Boolean, color: Color, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 400f), label = "chk")
    val outline = MaterialTheme.colorScheme.outline
    val haptic = LocalHapticFeedback.current
    IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }, enabled = enabled) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { drawCircle(outline, style = Stroke(2.dp.toPx())) }
            Box(Modifier.fillMaxSize().scale(scale).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "float")
    val dy by inf.animateFloat(-6f, 6f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "dy")
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.offset(y = dy.dp).size(88.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun StatTile(label: String, cents: Long, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            AnimatedAmount(cents, MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = color)
        }
    }
}

/** Pill tabs with a sliding indicator. */
@Composable
fun PillTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.fillMaxWidth().height(44.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp)
    ) {
        val w = maxWidth / tabs.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.8f, stiffness = 500f), label = "tab")
        Box(
            Modifier.offset(x = x).width(w).fillMaxHeight().clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { i, t ->
                val c by animateColorAsState(
                    if (i == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "tc",
                )
                TextButton(onClick = { onSelect(i) }, modifier = Modifier.weight(1f).fillMaxHeight(), contentPadding = PaddingValues(0.dp)) {
                    Text(t, color = c, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Small subtitle line; entries booked by NFC get a discreet NFC icon in front. */
@Composable
fun SubLine(text: String, nfc: Boolean, color: Color, monthly: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (monthly) {
            Icon(Icons.Rounded.Repeat, L.monthly, Modifier.size(14.dp), tint = color)
            Spacer(Modifier.width(4.dp))
        }
        if (nfc) {
            Icon(Icons.Rounded.Nfc, L.viaNfc, Modifier.size(14.dp), tint = color)
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
/** Swipe a row to the left to delete it. The caller offers undo, so there is no extra question. */
@Composable
fun SwipeToDelete(onDelete: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    if (onDelete == null) { Row(modifier) { content() }; return }
    val current by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(confirmValueChange = {
        if (it == SwipeToDismissBoxValue.EndToStart) { current(); true } else false
    })
    SwipeToDismissBox(
        state, modifier = modifier, enableDismissFromStartToEnd = false,
        backgroundContent = {
            val cs = MaterialTheme.colorScheme
            val active = state.targetValue == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().padding(vertical = 2.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (active) cs.errorContainer else cs.surfaceContainerHighest)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(Icons.Rounded.Delete, L.delete, tint = if (active) cs.onErrorContainer else cs.onSurfaceVariant) }
        },
        content = content,
    )
}

/** Opens the edit sheet for an entry; provided by the app root. */
val LocalEditDebt = staticCompositionLocalOf<(Debt) -> Unit> { {} }

/** Small menu that opens on a tap on an entry and offers to edit or delete it. */
@Composable
fun EntryMenu(expanded: Boolean, onClose: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    DropdownMenu(expanded, onClose) {
        DropdownMenuItem(
            text = { Text(L.editEntry) },
            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
            onClick = { onClose(); onEdit() },
        )
        DropdownMenuItem(
            text = { Text(L.deleteEntry) },
            leadingIcon = { Icon(Icons.Rounded.Delete, null) },
            onClick = { onClose(); onDelete() },
        )
    }
}

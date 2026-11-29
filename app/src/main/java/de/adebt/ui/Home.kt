package de.adebt.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.adebt.*
import de.adebt.data.PersonState
import kotlin.math.roundToInt

@Composable
fun HomeScreen(states: List<PersonState>?, pad: PaddingValues, onPerson: (Long) -> Unit) {
    val all = states ?: emptyList()
    val open = all.filter { it.open > 0 }.sortedByDescending { it.open }
    val done = all.filter { it.open == 0L }.sortedBy { it.person.name.lowercase() }
    val total = open.sumOf { it.open }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 16.dp, bottom = pad.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hdr") {
            Column(Modifier.padding(bottom = 4.dp)) {
                Text("Adebt", style = MaterialTheme.typography.headlineMedium)
                Text(L.homeSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "ring") { RingCard(open, total, settledAll = all.isNotEmpty()) }
        if (states != null && all.isEmpty()) item(key = "empty") {
            EmptyState(Icons.Rounded.Savings, L.noDebts, L.noDebtsText)
        }
        if (open.isNotEmpty()) item(key = "h1") { SectionTitle(L.openCount(open.size), Modifier.animateItem()) }
        items(open, key = { it.person.id }) { PersonRow(it, Modifier.animateItem()) { onPerson(it.person.id) } }
        if (done.isNotEmpty()) item(key = "h2") { SectionTitle(L.settledSection, Modifier.animateItem()) }
        items(done, key = { "d${it.person.id}" }) { PersonRow(it, Modifier.animateItem().alpha(0.7f)) { onPerson(it.person.id) } }
    }
}

@Composable
private fun RingCard(open: List<PersonState>, total: Long, settledAll: Boolean) {
    val canReveal = AppSettings.hideAmounts
    AppCard(Modifier.clip(RoundedCornerShape(24.dp)).clickable(enabled = canReveal) { AppSettings.revealed = !AppSettings.revealed }) {
        DonutRing(
            segments = if (open.isEmpty()) emptyList() else open.map { it.open.toFloat() to personColor(it.person.id) },
            modifier = Modifier.align(Alignment.CenterHorizontally).size(220.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Small celebration once everything is paid back.
                AnimatedVisibility(settledAll && total == 0L, enter = scaleIn(spring(dampingRatio = 0.4f, stiffness = 300f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(32.dp).padding(bottom = 4.dp))
                }
                Text(L.openTotal, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (AppSettings.amountsHidden) HiddenAmount(MaterialTheme.typography.headlineMedium)
                else AnimatedAmount(total, MaterialTheme.typography.headlineMedium)
                Text(
                    if (AppSettings.amountsHidden && total > 0) L.tapToShow else L.atPersons(open.size),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (open.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            FlowRowLegend(open.take(6))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowLegend(items: List<PersonState>) {
    val total = items.sumOf { it.open }.coerceAtLeast(1)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(personColor(it.person.id)))
                Spacer(Modifier.width(6.dp))
                Text(
                    "${it.person.name.isolated()} ${(it.open * 100f / total).roundToInt()} %",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun PersonRow(s: PersonState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = personColor(s.person.id)
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "press")
    Surface(onClick = onClick, interactionSource = press, modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(s.person.name, color)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val overdue = s.nextDue?.let { isOverdue(it) } == true
                    val sub = when {
                        s.active.isEmpty() -> L.allSettled
                        else -> buildString {
                            append(L.openItems(s.active.size))
                            s.nextDue?.let { append(" · "); append(dueLabel(it)) }
                        }
                    }
                    Text(
                        sub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                if (s.open > 0 && AppSettings.amountsHidden) HiddenAmount(MaterialTheme.typography.titleMedium)
                else if (s.open > 0) AnimatedAmount(s.open, MaterialTheme.typography.titleMedium)
                else Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary)
            }
            if (s.activeTotal > 0) {
                Spacer(Modifier.height(14.dp))
                SoftProgress(s.progress, color = color)
                Spacer(Modifier.height(6.dp))
                if (!AppSettings.amountsHidden) Text(
                    L.repaidOf((s.progress * 100).roundToInt(), s.activeTotal.money()),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HiddenAmount(style: TextStyle) {
    Text("••••", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

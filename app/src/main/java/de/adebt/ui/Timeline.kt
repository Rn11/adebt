package de.adebt.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.adebt.*
import de.adebt.data.PersonState
import de.adebt.data.TimelineEvent
import de.adebt.data.timelineOf

@Composable
fun TimelineScreen(states: List<PersonState>, pad: PaddingValues) {
    val events = remember(states) { timelineOf(states) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 16.dp, bottom = pad.calculateBottomPadding() + 24.dp),
    ) {
        item(key = "hdr") {
            Column(Modifier.padding(bottom = 12.dp)) {
                Text("Verlauf", style = MaterialTheme.typography.headlineMedium)
                Text("Wann was entstanden ist – und was noch offen ist", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (events.isEmpty()) item(key = "empty") { EmptyState(Icons.Rounded.Timeline, "Noch nichts passiert", "Hier erscheinen alle Schulden und Zahlungen als Zeitstrahl.") }
        timelineItems(events, showPerson = true)
    }
}

fun LazyListScope.timelineItems(events: List<TimelineEvent>, showPerson: Boolean) {
    var lastMonth = ""
    val rows = mutableListOf<Any>()
    events.forEach { e ->
        val m = e.time.monthLabel()
        if (m != lastMonth) { rows += m; lastMonth = m }
        rows += e
    }
    itemsIndexed(rows, key = { _, r ->
        when (r) {
            is TimelineEvent.Created -> "c${r.d.debt.id}"
            is TimelineEvent.Paid -> "p${r.p.id}"
            is TimelineEvent.Settled -> "s${r.d.debt.id}"
            else -> "m$r"
        }
    }) { i, r ->
        if (r is String) {
            Text(
                r, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.animateItem().padding(top = if (i == 0) 0.dp else 16.dp, bottom = 8.dp),
            )
        } else {
            val next = rows.getOrNull(i + 1)
            TimelineRow(r as TimelineEvent, showPerson, isLast = next == null || next is String, modifier = Modifier.animateItem())
        }
    }
}

@Composable
private fun TimelineRow(e: TimelineEvent, showPerson: Boolean, isLast: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val pc = personColor(e.person.id)
    val (dot, title, sub, amount, amountColor) = when (e) {
        is TimelineEvent.Created -> {
            val open = !e.d.settled
            Quint(
                if (open) pc else cs.outline,
                (if (showPerson) "${e.person.name} · " else "") + (e.d.debt.reason ?: "Schuld"),
                if (open) (if (e.d.paid > 0) "noch ${e.d.open.eur()} offen" else "offen") + (e.d.debt.dueAt?.let { " · ${dueLabel(it)}" } ?: "")
                else "erledigt ${e.d.settledAt?.dateLabel() ?: ""}",
                "+${e.d.debt.amount.eur()}", if (open) cs.onSurface else cs.onSurfaceVariant,
            )
        }
        is TimelineEvent.Paid -> Quint(
            cs.tertiary, if (showPerson) "${e.person.name} hat gezahlt" else "Zahlung erhalten",
            "mit ältesten Posten verrechnet", "−${e.p.amount.eur()}", cs.tertiary,
        )
        is TimelineEvent.Settled -> Quint(
            cs.tertiary, (if (showPerson) "${e.person.name} · " else "") + "${e.d.debt.reason ?: "Posten"} erledigt",
            "manuell abgehakt", "✓", cs.tertiary,
        )
    }
    val line = cs.outlineVariant
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(24.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2
                drawLine(line, Offset(x, if (isLast) 0f else 0f), Offset(x, if (isLast) 26.dp.toPx() else size.height), strokeWidth = 2.dp.toPx())
            }
            Box(Modifier.padding(top = 20.dp).align(Alignment.TopCenter).size(12.dp).clip(CircleShape).background(cs.surface).padding(2.dp).clip(CircleShape).background(dot))
        }
        Spacer(Modifier.width(10.dp))
        Surface(Modifier.weight(1f).padding(vertical = 4.dp), shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${e.time.dateLabel()} · $sub", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Text(amount, style = MaterialTheme.typography.titleSmall.tabular, color = amountColor)
            }
        }
    }
}

private data class Quint(val a: Color, val b: String, val c: String, val d: String, val e: Color)

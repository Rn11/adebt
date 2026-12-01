@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package de.adebt.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import de.adebt.data.Debt
import de.adebt.data.PersonState
import de.adebt.data.TimelineEvent
import de.adebt.data.timelineOf
import de.adebt.data.viaNfc

@Composable
fun TimelineScreen(states: List<PersonState>, pad: PaddingValues, onDelete: (Debt) -> Unit) {
    val events = remember(states) { timelineOf(states) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 16.dp, bottom = pad.calculateBottomPadding() + 24.dp),
    ) {
        item(key = "hdr") {
            Column(Modifier.padding(bottom = 12.dp)) {
                Text(L.timelineTitle, style = MaterialTheme.typography.headlineMedium)
                Text(L.timelineSub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (events.isEmpty()) item(key = "empty") { EmptyState(Icons.Rounded.Timeline, L.nothingYet, L.nothingYetText) }
        timelineItems(events, showPerson = true, onDelete = onDelete)
    }
}

fun LazyListScope.timelineItems(events: List<TimelineEvent>, showPerson: Boolean, onDelete: (Debt) -> Unit) {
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
            val debt = when (r) {
                is TimelineEvent.Created -> r.d.debt
                is TimelineEvent.Settled -> r.d.debt
                else -> null
            }
            TimelineRow(
                r as TimelineEvent, showPerson, isLast = next == null || next is String, modifier = Modifier.animateItem(),
                onDelete = debt?.let { d -> { onDelete(d) } },
            )
        }
    }
}

@Composable
private fun TimelineRow(e: TimelineEvent, showPerson: Boolean, isLast: Boolean, modifier: Modifier = Modifier, onDelete: (() -> Unit)? = null) {
    var menu by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val pc = personColor(e.person.id)
    val (dot, title, sub, amount, amountColor) = when (e) {
        is TimelineEvent.Created -> {
            val open = !e.d.settled
            Quint(
                if (open) pc else cs.outline,
                (if (showPerson) "${e.person.name} · " else "") + (e.d.debt.reason ?: L.debtWord),
                if (open) (if (e.d.paid > 0) L.stillOpenAmount(e.d.open.money()) else L.openWord) + (e.d.debt.dueAt?.let { " · ${dueLabel(it)}" } ?: "")
                else L.doneOn(e.d.settledAt?.dateLabel() ?: ""),
                "+${e.d.debt.amount.money()}".ltr(), if (open) cs.onSurface else cs.onSurfaceVariant,
            )
        }
        is TimelineEvent.Paid -> Quint(
            cs.tertiary, if (showPerson) L.hasPaid(e.person.name) else L.paymentReceived,
            L.fifoApplied, "−${e.p.amount.money()}".ltr(), cs.tertiary,
        )
        is TimelineEvent.Settled -> Quint(
            cs.tertiary, (if (showPerson) "${e.person.name} · " else "") + L.itemDone(e.d.debt.reason ?: L.itemWord),
            L.manuallyChecked, "✓", cs.tertiary,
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
        // Entries (not payments) can be edited or deleted: tap for a menu, or swipe left to delete.
        SwipeToDelete(onDelete, Modifier.weight(1f).padding(vertical = 4.dp)) {
        Surface(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .then(if (onDelete != null) Modifier.combinedClickable(onClick = { menu = true }, onLongClick = { menu = true }) else Modifier),
            shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerLow,
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    SubLine("${e.time.dateLabel()} · $sub", e is TimelineEvent.Created && e.d.debt.viaNfc, cs.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                Text(amount, style = MaterialTheme.typography.titleSmall.tabular, color = amountColor)
            }
            val edit = LocalEditDebt.current
            val debt = when (e) { is TimelineEvent.Created -> e.d.debt; is TimelineEvent.Settled -> e.d.debt; else -> null }
            if (onDelete != null && debt != null) EntryMenu(menu, { menu = false }, { edit(debt) }, onDelete)
        }
        }
    }
}

private data class Quint(val a: Color, val b: String, val c: String, val d: String, val e: Color)

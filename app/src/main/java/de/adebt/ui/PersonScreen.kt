@file:OptIn(ExperimentalFoundationApi::class)

package de.adebt.ui

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.adebt.*
import de.adebt.data.Debt
import de.adebt.data.DebtState
import de.adebt.data.PersonState
import de.adebt.data.timelineOf
import kotlin.math.roundToInt

@Composable
fun PersonScreen(state: PersonState?, loaded: Boolean, vm: MainViewModel, pad: PaddingValues, onBack: () -> Unit, onAdd: (String) -> Unit) {
    if (state == null) {
        if (loaded) LaunchedEffect(Unit) { onBack() }
        return
    }
    val color = personColor(state.person.id)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var pay by remember { mutableStateOf(false) }
    var nfc by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var deletePerson by remember { mutableStateOf(false) }
    var deleteDebt by remember { mutableStateOf<Debt?>(null) }
    var showSettled by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "bar") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, Modifier.offset(x = (-12).dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück") }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { nfc = true }) { Icon(Icons.Rounded.Nfc, "NFC-Tag beschreiben") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mehr") }
                    DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(16.dp)) {
                        DropdownMenuItem(text = { Text("Umbenennen") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; rename = true })
                        DropdownMenuItem(text = { Text("NFC-Tag beschreiben") }, leadingIcon = { Icon(Icons.Rounded.Nfc, null) }, onClick = { menu = false; nfc = true })
                        DropdownMenuItem(text = { Text("Person löschen") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; deletePerson = true })
                    }
                }
            }
        }
        item(key = "head") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(state.person.name, color, 68.dp)
                Spacer(Modifier.height(10.dp))
                Text(state.person.name, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                AnimatedAmount(state.open, MaterialTheme.typography.displaySmall)
                Text(if (state.open > 0) "noch offen" else "alles beglichen", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.activeTotal > 0) {
                    Spacer(Modifier.height(14.dp))
                    SoftProgress(state.progress, Modifier.padding(horizontal = 24.dp), color = color, height = 10.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${(state.progress * 100).roundToInt()} % von ${state.activeTotal.eur()} zurückgezahlt",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.credit > 0) Text("Guthaben: ${state.credit.eur()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { pay = true }, enabled = state.open > 0, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.Payments, null); Spacer(Modifier.width(8.dp)); Text("Zahlung")
                    }
                    FilledTonalButton(onClick = { onAdd(state.person.name) }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text("Schuld")
                    }
                }
                Spacer(Modifier.height(10.dp))
                PillTabs(listOf("Offen", "Rückblick", "Verlauf"), tab, { tab = it })
            }
        }
        when (tab) {
            0 -> {
                if (state.active.isEmpty()) item(key = "none") {
                    EmptyState(Icons.Rounded.CheckCircle, "Keine offenen Posten", "${state.person.name} schuldet dir gerade nichts.")
                }
                items(state.active.sortedBy { it.debt.createdAt }, key = { it.debt.id }) { d ->
                    DebtRow(d, color, Modifier.animateItem(), onToggle = { vm.setSettled(d.debt, true) }, onLong = { deleteDebt = d.debt })
                }
                if (state.settledDebts.isNotEmpty()) {
                    item(key = "sh") {
                        SectionTitle("Erledigt · ${state.settledDebts.size}", Modifier.animateItem()) {
                            TextButton(onClick = { showSettled = !showSettled }) { Text(if (showSettled) "Ausblenden" else "Anzeigen") }
                        }
                    }
                    if (showSettled) items(state.settledDebts, key = { "s${it.debt.id}" }) { d ->
                        DebtRow(d, color, Modifier.animateItem(), onToggle = { vm.setSettled(d.debt, false) }, onLong = { deleteDebt = d.debt })
                    }
                }
            }
            1 -> item(key = "review") { ReviewPanel(state, color) }
            else -> {
                val ev = timelineOf(listOf(state))
                if (ev.isEmpty()) item(key = "noev") { Text("Noch keine Einträge.") }
                timelineItems(ev, showPerson = false)
            }
        }
    }

    if (pay) PaymentDialog(state.open, { pay = false }) { vm.addPayment(state.person.id, it); pay = false }
    if (nfc) NfcWriteDialog(state.person.name) { nfc = false }
    if (rename) RenameDialog(state.person.name, { rename = false }) { vm.renamePerson(state.person, it) }
    if (deletePerson) ConfirmDialog(
        "${state.person.name} löschen?", "Alle Schulden und Zahlungen dieser Person werden endgültig entfernt.", "Löschen",
        { deletePerson = false },
    ) { vm.deletePerson(state) }
    deleteDebt?.let { d ->
        ConfirmDialog("Eintrag löschen?", "${d.amount.eur()}${d.reason?.let { " · $it" } ?: ""} wird entfernt.", "Löschen", { deleteDebt = null }) { vm.deleteDebt(d) }
    }
}

@Composable
fun DebtRow(d: DebtState, color: Color, modifier: Modifier = Modifier, showPerson: String? = null, onToggle: () -> Unit, onLong: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier.fillMaxWidth().alpha(if (d.settled) 0.75f else 1f), shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow) {
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = {}, onLongClick = onLong)
                .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    (showPerson?.let { "$it · " } ?: "") + (d.debt.reason ?: "Ohne Grund"),
                    style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (d.settled) TextDecoration.LineThrough else null,
                    color = if (d.debt.reason == null) cs.onSurfaceVariant else cs.onSurface,
                )
                val due = d.debt.dueAt
                val sub = buildString {
                    append(d.debt.createdAt.dateLabel())
                    if (d.settled) append(" · erledigt ${d.settledAt!!.dateLabel()}")
                    else if (due != null) append(" · ${dueLabel(due)}")
                }
                Text(
                    sub, style = MaterialTheme.typography.bodySmall,
                    color = if (!d.settled && due != null && isOverdue(due)) cs.error else cs.onSurfaceVariant,
                )
                if (!d.settled && d.paid > 0) {
                    Spacer(Modifier.height(8.dp))
                    SoftProgress(d.paid.toFloat() / d.debt.amount, Modifier.padding(end = 12.dp), color = color, height = 4.dp)
                    Spacer(Modifier.height(4.dp))
                    Text("${d.paid.eur()} von ${d.debt.amount.eur()} bezahlt", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
            Text(
                (if (d.settled) d.debt.amount else d.open).eur(),
                style = MaterialTheme.typography.titleSmall.tabular,
            )
            // Per Zahlung (FIFO) erledigte Posten lassen sich nicht wieder öffnen – nur manuell abgehakte.
            CheckToggle(d.settled, enabled = !d.settled || d.manual, color = cs.tertiary, onClick = onToggle)
        }
    }
}

private enum class Range(val label: String, val days: Long?) {
    D30("30 Tage", 30), M3("3 Monate", 91), M6("6 Monate", 182), Y1("12 Monate", 365), ALL("Gesamt", null)
}

@Composable
private fun ReviewPanel(s: PersonState, color: Color) {
    var range by rememberSaveable { mutableStateOf(Range.M3) }
    val now = remember { System.currentTimeMillis() }
    val first = s.debts.minOfOrNull { it.debt.createdAt } ?: now
    val from = range.days?.let { now - it * DAY } ?: first
    val inRange = s.debts.filter { it.debt.createdAt >= from }.sortedBy { it.debt.createdAt }
    val created = inRange.sumOf { it.debt.amount }
    val repaid = inRange.sumOf { it.debt.amount - it.open }
    val points = remember(s, range) {
        val span = (now - from).coerceAtLeast(1).toFloat()
        val max = created.coerceAtLeast(1).toFloat()
        var cum = 0L
        listOf(0f to 0f) + inRange.map { cum += it.debt.amount; ((it.debt.createdAt - from) / span).coerceIn(0f, 1f) to cum / max } +
            listOf(1f to cum / max)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Range.entries.forEach { r -> FilterChip(selected = r == range, onClick = { range = r }, label = { Text(r.label) }, shape = CircleShape) }
        }
        AppCard {
            Text("Kumulierte Schulden", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedAmount(created, MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            StepChart(points, Modifier.fillMaxWidth().height(160.dp), color)
            Spacer(Modifier.height(8.dp))
            Row {
                Text(from.dateLabel(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("Heute", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Entstanden", created, Modifier.weight(1f))
            StatTile("Beglichen", repaid, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
            StatTile("Offen", created - repaid, Modifier.weight(1f))
        }
        Text(
            "${inRange.size} Einträge im Zeitraum" + if (inRange.isNotEmpty()) " · Ø ${(created / inRange.size).eur()}" else "",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)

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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.adebt.*
import de.adebt.data.Debt
import de.adebt.data.DebtState
import de.adebt.data.PersonState
import de.adebt.data.templates
import de.adebt.data.timelineOf
import de.adebt.data.viaNfc
import de.adebt.data.series
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.launch
import android.content.Context
import android.content.Intent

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
    var pickIcon by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var showSettled by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val ctx = LocalContext.current
    val shareImage: () -> Unit = { scope.launch { ShareImage.share(ctx, state, color.toArgb()) } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "bar") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, Modifier.offset(x = (-12).dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, L.back) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { nfc = true }) { Icon(Icons.Rounded.Nfc, L.writeTag) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, L.more) }
                    DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(16.dp)) {
                        DropdownMenuItem(text = { Text(L.rename) }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { menu = false; rename = true })
                        DropdownMenuItem(text = { Text(L.profilePicture) }, leadingIcon = { Icon(Icons.Rounded.Face, null) }, onClick = { menu = false; pickIcon = true })
                        DropdownMenuItem(text = { Text(L.shareVia) }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, enabled = state.open > 0, onClick = { menu = false; shareReminder(ctx, state) })
                        DropdownMenuItem(text = { Text(L.shareImage) }, leadingIcon = { Icon(Icons.Rounded.Image, null) }, enabled = state.open > 0, onClick = { menu = false; shareImage() })
                        DropdownMenuItem(text = { Text(L.writeTag) }, leadingIcon = { Icon(Icons.Rounded.Nfc, null) }, onClick = { menu = false; nfc = true })
                        DropdownMenuItem(text = { Text(L.deletePerson) }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; deletePerson = true })
                    }
                }
            }
        }
        item(key = "head") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clip(CircleShape).clickable(onClickLabel = L.profilePicture) { pickIcon = true }) {
                    Avatar(state.person.name, color, 68.dp, state.person.icon)
                }
                Spacer(Modifier.height(10.dp))
                Text(state.person.name, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                AnimatedAmount(state.open, MaterialTheme.typography.displaySmall)
                Text(if (state.open > 0) L.stillOpen else L.allSettled, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (state.activeTotal > 0) {
                    Spacer(Modifier.height(14.dp))
                    SoftProgress(state.progress, Modifier.padding(horizontal = 24.dp), color = color, height = 10.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        L.repaidOf(percentOf(state.activeTotal - state.open, state.activeTotal), state.activeTotal.money()),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.credit > 0) Text(L.credit(state.credit.money()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { pay = true }, enabled = state.open > 0, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.Rounded.Payments, null); Spacer(Modifier.width(8.dp)); Text(L.payment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(onClick = { onAdd(state.person.name) }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(8.dp)); Text(L.debt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                val templates = remember(state) { state.templates() }
                if (templates.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    SectionTitle(L.quickAdd)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        templates.forEach { t ->
                            AssistChip(
                                onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.quickAdd(state, t) },
                                label = { Text(t.label(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 200.dp)) },
                                leadingIcon = { Icon(Icons.Rounded.Bolt, null, Modifier.size(18.dp), tint = color) },
                                shape = CircleShape,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = { shareReminder(ctx, state) }, enabled = state.open > 0) {
                        Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(L.remind)
                    }
                    TextButton(onClick = shareImage, enabled = state.open > 0) {
                        Icon(Icons.Rounded.Image, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(L.shareImage)
                    }
                    TextButton(onClick = { nfc = true }) {
                        Icon(Icons.Rounded.Nfc, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(L.writeTag)
                    }
                }
                // Monthly series of this person, each with a way to end it.
                state.series.forEach { d ->
                    Spacer(Modifier.height(8.dp))
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Repeat, L.monthly, Modifier.size(20.dp), tint = color)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    d.amount.money().isolated() + (d.reason?.let { " · ${it.isolated()}" } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(L.repeatsOn(d.repeatDay.num()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { vm.stopRepeat(d) }) { Text(L.stopRepeat) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                PillTabs(listOf(L.tabOpen, L.tabReview, L.tabHistory), tab, { tab = it })
            }
        }
        when (tab) {
            0 -> {
                if (state.active.isEmpty()) item(key = "none") {
                    EmptyState(Icons.Rounded.CheckCircle, L.noOpenItems, L.owesNothing(state.person.name))
                }
                items(state.active.sortedBy { it.debt.createdAt }, key = { it.debt.id }) { d ->
                    DebtRow(d, color, Modifier.animateItem(), onToggle = { vm.setSettled(d.debt, true) }, onDelete = { vm.deleteDebt(d.debt) })
                }
                if (state.settledDebts.isNotEmpty()) {
                    item(key = "sh") {
                        SectionTitle(L.doneCount(state.settledDebts.size), Modifier.animateItem()) {
                            TextButton(onClick = { showSettled = !showSettled }) { Text(if (showSettled) L.hide else L.show) }
                        }
                    }
                    if (showSettled) items(state.settledDebts, key = { "s${it.debt.id}" }) { d ->
                        DebtRow(d, color, Modifier.animateItem(), onToggle = { vm.setSettled(d.debt, false) }, onDelete = { vm.deleteDebt(d.debt) })
                    }
                }
            }
            1 -> item(key = "review") { ReviewPanel(state, color) }
            else -> {
                val ev = timelineOf(listOf(state))
                if (ev.isEmpty()) item(key = "noev") { EmptyState(Icons.Rounded.History, L.noEntries, L.nothingYetText) }
                timelineItems(ev, showPerson = false, onDelete = { vm.deleteDebt(it) })
            }
        }
    }

    if (pay) PaymentDialog(state.open, { pay = false }) { vm.addPayment(state.person.id, it); pay = false }
    if (nfc) NfcWriteDialog(state.person.name) { nfc = false }
    if (pickIcon) IconPickerDialog(state.person.name, color, state.person.icon, { pickIcon = false }) { vm.setIcon(state.person, it) }
    if (rename) RenameDialog(state.person.name, { rename = false }) { vm.renamePerson(state.person, it) }
    if (deletePerson) ConfirmDialog(
        L.deletePersonQ(state.person.name), L.deletePersonText, L.delete,
        { deletePerson = false },
    ) { vm.deletePerson(state) }
}

@Composable
fun DebtRow(d: DebtState, color: Color, modifier: Modifier = Modifier, showPerson: String? = null, onToggle: () -> Unit, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    SwipeToDelete(onDelete, modifier) {
    Surface(Modifier.fillMaxWidth().alpha(if (d.settled) 0.75f else 1f), shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow) {
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = { menu = true }, onLongClick = { menu = true })
                .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    (showPerson?.let { "$it · " } ?: "") + (d.debt.reason ?: L.noReason),
                    style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (d.settled) TextDecoration.LineThrough else null,
                    color = if (d.debt.reason == null) cs.onSurfaceVariant else cs.onSurface,
                )
                val due = d.debt.dueAt
                val sub = buildString {
                    append(d.debt.createdAt.dateLabel())
                    if (d.settled) append(" · " + L.doneOn(d.settledAt!!.dateLabel()))
                    else if (due != null) append(" · ${dueLabel(due)}")
                }
                SubLine(sub, d.debt.viaNfc, if (!d.settled && due != null && isOverdue(due)) cs.error else cs.onSurfaceVariant, monthly = d.debt.repeatDay > 0)
                if (!d.settled && d.paid > 0) {
                    Spacer(Modifier.height(8.dp))
                    SoftProgress(d.paid.toFloat() / d.debt.amount, Modifier.padding(end = 12.dp), color = color, height = 4.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(L.paidOf(d.paid.money(), d.debt.amount.money()), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
            Text(
                (if (d.settled) d.debt.amount else d.open).money(),
                style = MaterialTheme.typography.titleSmall.tabular,
            )
            // Items settled by payments (FIFO) cannot be reopened – only manually checked ones.
            CheckToggle(d.settled, enabled = !d.settled || d.manual, color = cs.tertiary, onClick = onToggle)
        }
        val edit = LocalEditDebt.current
        EntryMenu(menu, { menu = false }, { edit(d.debt) }, onDelete)
    }
    }
}

private enum class Range(val days: Long?) {
    D30(30), M3(91), M6(182), Y1(365), ALL(null);
    val label: String get() = when (this) { D30 -> L.r30; M3 -> L.r3m; M6 -> L.r6m; Y1 -> L.r12m; ALL -> L.rAll }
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
            Text(L.cumulative, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedAmount(created, MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            StepChart(points, Modifier.fillMaxWidth().height(160.dp), color)
            Spacer(Modifier.height(8.dp))
            Row {
                Text(from.dateLabel(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(L.today, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(L.created, created, Modifier.weight(1f))
            StatTile(L.repaid, repaid, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
            StatTile(L.open, created - repaid, Modifier.weight(1f))
        }
        Text(
            L.entriesInRange(inRange.size) + if (inRange.isNotEmpty()) " · ${L.avg} ${(created / inRange.size).money()}" else "",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Opens the Android share sheet with a friendly, ready-to-send reminder text. Nothing goes online. */
fun shareReminder(ctx: Context, s: PersonState) {
    val items = s.active.sortedBy { it.debt.createdAt }.take(10).map { d ->
        val what = d.debt.reason ?: L.noReason
        (if (s.active.size == 1) what else "$what (${d.debt.createdAt.dateLabel()})") to d.open.money()
    }
    val first = s.person.name.trim().substringBefore(' ')
    val text = L.remindText(first, s.open.money(), items)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { ctx.startActivity(Intent.createChooser(send, L.shareVia)) }
}

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package de.adebt.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.adebt.*
import de.adebt.data.Debt
import de.adebt.data.Template
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay

private val fieldShape = RoundedCornerShape(16.dp)

@Composable
fun AddDebtSheet(
    persons: List<String>,
    preset: String?,
    templatesFor: (String) -> List<Template>,
    onDismiss: () -> Unit,
    onDueChosen: () -> Unit,
    /** When set, the sheet edits this existing entry instead of creating a new one. */
    edit: Debt? = null,
    /** name, cents, reason, due date, repeat monthly, day the money was lent */
    onSave: (String, Long, String?, Long?, Boolean, java.time.LocalDate) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable { mutableStateOf(preset ?: "") }
    var amount by rememberSaveable { mutableStateOf(edit?.let { centsToInput(it.amount) } ?: "") }
    var reason by rememberSaveable { mutableStateOf(edit?.reason ?: "") }
    var due by rememberSaveable { mutableStateOf(edit?.dueAt) }
    var monthly by rememberSaveable { mutableStateOf((edit?.repeatDay ?: 0) > 0) }
    // Day the money was lent: today for new entries, any earlier day can be chosen (epoch day, saveable).
    var day by rememberSaveable { mutableStateOf((edit?.createdAt ?: System.currentTimeMillis()).localDate().toEpochDay()) }
    var pickDate by remember { mutableStateOf(false) }
    var pickDay by remember { mutableStateOf(false) }
    val cents = parseCents(amount)
    val nameFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (edit != null) return@LaunchedEffect; delay(250); runCatching { (if (preset == null) nameFocus else amountFocus).requestFocus() } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (edit != null) L.editEntryTitle else L.newDebt, style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                name, { name = it }, label = { Text(L.whoOwes) }, singleLine = true, shape = fieldShape,
                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
            )
            val suggestions = persons.filter { it.contains(name.trim(), true) && !it.equals(name.trim(), true) }.take(8)
            AnimatedVisibility(suggestions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { p ->
                        SuggestionChip(onClick = { name = p; runCatching { amountFocus.requestFocus() } }, label = { Text(p) }, shape = CircleShape)
                    }
                }
            }
            OutlinedTextField(
                amount, { amount = amountInput(it) },
                label = { Text(L.amount) }, singleLine = true, shape = fieldShape,
                suffix = { Text(Money.symbol) },
                textStyle = MaterialTheme.typography.headlineSmall.tabular,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(amountFocus),
            )
            // The person's usual amounts (with reason) replace the generic presets once known.
            val tpl = templatesFor(name)
            if (edit == null) AnimatedContent(tpl.isNotEmpty(), label = "presets") { personal ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (personal) tpl.forEach { t ->
                        FilterChip(
                            selected = cents == t.amount && reason.trim() == (t.reason ?: ""),
                            onClick = { amount = centsToInput(t.amount); reason = t.reason ?: "" },
                            label = { Text(t.label(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 180.dp)) },
                            leadingIcon = { Icon(Icons.Rounded.Bolt, null, Modifier.size(16.dp)) },
                            shape = CircleShape,
                        )
                    } else listOf(5, 10, 20, 50).forEach { v ->
                        FilterChip(selected = cents == v * 100L, onClick = { amount = "$v" }, label = { Text((v * 100L).moneyWhole()) }, shape = CircleShape)
                    }
                }
            }
            OutlinedTextField(
                reason, { reason = it }, label = { Text(L.reasonOpt) }, singleLine = true, shape = fieldShape,
                leadingIcon = { Icon(Icons.Rounded.Notes, null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InputChip(
                    selected = day != java.time.LocalDate.now().toEpochDay(),
                    onClick = { pickDay = true },
                    label = { Text(L.entryDate(java.time.LocalDate.ofEpochDay(day).label())) },
                    leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(18.dp)) },
                    shape = CircleShape,
                )
                InputChip(
                    selected = due != null,
                    onClick = { pickDate = true },
                    label = { Text(due?.let { L.dueAt(dueDate(it).label()) } ?: L.dueAndReminder) },
                    leadingIcon = { Icon(Icons.Rounded.Event, null, Modifier.size(18.dp)) },
                    trailingIcon = due?.let { { IconButton(onClick = { due = null }, Modifier.size(20.dp)) { Icon(Icons.Rounded.Close, L.remove, Modifier.size(16.dp)) } } },
                    shape = CircleShape,
                )
            }
            // Off by default. When editing, only the current entry of a series can switch it off.
            if (edit == null || edit.repeatDay > 0) Row(
                Modifier.fillMaxWidth().clip(fieldShape).toggleable(monthly, role = Role.Switch) { monthly = it }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Repeat, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(L.repeatMonthly, style = MaterialTheme.typography.bodyLarge)
                    if (monthly) Text(
                        L.repeatsOn((edit?.repeatDay ?: java.time.LocalDate.ofEpochDay(day).dayOfMonth).num()),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(monthly, null)
            }
            Button(
                onClick = { onSave(name, cents!!, reason, due, monthly, java.time.LocalDate.ofEpochDay(day)) },
                enabled = name.isNotBlank() && cents != null,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = fieldShape,
            ) {
                Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(8.dp))
                Text(cents?.let { L.saveAmount(it.money()) } ?: L.saveBtn)
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = due ?: (System.currentTimeMillis() + 7 * DAY))
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = { due = state.selectedDateMillis; pickDate = false; if (due != null) onDueChosen() }) { Text(L.apply) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(L.cancel) } },
        ) { DatePicker(state, showModeToggle = false) }
    }

    if (pickDay) {
        // DatePicker works in UTC midnights; only today and earlier days can be chosen.
        val today = java.time.LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = day * DAY,
            yearRange = 2000..today.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toEpochDay() * DAY
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDay = false },
            confirmButton = {
                TextButton(onClick = { state.selectedDateMillis?.let { day = minOf(dueDate(it).toEpochDay(), today.toEpochDay()) }; pickDay = false }) { Text(L.apply) }
            },
            dismissButton = { TextButton(onClick = { pickDay = false }) { Text(L.cancel) } },
        ) { DatePicker(state, showModeToggle = false) }
    }
}

@Composable
fun PaymentDialog(open: Long, onDismiss: () -> Unit, onPay: (Long) -> Unit) {
    var amount by rememberSaveable { mutableStateOf("") }
    val cents = parseCents(amount)
    val ok = cents != null && cents <= open
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Payments, null) },
        title = { Text(L.recordPayment) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(L.fifoHint, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    amount, { amount = amountInput(it) },
                    label = { Text(L.amount) }, suffix = { Text(Money.symbol) }, singleLine = true, shape = fieldShape,
                    isError = cents != null && cents > open,
                    supportingText = { if (cents != null && cents > open) Text(L.atMostOpen(open.money())) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                AssistChip(onClick = { amount = centsToInput(open) }, label = { Text(L.all(open.money())) }, shape = CircleShape)
            }
        },
        confirmButton = { Button(onClick = { onPay(cents!!) }, enabled = ok) { Text(L.settle) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

@Composable
fun NfcWriteDialog(personName: String?, persons: List<String> = emptyList(), onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(personName ?: "") }
    val nfc = LocalNfc.current
    val ctx = LocalContext.current
    var amount by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var stage by remember { mutableIntStateOf(0) } // 0 input, 1 waiting, 2 done
    var error by remember { mutableStateOf<String?>(null) }
    val cents = parseCents(amount)
    var nfcOn by remember { mutableStateOf(nfc?.enabled == true) }
    LaunchedEffect(Unit) {
        while (true) {
            val on = nfc?.enabled == true
            if (on && !nfcOn) nfc?.refresh()
            nfcOn = on; delay(700)
        }
    } // detect NFC being switched on
    DisposableEffect(Unit) { onDispose { nfc?.stop() } }
    LaunchedEffect(stage) { if (stage == 2) { delay(1400); onDismiss() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.writeTag) },
        text = {
            AnimatedContent(stage, label = "nfc") { st ->
                when {
                    nfc == null || !nfc.available -> Text(L.noNfc)
                    st == 0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(L.nfcHint(name.trim().ifBlank { "…" }), style = MaterialTheme.typography.bodyMedium)
                        if (personName == null) {
                            OutlinedTextField(
                                name, { name = it }, label = { Text(L.whoOwes) }, singleLine = true, shape = fieldShape,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            )
                            val sug = persons.filter { it.contains(name.trim(), true) && !it.equals(name.trim(), true) }.take(6)
                            if (sug.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                sug.forEach { p -> SuggestionChip(onClick = { name = p }, label = { Text(p) }, shape = CircleShape) }
                            }
                        }
                        OutlinedTextField(
                            amount, { amount = amountInput(it) },
                            label = { Text(L.amountPerScan) }, suffix = { Text(Money.symbol) }, singleLine = true, shape = fieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(reason, { reason = it }, label = { Text(L.reasonOpt) }, singleLine = true, shape = fieldShape)
                        if (!nfcOn) TextButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) {
                            Icon(Icons.Rounded.Settings, null); Spacer(Modifier.width(6.dp)); Text(L.nfcOff)
                        }
                    }
                    st == 1 -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        NfcPulse()
                        Spacer(Modifier.height(16.dp))
                        Text(L.holdTag, textAlign = TextAlign.Center)
                        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
                    }
                    else -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val s = remember { Animatable(0f) }
                        LaunchedEffect(Unit) { s.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 300f)) }
                        Box(Modifier.size(72.dp).scale(s.value).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(40.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(L.tagWritten, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = {
            if (stage == 0 && nfc?.available == true) Button(
                enabled = cents != null && name.isNotBlank() && nfcOn,
                onClick = {
                    stage = 1; error = null
                    nfc.startWrite(NfcTag.message(ctx.packageName, NfcTag.Data(name.trim(), cents!!, reason.trim().ifBlank { null }))) { err ->
                        if (err == null) stage = 2 else error = err
                    }
                },
            ) { Text(L.writeTag) }
        },
        dismissButton = { if (stage != 2) TextButton(onClick = onDismiss) { Text(if (stage == 0) L.cancel else L.close) } },
    )
}

@Composable
private fun NfcPulse() {
    val inf = rememberInfiniteTransition(label = "pulse")
    val p by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearOutSlowInEasing)), label = "p")
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
        for (i in 0..1) {
            val q = (p + i * 0.5f) % 1f
            Box(
                Modifier.size(120.dp).graphicsLayer { scaleX = 0.4f + q * 0.6f; scaleY = scaleX; alpha = 1f - q }
                    .clip(CircleShape).background(color.copy(alpha = 0.25f))
            )
        }
        Box(Modifier.size(56.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Nfc, null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
fun PasswordDialog(title: String, text: String, confirm: Boolean, onDismiss: () -> Unit, onOk: (CharArray) -> Unit) {
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    val valid = pw.length >= 6 && (!confirm || pw == pw2)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    pw, { pw = it }, label = { Text(L.password) }, singleLine = true, shape = fieldShape,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { if (confirm) Text(L.min6) },
                )
                if (confirm) OutlinedTextField(
                    pw2, { pw2 = it }, label = { Text(L.repeat) }, singleLine = true, shape = fieldShape,
                    visualTransformation = PasswordVisualTransformation(), isError = pw2.isNotEmpty() && pw != pw2,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }
        },
        confirmButton = { Button(onClick = { onOk(pw.toCharArray()) }, enabled = valid) { Text(L.next) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, action: String, onDismiss: () -> Unit, onOk: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            Button(onClick = { onOk(); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(action) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.rename) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, shape = fieldShape) },
        confirmButton = { Button(onClick = { onOk(name); onDismiss() }, enabled = name.isNotBlank()) { Text(L.saveBtn) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

/** "20,00 € · Pizza" */
fun Template.label(): String = amount.money().isolated() + (reason?.let { " · ${it.isolated()}" } ?: "")

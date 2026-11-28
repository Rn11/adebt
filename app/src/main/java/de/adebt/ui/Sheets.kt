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
import kotlinx.coroutines.delay

private val fieldShape = RoundedCornerShape(16.dp)

@Composable
fun AddDebtSheet(
    persons: List<String>,
    preset: String?,
    onDismiss: () -> Unit,
    onDueChosen: () -> Unit,
    onSave: (String, Long, String?, Long?) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by rememberSaveable { mutableStateOf(preset ?: "") }
    var amount by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    val cents = parseCents(amount)
    val nameFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(250); runCatching { (if (preset == null) nameFocus else amountFocus).requestFocus() } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Neue Schuld", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                name, { name = it }, label = { Text("Wer schuldet dir etwas?") }, singleLine = true, shape = fieldShape,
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
                amount, { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                label = { Text("Betrag") }, singleLine = true, shape = fieldShape,
                suffix = { Text("€") },
                textStyle = MaterialTheme.typography.headlineSmall.tabular,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(amountFocus),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20, 50).forEach { v ->
                    FilterChip(selected = cents == v * 100L, onClick = { amount = "$v" }, label = { Text("$v €") }, shape = CircleShape)
                }
            }
            OutlinedTextField(
                reason, { reason = it }, label = { Text("Grund (optional)") }, singleLine = true, shape = fieldShape,
                leadingIcon = { Icon(Icons.Rounded.Notes, null) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            InputChip(
                selected = due != null,
                onClick = { pickDate = true },
                label = { Text(due?.let { "Fällig am ${dueDate(it).label()}" } ?: "Fälligkeit & Erinnerung") },
                leadingIcon = { Icon(Icons.Rounded.Event, null, Modifier.size(18.dp)) },
                trailingIcon = due?.let { { IconButton(onClick = { due = null }, Modifier.size(20.dp)) { Icon(Icons.Rounded.Close, "Entfernen", Modifier.size(16.dp)) } } },
                shape = CircleShape,
            )
            Button(
                onClick = { onSave(name, cents!!, reason, due) },
                enabled = name.isNotBlank() && cents != null,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = fieldShape,
            ) {
                Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(8.dp))
                Text(cents?.let { "${it.eur()} speichern" } ?: "Speichern")
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = due ?: (System.currentTimeMillis() + 7 * DAY))
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = { due = state.selectedDateMillis; pickDate = false; if (due != null) onDueChosen() }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Abbrechen") } },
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
        title = { Text("Zahlung erfassen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Wird automatisch mit den ältesten offenen Posten verrechnet.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    amount, { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Betrag") }, suffix = { Text("€") }, singleLine = true, shape = fieldShape,
                    isError = cents != null && cents > open,
                    supportingText = { if (cents != null && cents > open) Text("Höchstens ${open.eur()} offen") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                AssistChip(onClick = { amount = centsToInput(open) }, label = { Text("Alles: ${open.eur()}") }, shape = CircleShape)
            }
        },
        confirmButton = { Button(onClick = { onPay(cents!!) }, enabled = ok) { Text("Verrechnen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun NfcWriteDialog(personName: String, onDismiss: () -> Unit) {
    val nfc = LocalNfc.current
    val ctx = LocalContext.current
    var amount by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var stage by remember { mutableIntStateOf(0) } // 0 Eingabe, 1 warten, 2 fertig
    var error by remember { mutableStateOf<String?>(null) }
    val cents = parseCents(amount)
    DisposableEffect(Unit) { onDispose { nfc?.stop() } }
    LaunchedEffect(stage) { if (stage == 2) { delay(1400); onDismiss() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("NFC-Tag beschreiben") },
        text = {
            AnimatedContent(stage, label = "nfc") { st ->
                when {
                    nfc == null || !nfc.available -> Text("Dieses Gerät hat kein NFC.")
                    st == 0 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Beim Scannen wird sofort eine Schuld für $personName gebucht – auch wenn Adebt geschlossen ist.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            amount, { amount = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("Betrag pro Scan") }, suffix = { Text("€") }, singleLine = true, shape = fieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(reason, { reason = it }, label = { Text("Grund (optional)") }, singleLine = true, shape = fieldShape)
                        if (!nfc.enabled) TextButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }) {
                            Icon(Icons.Rounded.Settings, null); Spacer(Modifier.width(6.dp)); Text("NFC ist aus – einschalten")
                        }
                    }
                    st == 1 -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        NfcPulse()
                        Spacer(Modifier.height(16.dp))
                        Text("Halte jetzt den Tag an die Rückseite deines Handys.", textAlign = TextAlign.Center)
                        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
                    }
                    else -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val s = remember { Animatable(0f) }
                        LaunchedEffect(Unit) { s.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 300f)) }
                        Box(Modifier.size(72.dp).scale(s.value).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(40.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Tag beschrieben!", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
        confirmButton = {
            if (stage == 0 && nfc?.available == true) Button(
                enabled = cents != null && nfc.enabled,
                onClick = {
                    stage = 1; error = null
                    nfc.startWrite(NfcTag.message(ctx.packageName, NfcTag.Data(personName, cents!!, reason.trim().ifBlank { null }))) { err ->
                        if (err == null) stage = 2 else error = err
                    }
                },
            ) { Text("Tag beschreiben") }
        },
        dismissButton = { if (stage != 2) TextButton(onClick = onDismiss) { Text(if (stage == 0) "Abbrechen" else "Schließen") } },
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
                    pw, { pw = it }, label = { Text("Passwort") }, singleLine = true, shape = fieldShape,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { if (confirm) Text("Mindestens 6 Zeichen") },
                )
                if (confirm) OutlinedTextField(
                    pw2, { pw2 = it }, label = { Text("Wiederholen") }, singleLine = true, shape = fieldShape,
                    visualTransformation = PasswordVisualTransformation(), isError = pw2.isNotEmpty() && pw != pw2,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }
        },
        confirmButton = { Button(onClick = { onOk(pw.toCharArray()) }, enabled = valid) { Text("Weiter") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Umbenennen") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, shape = fieldShape) },
        confirmButton = { Button(onClick = { onOk(name); onDismiss() }, enabled = name.isNotBlank()) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

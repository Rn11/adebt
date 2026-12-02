package de.adebt.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

import de.adebt.L
import de.adebt.Languages
import de.adebt.normalizeLanguage
import de.adebt.MainActivity
import de.adebt.MainViewModel
import de.adebt.AppSettings
import de.adebt.Money
import de.adebt.Reminders
import de.adebt.timeLabel
import de.adebt.Prefs
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import java.util.Currency
import androidx.compose.ui.platform.LocalContext
import de.adebt.data.PersonState
import de.adebt.money
import de.adebt.dateLabel
import de.adebt.Shortcuts
import java.time.LocalDate

@Composable
fun MoreScreen(vm: MainViewModel, persons: List<String>, pad: PaddingValues, onArchive: () -> Unit) {
    var nfcOpen by remember { mutableStateOf(false) }
    var exportPw by remember { mutableStateOf<CharArray?>(null) }
    var askExportPw by remember { mutableStateOf(false) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pw = exportPw
        if (uri != null && pw != null) vm.exportBackup(uri, pw)
        exportPw = null
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importUri = it }
    // Automatic backup: password first, then the folder. With a password already set, only the folder.
    val auto by vm.autoBackup.collectAsState()
    var askAutoPw by remember { mutableStateOf(false) }
    var autoPw by remember { mutableStateOf<CharArray?>(null) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pw = autoPw
        autoPw = null
        if (uri == null) pw?.fill('\u0000')
        else if (pw != null) vm.enableAutoBackup(uri, pw)
        else vm.setAutoBackupFolder(uri)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 16.dp, bottom = pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(L.more, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 4.dp)) }
        item { ActionRow(Icons.Rounded.Nfc, L.writeTag, L.writeTagSub) { nfcOpen = true } }
        item { ActionRow(Icons.Rounded.Inventory2, L.archive, L.archiveSub, onArchive) }
        item { SectionTitle(L.settings) }
        item { SettingsCard(vm) }
        item { SectionTitle(L.backup) }
        item {
            AppCard {
                Text(
                    L.backupText,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { askExportPw = true }, Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Backup, null); Spacer(Modifier.width(6.dp)); Text(L.save)
                    }
                    FilledTonalButton(onClick = { importer.launch(arrayOf("*/*")) }, Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Restore, null); Spacer(Modifier.width(6.dp)); Text(L.load)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = auto.enabled) { runCatching { folderPicker.launch(null) } }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (auto.enabled && auto.failed) Icons.Rounded.ErrorOutline else Icons.Rounded.Update, null,
                        tint = if (auto.enabled && auto.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(L.autoBackup, style = MaterialTheme.typography.titleSmall)
                        Text(
                            when {
                                !auto.enabled -> L.autoBackupOff
                                auto.failed -> L.autoBackupFailed
                                else -> L.autoBackupOn(auto.lastSuccess.takeIf { it > 0 }?.dateLabel())
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (auto.enabled && auto.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = auto.enabled,
                        onCheckedChange = { on -> if (on) askAutoPw = true else vm.disableAutoBackup() },
                    )
                }
            }
        }
        item { SectionTitle(L.security) }
        item {
            val act = LocalContext.current as? MainActivity
            val available = remember { act?.lockAvailable() == true }
            var lockOn by remember { mutableStateOf(act?.let { Prefs.lockEnabled(it) } == true) }
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Fingerprint, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(L.appLock, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (available || lockOn) L.appLockText else L.appLockUnavailable,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = lockOn, enabled = available || lockOn,
                        onCheckedChange = { on -> lockOn = on; act?.setLockEnabled(on) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                var blockOn by remember { mutableStateOf(act?.let { Prefs.screenshotBlock(it) } != false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ScreenLockPortrait, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(L.screenshotBlock, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (lockOn) L.screenshotBlockLocked else L.screenshotBlockText,
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    // The app lock always keeps the window secure, so the switch is fixed while it is on.
                    Switch(
                        checked = blockOn || lockOn, enabled = !lockOn,
                        onCheckedChange = { on -> blockOn = on; act?.setScreenshotBlock(on) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VisibilityOff, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(L.hideAmounts, style = MaterialTheme.typography.titleSmall)
                        Text(L.hideAmountsText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = AppSettings.hideAmounts,
                        onCheckedChange = { on -> act?.let { AppSettings.setHideAmounts(it, on) }; vm.refreshWidget() },
                    )
                }
                Bullet(Icons.Rounded.Widgets, L.widget, L.widgetText)
            }
        }
        item { SectionTitle(L.privacy) }
        item {
            AppCard {
                Bullet(Icons.Rounded.CloudOff, L.noInternet, L.noInternetText)
                Bullet(Icons.Rounded.Lock, L.encrypted, L.encryptedText)
                Bullet(Icons.Rounded.Shield, L.noGoogle, L.noGoogleText)
                Bullet(Icons.Rounded.Nfc, "NFC", L.nfcInfo)
            }
        }
        item {
            Text(
                "Adebt ${version()} · ${L.openSource}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }

    if (nfcOpen) NfcWriteDialog(null, persons) { nfcOpen = false }
    if (askExportPw) PasswordDialog(
        L.encryptBackup, L.encryptBackupText, confirm = true,
        onDismiss = { askExportPw = false },
    ) { pw ->
        askExportPw = false; exportPw = pw
        exporter.launch("${L.backupFileName}-${LocalDate.now()}.adebt")
    }
    if (askAutoPw) PasswordDialog(
        L.encryptBackup, L.encryptBackupText, confirm = true,
        onDismiss = { askAutoPw = false },
    ) { pw ->
        askAutoPw = false; autoPw = pw
        if (runCatching { folderPicker.launch(null) }.isFailure) { pw.fill('\u0000'); autoPw = null }
    }
    importUri?.let { uri ->
        PasswordDialog(
            L.loadBackup, L.loadBackupText, confirm = false,
            onDismiss = { importUri = null },
        ) { pw -> importUri = null; vm.importBackup(uri, pw) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsCard(vm: MainViewModel) {
    val act = LocalContext.current as? MainActivity
    var pickCurrency by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickLanguage by remember { mutableStateOf(false) }
    var reminderMinutes by remember { mutableIntStateOf(act?.let { Prefs.reminderMinutes(it) } ?: 9 * 60) }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Contrast, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Text(L.appearance, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(12.dp))
        val options = listOf(Prefs.THEME_AUTO to L.themeAuto, Prefs.THEME_LIGHT to L.themeLight, Prefs.THEME_DARK to L.themeDark)
        val current = act?.themeMode?.intValue ?: Prefs.THEME_AUTO
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (value, label) ->
                SegmentedButton(
                    selected = current == value, onClick = { act?.setThemeMode(value) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    icon = {}, // no check mark: it cut off longer labels ("Automatis…") on small phones
                ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { pickLanguage = true }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Translate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(L.language, style = MaterialTheme.typography.titleSmall)
                Text(languageLabel(AppSettings.language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { pickCurrency = true }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Payments, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(L.currency, style = MaterialTheme.typography.titleSmall)
                Text(currencyLabel(Money.code), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { pickTime = true }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(L.reminders, style = MaterialTheme.typography.titleSmall)
                Text(L.remindersAt(timeLabel(reminderMinutes)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (pickTime) ReminderTimeDialog(reminderMinutes, onDismiss = { pickTime = false }) { m ->
        pickTime = false
        reminderMinutes = m
        vm.setReminderMinutes(m)
    }
    if (pickLanguage) LanguageDialog(onDismiss = { pickLanguage = false }) { code ->
        pickLanguage = false
        act?.let { AppSettings.setLanguage(it, code); Reminders.createChannel(it); Shortcuts.update(it) }
        vm.refreshWidget()
    }
    if (pickCurrency) CurrencyDialog(
        onDismiss = { pickCurrency = false },
    ) { code ->
        pickCurrency = false
        act?.let { Money.set(it, code) }
        vm.refreshWidget()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    val state = rememberTimePickerState(minutes / 60, minutes % 60, android.text.format.DateFormat.is24HourFormat(ctx))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.reminders) },
        text = { TimePicker(state) },
        confirmButton = { TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text(L.apply) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

private fun currencyLabel(code: String?): String {
    if (code == null) return L.currencyAuto(Money.regionCurrency().currencyCode)
    val c = runCatching { Currency.getInstance(code) }.getOrNull() ?: return code
    return "${c.getDisplayName(de.adebt.appLocale())} (${Money.symbolOf(c)})"
}

private fun languageLabel(code: String?): String {
    val name = { c: String -> Languages.firstOrNull { it.first == c }?.second }
    if (code != null) return name(code) ?: code
    return "${L.languageAuto} (${name(normalizeLanguage(java.util.Locale.getDefault().language)) ?: "English"})"
}

@Composable
private fun LanguageDialog(onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val codes: List<String?> = listOf(null) + Languages.map { it.first }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.language) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(codes) { code ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(code) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = AppSettings.language == code, onClick = { onPick(code) })
                        Text(languageLabel(code), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

@Composable
private fun CurrencyDialog(onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val region = Money.regionCurrency().currencyCode
    val codes: List<String?> = listOf(null) + (listOf(region) + Money.choices).distinct()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.currency) },
        text = {
            Column {
                Text(L.currencyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(codes) { code ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(code) }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = Money.code == code, onClick = { onPick(code) })
                            Text(currencyLabel(code), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.cancel) } },
    )
}

@Composable
private fun version(): String {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Bullet(icon: ImageVector, title: String, text: String) {
    Row(Modifier.padding(vertical = 8.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ArchiveScreen(states: List<PersonState>, vm: MainViewModel, pad: PaddingValues, onBack: () -> Unit) {
    val groups = states.filter { it.settledDebts.isNotEmpty() }.sortedBy { it.person.name.lowercase() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, Modifier.offset(x = (-12).dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, L.back) }
                Text(L.archive, style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (groups.isEmpty()) item { EmptyState(Icons.Rounded.Inventory2, L.archiveEmpty, L.archiveEmptyText) }
        groups.forEach { g ->
            item(key = "h${g.person.id}") {
                SectionTitle("${g.person.name} · ${g.settledDebts.sumOf { it.debt.amount }.money()}", Modifier.animateItem())
            }
            items(g.settledDebts, key = { it.debt.id }) { d ->
                DebtRow(d, personColor(g.person.id), Modifier.animateItem(), onToggle = { vm.setSettled(d.debt, false) }, onDelete = { vm.deleteDebt(d.debt) })
            }
        }
    }
}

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
import androidx.compose.ui.unit.dp

import de.adebt.L
import de.adebt.MainActivity
import de.adebt.MainViewModel
import de.adebt.Prefs
import androidx.compose.ui.platform.LocalContext
import de.adebt.data.PersonState
import de.adebt.eur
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

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 16.dp, bottom = pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(L.more, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 4.dp)) }
        item { ActionRow(Icons.Rounded.Nfc, L.writeTag, L.writeTagSub) { nfcOpen = true } }
        item { ActionRow(Icons.Rounded.Inventory2, L.archive, L.archiveSub, onArchive) }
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
    importUri?.let { uri ->
        PasswordDialog(
            L.loadBackup, L.loadBackupText, confirm = false,
            onDismiss = { importUri = null },
        ) { pw -> importUri = null; vm.importBackup(uri, pw) }
    }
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
                SectionTitle("${g.person.name} · ${g.settledDebts.sumOf { it.debt.amount }.eur()}", Modifier.animateItem())
            }
            items(g.settledDebts, key = { it.debt.id }) { d ->
                DebtRow(d, personColor(g.person.id), Modifier.animateItem(), onToggle = { vm.setSettled(d.debt, false) }, onLong = {})
            }
        }
    }
}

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

import de.adebt.MainViewModel
import de.adebt.data.PersonState
import de.adebt.eur
import java.time.LocalDate

@Composable
fun MoreScreen(vm: MainViewModel, pad: PaddingValues, onArchive: () -> Unit) {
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
        item { Text("Mehr", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 4.dp)) }
        item { ActionRow(Icons.Rounded.Inventory2, "Archiv", "Alle erledigten Schulden", onArchive) }
        item { SectionTitle("Sicherung") }
        item {
            AppCard {
                Text(
                    "Deine Daten verlassen nie das Gerät. Für einen Handywechsel kannst du eine passwortgeschützte Sicherungsdatei erstellen und z. B. auf einen USB-Stick kopieren.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { askExportPw = true }, Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Backup, null); Spacer(Modifier.width(6.dp)); Text("Sichern")
                    }
                    FilledTonalButton(onClick = { importer.launch(arrayOf("*/*")) }, Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Restore, null); Spacer(Modifier.width(6.dp)); Text("Laden")
                    }
                }
            }
        }
        item { SectionTitle("Datenschutz") }
        item {
            AppCard {
                Bullet(Icons.Rounded.CloudOff, "Kein Internet", "Die App hat keine Internet-Berechtigung.")
                Bullet(Icons.Rounded.Lock, "Verschlüsselt", "Datenbank mit SQLCipher (AES-256), Schlüssel im Android-Keystore.")
                Bullet(Icons.Rounded.Shield, "Kein Google-Backup", "Keine Google-Dienste, kein automatisches Cloud-Backup.")
                Bullet(Icons.Rounded.Nfc, "NFC", "Tags beschreibst du in der Ansicht einer Person (NFC-Symbol oben rechts).")
            }
        }
        item {
            Text(
                "Adebt ${version()} · quelloffen", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }

    if (askExportPw) PasswordDialog(
        "Sicherung verschlüsseln", "Ohne dieses Passwort lässt sich die Sicherung nicht öffnen. Bitte gut merken.", confirm = true,
        onDismiss = { askExportPw = false },
    ) { pw ->
        askExportPw = false; exportPw = pw
        exporter.launch("adebt-sicherung-${LocalDate.now()}.adebt")
    }
    importUri?.let { uri ->
        PasswordDialog(
            "Sicherung laden", "Achtung: Alle aktuellen Daten werden durch die Sicherung ersetzt.", confirm = false,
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
                IconButton(onClick = onBack, Modifier.offset(x = (-12).dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück") }
                Text("Archiv", style = MaterialTheme.typography.headlineMedium)
            }
        }
        if (groups.isEmpty()) item { EmptyState(Icons.Rounded.Inventory2, "Archiv ist leer", "Erledigte Schulden landen automatisch hier.") }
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

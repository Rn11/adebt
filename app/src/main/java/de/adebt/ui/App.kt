@file:OptIn(ExperimentalMaterial3Api::class)

package de.adebt.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.adebt.L
import de.adebt.MainViewModel
import de.adebt.data.Debt
import de.adebt.data.PersonState
import de.adebt.data.templates

sealed interface Screen {
    data object Home : Screen
    data object Timeline : Screen
    data object More : Screen
    data object Archive : Screen
    data class Detail(val id: Long) : Screen
}

private val tabs = listOf(Screen.Home, Screen.Timeline, Screen.More)

@Composable
fun AdebtApp(vm: MainViewModel) {
    val states by vm.states.collectAsStateWithLifecycle()
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val current = stack.last()
    val ctx = LocalContext.current
    BackHandler(stack.size > 1) { stack.removeAt(stack.lastIndex) }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        // collectLatest: a new message replaces the current one right away instead of queueing behind it.
        vm.events.collectLatest { e ->
            snackbar.currentSnackbarData?.dismiss()
            coroutineScope {
                // Short, fixed display time; a bit longer when there is an undo button.
                val timer = launch { delay(if (e.action != null) 4_000 else 2_500); snackbar.currentSnackbarData?.dismiss() }
                val r = snackbar.showSnackbar(e.text, e.action, duration = SnackbarDuration.Indefinite)
                timer.cancel()
                if (r == SnackbarResult.ActionPerformed) e.onAction?.invoke()
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val askNotif = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    var addFor by remember { mutableStateOf<String?>(null) } // null = closed, "" = no preset person
    var editing by remember { mutableStateOf<Debt?>(null) }
    val all = states ?: emptyList()
    val openAdd by vm.openAdd.collectAsStateWithLifecycle()
    LaunchedEffect(openAdd) {
        if (openAdd) { stack.clear(); stack.add(Screen.Home); addFor = ""; vm.openAdd.value = false }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                // Swipe the message away to either side.
                key(data) {
                    val state = rememberSwipeToDismissBoxState(confirmValueChange = {
                        if (it != SwipeToDismissBoxValue.Settled) data.dismiss()
                        true
                    })
                    SwipeToDismissBox(state, backgroundContent = {}) { Snackbar(data, shape = RoundedCornerShape(16.dp)) }
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(current in tabs, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                    val items = listOf(
                        Triple(Screen.Home, L.navHome, Icons.Rounded.DonutLarge),
                        Triple(Screen.Timeline, L.navTimeline, Icons.Rounded.Timeline),
                        Triple(Screen.More, L.navMore, Icons.Rounded.MoreHoriz),
                    )
                    items.forEach { (s, label, icon) ->
                        NavigationBarItem(
                            selected = current == s,
                            onClick = { stack.clear(); stack.add(s) },
                            icon = { Icon(icon, null) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(current == Screen.Home, enter = scaleIn(spring(dampingRatio = 0.6f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                ExtendedFloatingActionButton(
                    onClick = { addFor = "" },
                    icon = { Icon(Icons.Rounded.Add, null) },
                    text = { Text(L.newDebt) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { pad ->
        AnimatedContent(
            current,
            transitionSpec = {
                val forward = targetState is Screen.Detail || targetState == Screen.Archive
                val back = initialState is Screen.Detail || initialState == Screen.Archive
                val spec = spring<IntOffset>(dampingRatio = 0.9f, stiffness = 380f)
                when {
                    forward -> (slideInHorizontally(spec) { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally(spec) { -it / 6 } + fadeOut())
                    back -> (slideInHorizontally(spec) { -it / 6 } + fadeIn()) togetherWith (slideOutHorizontally(spec) { it / 3 } + fadeOut())
                    else -> (fadeIn(tween(220)) + scaleIn(initialScale = 0.97f)) togetherWith fadeOut(tween(120))
                }
            },
            label = "screen",
        ) { s ->
            CompositionLocalProvider(LocalEditDebt provides { editing = it }) {
            when (s) {
                Screen.Home -> HomeScreen(states, pad) { stack.add(Screen.Detail(it)) }
                Screen.Timeline -> TimelineScreen(all, pad, onDelete = { vm.deleteDebt(it) })
                Screen.More -> MoreScreen(vm, all.map { it.person.name }, pad) { stack.add(Screen.Archive) }
                Screen.Archive -> ArchiveScreen(all, vm, pad) { stack.removeAt(stack.lastIndex) }
                is Screen.Detail -> PersonScreen(
                    state = all.firstOrNull { it.person.id == s.id },
                    loaded = states != null,
                    vm = vm, pad = pad,
                    onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                    onAdd = { addFor = it },
                )
            }
            }
        }
    }

    addFor?.let { preset ->
        AddDebtSheet(
            persons = all.map { it.person.name },
            preset = preset.ifEmpty { null },
            templatesFor = { n -> all.firstOrNull { it.person.name.equals(n.trim(), true) }?.templates() ?: emptyList() },
            onDismiss = { addFor = null },
            onDueChosen = askNotif,
            onSave = { name, cents, reason, due, monthly, day -> vm.addDebt(name, cents, reason, due, monthly, day); addFor = null },
        )
    }

    editing?.let { d ->
        AddDebtSheet(
            persons = all.map { it.person.name },
            preset = all.byId(d.personId)?.person?.name,
            templatesFor = { emptyList() },
            onDismiss = { editing = null },
            onDueChosen = askNotif,
            edit = d,
            onSave = { name, cents, reason, due, monthly, day -> vm.editDebt(d, name, cents, reason, due, monthly, day); editing = null },
        )
    }
}


fun List<PersonState>.byId(id: Long) = firstOrNull { it.person.id == id }

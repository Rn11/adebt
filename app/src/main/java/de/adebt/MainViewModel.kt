package de.adebt

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.adebt.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class UiEvent(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

private const val MAX_NAME = 80
private const val MAX_REASON = 200

class MainViewModel internal constructor(private val app: Application, private val dao: AdebtDao) : AndroidViewModel(app) {
    /** Used by the default ViewModel factory; tests pass their own [AdebtDao]. */
    constructor(app: Application) : this(app, AppDb.get(app).dao())

    val states: StateFlow<List<PersonState>?> =
        combine(dao.persons(), dao.debts(), dao.payments()) { p, d, pay -> computeStates(p, d, pay) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Declared before init: the coroutines started there use it, possibly before the rest of the constructor ran.
    val autoBackup = MutableStateFlow(AutoBackup.status(app))

    init {
        // Alarms are lost on force-stop; re-register them whenever the app starts.
        viewModelScope.launch(Dispatchers.IO) { runCatching { Reminders.rescheduleAll(app) } }
        // Book monthly repetitions that came due while the app was closed.
        repeats()
        // Weekly automatic backup: catch up if a week has passed, and re-plan the alarm.
        viewModelScope.launch(Dispatchers.IO) { runCatching { AutoBackup.runIfDue(app) }; refreshAutoBackup() }
        // Keep the optional home screen widget in sync with the data.
        viewModelScope.launch(Dispatchers.Default) {
            states.filterNotNull().collect { runCatching { Widgets.push(app, it) } }
        }
    }

    /** Set when the widget's plus button opened the app; the UI then shows the add sheet. */
    val openAdd = MutableStateFlow(false)

    fun setReminderMinutes(m: Int) {
        Prefs.setReminderMinutes(app, m)
        viewModelScope.launch(Dispatchers.IO) { runCatching { Reminders.rescheduleAll(app) } }
    }

    fun refreshWidget(): Unit = launch { states.value?.let { runCatching { Widgets.push(app, it) } } }

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private fun emit(e: UiEvent) { _events.trySend(e) }
    private fun launch(block: suspend () -> Unit) { viewModelScope.launch { block() } }
    private fun now() = System.currentTimeMillis()
    private fun repeats() { viewModelScope.launch(Dispatchers.IO) { runCatching { Repeats.run(app, dao) } } }

    private suspend fun personFor(name: String): Pair<Long, Boolean> {
        val n = cleanText(name, MAX_NAME)
        dao.personByName(n)?.let { return it.id to false }
        return dao.insertPerson(Person(name = n, createdAt = now())) to true
    }

    private suspend fun removeIfEmpty(pid: Long, created: Boolean) {
        if (created && dao.debtCount(pid) == 0) dao.deletePerson(pid)
    }

    /** [day]: the day the money was lent (today or earlier). [monthly]: repeat this entry every month on that day of the month. */
    fun addDebt(name: String, amount: Long, reason: String?, due: Long?, monthly: Boolean = false, day: LocalDate = LocalDate.now()): Unit = launch {
        if (amount !in 1..MAX_CENTS || name.isBlank()) return@launch
        val (pid, created) = personFor(name)
        val now = now()
        val at = onDay(now, day, ZoneId.systemDefault(), now)
        val d = Debt(
            personId = pid, amount = amount, reason = reason?.let { cleanText(it, MAX_REASON) }?.ifBlank { null }, createdAt = at, dueAt = due,
            repeatDay = if (monthly) repeatDayOf(at, ZoneId.systemDefault()) else 0,
        )
        val id = dao.insertDebt(d)
        Reminders.schedule(app, d.copy(id = id))
        if (monthly) repeats()
        emit(UiEvent(L.added(amount.money(), cleanText(name, MAX_NAME)), L.undo) {
            launch { Reminders.cancel(app, id); dao.deleteDebt(id); removeIfEmpty(pid, created); if (monthly) repeats() }
        })
    }

    /** Ends a monthly series: the entry stays, no further copies are booked (with undo). */
    fun stopRepeat(d: Debt): Unit = launch {
        if (d.repeatDay == 0) return@launch
        dao.updateDebt(d.copy(repeatDay = 0))
        repeats()
        emit(UiEvent(L.repeatStopped, L.undo) { launch { dao.updateDebt(d); repeats() } })
    }

    /** One-tap booking from a person's quick-add template. */
    fun quickAdd(s: PersonState, t: Template): Unit = launch {
        val id = dao.insertDebt(Debt(personId = s.person.id, amount = t.amount, reason = t.reason, createdAt = now()))
        emit(UiEvent(L.added(t.amount.money(), s.person.name), L.undo) { launch { dao.deleteDebt(id) } })
    }

    fun bookTag(t: NfcTag.Data): Unit = launch {
        if (t.amount !in 1..MAX_CENTS || t.person.isBlank()) return@launch
        val (pid, created) = personFor(t.person)
        val id = dao.insertDebt(Debt(personId = pid, amount = t.amount, reason = t.reason, createdAt = now(), source = Debt.SOURCE_NFC))
        emit(UiEvent(L.nfcBooked(t.amount.money(), t.person), L.undo) {
            launch { dao.deleteDebt(id); removeIfEmpty(pid, created) }
        })
    }

    fun addPayment(pid: Long, amount: Long): Unit = launch {
        if (amount !in 1..MAX_CENTS) return@launch
        val id = dao.insertPayment(Payment(personId = pid, amount = amount, createdAt = now()))
        emit(UiEvent(L.paymentBooked(amount.money()), L.undo) { launch { dao.deletePayment(id) } })
    }

    fun setSettled(d: Debt, settled: Boolean): Unit = launch {
        val updated = d.copy(manualSettledAt = if (settled) now() else null)
        dao.updateDebt(updated)
        if (settled) {
            Reminders.cancel(app, d.id)
            emit(UiEvent(L.markedDone, L.undo) { setSettled(updated, false) })
        } else Reminders.schedule(app, updated)
    }

    /** Changes person, amount, reason, date or due date of an existing entry (with undo). */
    fun editDebt(
        old: Debt, name: String, amount: Long, reason: String?, due: Long?, monthly: Boolean = old.repeatDay > 0,
        day: LocalDate = old.createdAt.localDate(),
    ): Unit = launch {
        if (amount !in 1..MAX_CENTS || name.isBlank()) return@launch
        val (pid, created) = personFor(name)
        // Only the current entry of a series can be switched off (and on again) here; older
        // entries never start a new series, which would book all months since then at once.
        val repeatDay = if (monthly && old.repeatDay > 0) old.repeatDay else 0
        val at = onDay(old.createdAt, day, ZoneId.systemDefault(), now())
        val updated = editedDebt(old, pid, amount, reason?.let { cleanText(it, MAX_REASON) }, due, repeatDay, at)
        if (updated == old) return@launch
        // A changed series (switched off, or its current entry moved to another day) needs a new schedule.
        val reschedule = updated.repeatDay != old.repeatDay || (old.repeatDay > 0 && updated.createdAt != old.createdAt)
        dao.updateDebt(updated)
        Reminders.cancel(app, old.id)
        Reminders.schedule(app, updated)
        if (reschedule) repeats()
        // Moving the only entry away from a person leaves an empty person behind: remove it.
        val oldPerson = if (pid != old.personId) dao.person(old.personId) else null
        if (oldPerson != null && dao.debtCount(oldPerson.id) == 0 && dao.paymentCount(oldPerson.id) == 0) dao.deletePerson(oldPerson.id)
        emit(UiEvent(L.entryUpdated, L.undo) {
            launch {
                val back = if (oldPerson != null) old.copy(personId = personFor(oldPerson.name).first) else old
                dao.updateDebt(back)
                Reminders.cancel(app, old.id)
                Reminders.schedule(app, back)
                removeIfEmpty(pid, created)
                if (reschedule) repeats()
            }
        })
    }

    fun deleteDebt(d: Debt): Unit = launch {
        dao.deleteDebt(d.id)
        Reminders.cancel(app, d.id)
        if (d.repeatDay > 0) repeats()
        emit(UiEvent(L.entryDeleted, L.undo) { launch { dao.insertDebt(d); Reminders.schedule(app, d); if (d.repeatDay > 0) repeats() } })
    }

    fun deletePerson(s: PersonState): Unit = launch {
        s.debts.forEach { Reminders.cancel(app, it.debt.id) }
        dao.deletePerson(s.person.id)
        repeats()
        emit(UiEvent(L.deleted(s.person.name)))
    }

    fun renamePerson(p: Person, name: String): Unit = launch {
        val n = cleanText(name, MAX_NAME)
        if (n.isEmpty()) return@launch
        val other = dao.personByName(n)
        if (other != null && other.id != p.id) { emit(UiEvent(L.nameTaken(n))); return@launch }
        dao.updatePerson(p.copy(name = n))
    }

    /** 0 = initial, 1..[PERSON_ICONS] = pictogram. */
    fun setIcon(p: Person, icon: Int): Unit = launch {
        if (icon !in 0..PERSON_ICONS) return@launch
        dao.updatePerson(p.copy(icon = icon))
    }

    fun exportBackup(uri: Uri, pw: CharArray): Unit = launch {
        runCatching { Backup.export(app, uri, pw) }
            .also { pw.fill('\u0000') }
            .onSuccess { emit(UiEvent(L.backupSaved)) }
            .onFailure { emit(UiEvent(L.backupFailed(it.message))) }
    }

    private fun refreshAutoBackup() { autoBackup.value = AutoBackup.status(app) }

    /** Turns on the weekly backup into [folder] and writes the first one right away. */
    fun enableAutoBackup(folder: Uri, pw: CharArray): Unit = launch {
        val ok = runCatching { AutoBackup.enable(app, folder, pw) }.also { pw.fill('\u0000') }.isSuccess
        val written = ok && AutoBackup.run(app)
        refreshAutoBackup()
        emit(UiEvent(if (written) L.backupSaved else L.backupFailed(null)))
    }

    fun setAutoBackupFolder(folder: Uri): Unit = launch {
        val written = runCatching { AutoBackup.setFolder(app, folder) }.isSuccess && AutoBackup.run(app)
        refreshAutoBackup()
        emit(UiEvent(if (written) L.backupSaved else L.backupFailed(null)))
    }

    fun disableAutoBackup() {
        AutoBackup.disable(app)
        refreshAutoBackup()
    }

    fun importBackup(uri: Uri, pw: CharArray): Unit = launch {
        runCatching { Backup.import(app, uri, pw) }
            .also { pw.fill('\u0000') }
            .onSuccess { repeats(); emit(UiEvent(L.backupRestored)) }
            .onFailure {
                emit(UiEvent(if (it is Backup.WrongPassword || it is Backup.BadFile) it.message!! else L.restoreFailed))
            }
    }
}

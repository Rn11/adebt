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

data class UiEvent(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()

    val states: StateFlow<List<PersonState>?> =
        combine(dao.persons(), dao.debts(), dao.payments()) { p, d, pay -> computeStates(p, d, pay) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private fun emit(e: UiEvent) { _events.trySend(e) }
    private fun launch(block: suspend () -> Unit) { viewModelScope.launch { block() } }
    private fun now() = System.currentTimeMillis()

    private suspend fun personFor(name: String): Pair<Long, Boolean> {
        val n = name.trim()
        dao.personByName(n)?.let { return it.id to false }
        return dao.insertPerson(Person(name = n, createdAt = now())) to true
    }

    private suspend fun removeIfEmpty(pid: Long, created: Boolean) {
        if (created && dao.debtCount(pid) == 0) dao.deletePerson(pid)
    }

    fun addDebt(name: String, amount: Long, reason: String?, due: Long?): Unit = launch {
        val (pid, created) = personFor(name)
        val d = Debt(personId = pid, amount = amount, reason = reason?.trim()?.ifBlank { null }, createdAt = now(), dueAt = due)
        val id = dao.insertDebt(d)
        Reminders.schedule(app, d.copy(id = id))
        emit(UiEvent("${amount.eur()} für ${name.trim()} erfasst", "Rückgängig") {
            launch { Reminders.cancel(app, id); dao.deleteDebt(id); removeIfEmpty(pid, created) }
        })
    }

    fun bookTag(t: NfcTag.Data): Unit = launch {
        val (pid, created) = personFor(t.person)
        val id = dao.insertDebt(Debt(personId = pid, amount = t.amount, reason = t.reason, createdAt = now()))
        emit(UiEvent("NFC: ${t.amount.eur()} für ${t.person} gebucht", "Rückgängig") {
            launch { dao.deleteDebt(id); removeIfEmpty(pid, created) }
        })
    }

    fun addPayment(pid: Long, amount: Long): Unit = launch {
        val id = dao.insertPayment(Payment(personId = pid, amount = amount, createdAt = now()))
        emit(UiEvent("Zahlung über ${amount.eur()} verrechnet", "Rückgängig") { launch { dao.deletePayment(id) } })
    }

    fun setSettled(d: Debt, settled: Boolean): Unit = launch {
        val updated = d.copy(manualSettledAt = if (settled) now() else null)
        dao.updateDebt(updated)
        if (settled) {
            Reminders.cancel(app, d.id)
            emit(UiEvent("Als erledigt markiert", "Rückgängig") { setSettled(updated, false) })
        } else Reminders.schedule(app, updated)
    }

    fun deleteDebt(d: Debt): Unit = launch {
        dao.deleteDebt(d.id)
        Reminders.cancel(app, d.id)
        emit(UiEvent("Eintrag gelöscht", "Rückgängig") { launch { dao.insertDebt(d); Reminders.schedule(app, d) } })
    }

    fun deletePerson(s: PersonState): Unit = launch {
        s.debts.forEach { Reminders.cancel(app, it.debt.id) }
        dao.deletePerson(s.person.id)
        emit(UiEvent("${s.person.name} gelöscht"))
    }

    fun renamePerson(p: Person, name: String): Unit = launch { dao.updatePerson(p.copy(name = name.trim())) }

    fun exportBackup(uri: Uri, pw: CharArray): Unit = launch {
        runCatching { Backup.export(app, uri, pw) }
            .onSuccess { emit(UiEvent("Sicherung gespeichert")) }
            .onFailure { emit(UiEvent("Sicherung fehlgeschlagen: ${it.message}")) }
    }

    fun importBackup(uri: Uri, pw: CharArray): Unit = launch {
        runCatching { Backup.import(app, uri, pw) }
            .onSuccess { emit(UiEvent("Sicherung wiederhergestellt")) }
            .onFailure {
                emit(UiEvent(if (it is Backup.WrongPassword || it is Backup.BadFile) it.message!! else "Wiederherstellen fehlgeschlagen"))
            }
    }
}

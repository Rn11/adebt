package de.adebt.data

data class DebtState(val debt: Debt, val paid: Long, val settledAt: Long?) {
    val settled: Boolean get() = settledAt != null
    val open: Long get() = if (settled) 0 else debt.amount - paid
    val manual: Boolean get() = debt.manualSettledAt != null
}

data class PersonState(
    val person: Person,
    val debts: List<DebtState>,
    val payments: List<Payment>,
    val credit: Long,
) {
    val active = debts.filter { !it.settled }
    val settledDebts = debts.filter { it.settled }.sortedByDescending { it.settledAt }
    val open = active.sumOf { it.open }
    val activeTotal = active.sumOf { it.debt.amount }
    val progress: Float = if (activeTotal == 0L) 1f else (activeTotal - open).toFloat() / activeTotal
    val nextDue: Long? = active.mapNotNull { it.debt.dueAt }.minOrNull()
}

/**
 * Berechnet den Zustand aller Schulden. Zahlungen und manuelles Abhaken werden in
 * zeitlicher Reihenfolge abgespielt; Zahlungen füllen die ältesten offenen Posten zuerst (FIFO).
 */
fun computeStates(persons: List<Person>, debts: List<Debt>, payments: List<Payment>): List<PersonState> {
    val dBy = debts.groupBy { it.personId }
    val pBy = payments.groupBy { it.personId }
    return persons.map { p ->
        val ds = (dBy[p.id] ?: emptyList()).sortedWith(compareBy({ it.createdAt }, { it.id }))
        val ps = (pBy[p.id] ?: emptyList()).sortedWith(compareBy({ it.createdAt }, { it.id }))
        val paid = LongArray(ds.size)
        val settledAt = arrayOfNulls<Long>(ds.size)
        // Ereignisse: (Zeit, Zahlung oder Index einer manuell erledigten Schuld)
        val events = ps.map { it.createdAt to (it as Any) } +
            ds.mapIndexedNotNull { i, d -> d.manualSettledAt?.let { it to (i as Any) } }
        var credit = 0L
        for ((time, e) in events.sortedBy { it.first }) {
            if (e is Int) { settledAt[e] = time; continue }
            var rest = (e as Payment).amount + credit
            credit = 0
            for (i in ds.indices) {
                if (rest == 0L) break
                if (settledAt[i] != null) continue
                val take = minOf(rest, ds[i].amount - paid[i])
                paid[i] += take; rest -= take
                if (paid[i] == ds[i].amount) settledAt[i] = maxOf(time, ds[i].createdAt)
            }
            credit = rest
        }
        // Guthaben aus früheren Zahlungen auf später entstandene Posten anrechnen
        if (credit > 0) for (i in ds.indices) {
            if (credit == 0L) break
            if (settledAt[i] != null) continue
            val take = minOf(credit, ds[i].amount - paid[i])
            paid[i] += take; credit -= take
            if (paid[i] == ds[i].amount) settledAt[i] = ds[i].createdAt
        }
        PersonState(p, ds.mapIndexed { i, d -> DebtState(d, paid[i], settledAt[i]) }, ps, credit)
    }
}

sealed class TimelineEvent(val time: Long, val person: Person) {
    class Created(val d: DebtState, person: Person) : TimelineEvent(d.debt.createdAt, person)
    class Paid(val p: Payment, person: Person) : TimelineEvent(p.createdAt, person)
    class Settled(val d: DebtState, person: Person) : TimelineEvent(d.debt.manualSettledAt ?: 0, person)
}

fun timelineOf(states: List<PersonState>): List<TimelineEvent> = states.flatMap { s ->
    s.debts.map { TimelineEvent.Created(it, s.person) } +
        s.payments.map { TimelineEvent.Paid(it, s.person) } +
        s.debts.filter { it.manual }.map { TimelineEvent.Settled(it, s.person) }
}.sortedByDescending { it.time }

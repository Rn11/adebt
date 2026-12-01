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
 * Computes the state of all debts. Payments and manual check-offs are replayed in
 * chronological order; payments fill the oldest open items first (FIFO).
 */
fun computeStates(persons: List<Person>, debts: List<Debt>, payments: List<Payment>): List<PersonState> {
    val dBy = debts.groupBy { it.personId }
    val pBy = payments.groupBy { it.personId }
    return persons.map { p ->
        val ds = (dBy[p.id] ?: emptyList()).sortedWith(compareBy({ it.createdAt }, { it.id }))
        val ps = (pBy[p.id] ?: emptyList()).sortedWith(compareBy({ it.createdAt }, { it.id }))
        val paid = LongArray(ds.size)
        val settledAt = arrayOfNulls<Long>(ds.size)
        // Events: (time, payment or index of a manually settled debt)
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
        // Apply credit from earlier payments to debts created later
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

/** A one-tap booking: amount plus optional reason, derived from a person's history. */
data class Template(val amount: Long, val reason: String?)

/** The person's most frequent (then most recent) amount/reason combinations. */
fun PersonState.templates(max: Int = 4): List<Template> =
    debts.sortedByDescending { it.debt.createdAt }.take(40)
        .groupBy { Template(it.debt.amount, it.debt.reason) }
        .entries
        .sortedWith(compareByDescending<Map.Entry<Template, List<DebtState>>> { it.value.size }.thenByDescending { it.value.first().debt.createdAt })
        .take(max)
        .map { it.key }

/**
 * Applies an edit to an existing debt: person, amount, reason and due date change;
 * id, creation time, source and a manual check-off stay. A blank reason becomes null.
 */
fun editedDebt(old: Debt, personId: Long, amount: Long, reason: String?, dueAt: Long?): Debt =
    old.copy(personId = personId, amount = amount, reason = reason?.trim()?.ifBlank { null }, dueAt = dueAt)

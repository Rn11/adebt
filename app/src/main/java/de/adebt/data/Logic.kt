package de.adebt.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
 * Applies an edit to an existing debt: person, amount, reason, due date and repetition change;
 * id, creation time, source and a manual check-off stay. A blank reason becomes null.
 */
fun editedDebt(
    old: Debt, personId: Long, amount: Long, reason: String?, dueAt: Long?,
    repeatDay: Int = old.repeatDay, createdAt: Long = old.createdAt,
): Debt = old.copy(personId = personId, amount = amount, reason = reason?.trim()?.ifBlank { null }, dueAt = dueAt, repeatDay = repeatDay, createdAt = createdAt)

/**
 * The entry time for an entry dated [day]: [base] itself when it already falls on that day (in [zone]),
 * otherwise the same local time of day on [day]. Never later than [now], so entries cannot lie in the future.
 */
fun onDay(base: Long, day: LocalDate, zone: ZoneId, now: Long): Long {
    val at = Instant.ofEpochMilli(base).atZone(zone)
    val t = if (at.toLocalDate() == day) base else at.with(day).toInstant().toEpochMilli()
    return minOf(t, now)
}

/** Most monthly copies booked at once for one series (about three years after a long pause). */
const val MAX_REPEAT_CATCH_UP = 36

/**
 * The moment of the next monthly copy after [from]: one month later, same local time of day,
 * on [day] of that month or its last day when the month is shorter (31 → 30 Apr → 28 Feb → 31 Mar).
 */
fun nextMonthly(from: Long, day: Int, zone: ZoneId): Long {
    val next = Instant.ofEpochMilli(from).atZone(zone).plusMonths(1)
    return next.withDayOfMonth(minOf(day.coerceIn(1, 31), next.toLocalDate().lengthOfMonth())).toInstant().toEpochMilli()
}

/** The day of the month (in [zone]) on which an entry created at [createdAt] repeats. */
fun repeatDayOf(createdAt: Long, zone: ZoneId): Int = Instant.ofEpochMilli(createdAt).atZone(zone).dayOfMonth

/**
 * Monthly repetitions that are due at [now]: for every series entry (repeatDay 1..31), the copies
 * for each month that has begun since it was created. A copy has the same person, amount and
 * reason, is open, and moves a due date by the same number of months. Only the newest copy
 * carries the series on; the old entry is returned so the caller can clear its repeatDay.
 */
fun dueRepeats(debts: List<Debt>, now: Long, zone: ZoneId): List<Pair<Debt, List<Debt>>> =
    debts.filter { it.repeatDay in 1..31 }.mapNotNull { d ->
        val copies = ArrayList<Debt>()
        var t = nextMonthly(d.createdAt, d.repeatDay, zone)
        while (t <= now && copies.size < MAX_REPEAT_CATCH_UP) {
            val months = copies.size + 1L
            copies += d.copy(
                id = 0, createdAt = t, manualSettledAt = null, source = Debt.SOURCE_MANUAL, repeatDay = 0,
                dueAt = d.dueAt?.let { LocalDate.ofEpochDay(Math.floorDiv(it, DAY_MS)).plusMonths(months).toEpochDay() * DAY_MS },
            )
            t = nextMonthly(t, d.repeatDay, zone)
        }
        if (copies.isEmpty()) null
        else d to copies.mapIndexed { i, c -> if (i == copies.lastIndex) c.copy(repeatDay = d.repeatDay) else c }
    }

private const val DAY_MS = 86_400_000L

/** The open series of a person: entries that will be copied again next month. */
val PersonState.series: List<Debt> get() = debts.map { it.debt }.filter { it.repeatDay > 0 }.sortedBy { it.createdAt }

/** What the shareable overview image shows for one person. */
data class Overview(
    val person: Person,
    val open: Long,
    /** Open items, oldest first. */
    val items: List<DebtState>,
    val moreItems: Int,
    /** Payments since the oldest open item, newest first. */
    val payments: List<Payment>,
    val morePayments: Int,
)

/**
 * Open items and the payments that explain the open total. Older payments only settled items
 * that are already done, so they are left out. Long lists are cut and counted.
 */
fun PersonState.overview(maxItems: Int = 20, maxPayments: Int = 10): Overview {
    val items = active.sortedWith(compareBy({ it.debt.createdAt }, { it.debt.id }))
    val since = items.firstOrNull()?.debt?.createdAt
    val pays = if (since == null) emptyList() else payments.filter { it.createdAt >= since }.sortedByDescending { it.createdAt }
    return Overview(
        person, open,
        items.take(maxItems), (items.size - maxItems).coerceAtLeast(0),
        pays.take(maxPayments), (pays.size - maxPayments).coerceAtLeast(0),
    )
}

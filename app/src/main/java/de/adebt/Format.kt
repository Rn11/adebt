package de.adebt

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eurFmt get() = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply { currency = java.util.Currency.getInstance("EUR") }
private val dateFmt get() = DateTimeFormatter.ofPattern(L.datePattern, Locale.getDefault())
private val shortFmt get() = DateTimeFormatter.ofPattern(L.shortDatePattern, Locale.getDefault())
private val monthFmt get() = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())
const val DAY = 86_400_000L

fun Long.eur(): String = eurFmt.format(this / 100.0)

/** "12,50", "12.5", "12 €" → Cent */
fun parseCents(input: String): Long? {
    var t = input.trim().replace("€", "").replace(" ", "")
    if (t.isEmpty()) return null
    t = when {
        t.contains(',') -> t.replace(".", "").replace(',', '.')
        THOUSANDS.matches(t) -> t.replace(".", "") // "1.000" means one thousand, not 1.00
        else -> t
    }
    return runCatching { BigDecimal(t).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }
        .getOrNull()?.takeIf { it in 1..MAX_CENTS }
}

private val THOUSANDS = Regex("""^\d{1,3}(\.\d{3})+$""")

/** Upper bound for a single amount (10 million EUR); keeps sums far away from overflow. */
const val MAX_CENTS = 1_000_000_000L

fun centsToInput(c: Long): String = if (c % 100 == 0L) "${c / 100}" else "%d,%02d".format(c / 100, c % 100)

fun Long.localDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun LocalDate.label(): String {
    val today = LocalDate.now()
    return when (this) {
        today -> L.today
        today.minusDays(1) -> L.yesterday
        today.plusDays(1) -> L.tomorrow
        else -> if (year == today.year) format(shortFmt) else format(dateFmt)
    }
}

fun Long.dateLabel(): String = localDate().label()
fun Long.monthLabel(): String = localDate().format(monthFmt)

/** Due date is stored as UTC midnight (as returned by the DatePicker). */
fun dueDate(due: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(due, DAY))
fun isOverdue(due: Long) = dueDate(due).isBefore(LocalDate.now())
fun dueLabel(due: Long): String = if (isOverdue(due)) L.overdueSince(dueDate(due).label()) else L.dueOn(dueDate(due).label())

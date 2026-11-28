package de.adebt

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val eurFmt = NumberFormat.getCurrencyInstance(Locale.GERMANY)
private val dateFmt = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN)
private val shortFmt = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
private val monthFmt = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.GERMAN)
const val DAY = 86_400_000L

fun Long.eur(): String = eurFmt.format(this / 100.0)

/** "12,50", "12.5", "12 €" → Cent */
fun parseCents(input: String): Long? {
    var t = input.trim().replace("€", "").replace(" ", "")
    if (t.isEmpty()) return null
    t = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
    return runCatching { BigDecimal(t).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }
        .getOrNull()?.takeIf { it > 0 }
}

fun centsToInput(c: Long): String = if (c % 100 == 0L) "${c / 100}" else "%d,%02d".format(c / 100, c % 100)

fun Long.localDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

fun LocalDate.label(): String {
    val today = LocalDate.now()
    return when (this) {
        today -> "Heute"
        today.minusDays(1) -> "Gestern"
        today.plusDays(1) -> "Morgen"
        else -> if (year == today.year) format(shortFmt) else format(dateFmt)
    }
}

fun Long.dateLabel(): String = localDate().label()
fun Long.monthLabel(): String = localDate().format(monthFmt)

/** Fälligkeitsdatum ist als UTC-Mitternacht gespeichert (wie vom DatePicker geliefert). */
fun dueDate(due: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(due, DAY))
fun isOverdue(due: Long) = dueDate(due).isBefore(LocalDate.now())
fun dueLabel(due: Long): String = if (isOverdue(due)) "überfällig seit ${dueDate(due).label()}" else "fällig ${dueDate(due).label()}"

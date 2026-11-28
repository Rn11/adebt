package de.adebt

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

private fun moneyFmt() = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply { currency = Money.currency }
private val dateFmt get() = DateTimeFormatter.ofPattern(L.datePattern, appLocale())
private val shortFmt get() = DateTimeFormatter.ofPattern(L.shortDatePattern, appLocale())
private val monthFmt get() = DateTimeFormatter.ofPattern("LLLL yyyy", appLocale())
const val DAY = 86_400_000L

/** One currency for the whole app. Amounts are stored without a currency, so changing it only changes the display. */
object Money {
    /** ISO code chosen in the settings, or null to follow the phone's region. Compose state, so the UI updates at once. */
    var code by mutableStateOf<String?>(null)
        private set

    /** Common choices offered in the settings; the region's own currency is always added. */
    val choices = listOf("EUR", "USD", "GBP", "CHF", "PLN", "CZK", "SEK", "NOK", "DKK", "HUF", "RON", "TRY", "CAD", "AUD", "JPY")

    val currency: Currency get() = code?.let { runCatching { Currency.getInstance(it) }.getOrNull() } ?: regionCurrency()

    fun regionCurrency(): Currency =
        runCatching { Currency.getInstance(Locale.getDefault()) }.getOrNull()?.takeIf { it.currencyCode != "XXX" }
            ?: Currency.getInstance("EUR")

    val symbol: String get() = currency.getSymbol(Locale.getDefault())

    fun load(c: Context) { code = Prefs.currency(c) }
    fun set(c: Context, newCode: String?) { Prefs.setCurrency(c, newCode); code = newCode }
}

fun Long.money(): String = moneyFmt().format(this / 100.0)

/** Whole amounts without decimals, for preset buttons ("20 €", "$20"). */
fun Long.moneyWhole(): String = moneyFmt().apply { maximumFractionDigits = 0; minimumFractionDigits = 0 }.format(this / 100.0)

/** "12,50", "12.5", "12 €" → Cent */
fun parseCents(input: String): Long? {
    var t = input.filter { it.isDigit() || it == ',' || it == '.' || it == '-' }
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

/** Upper bound for a single amount (10 million in the app currency); keeps sums far away from overflow. */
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

/** "09:00" or "9:00 AM", following the phone's 12/24 h style via the locale. */
fun timeLabel(minutes: Int): String =
    java.time.LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(appLocale()))

fun Long.dateLabel(): String = localDate().label()
fun Long.monthLabel(): String = localDate().format(monthFmt)

/** Due date is stored as UTC midnight (as returned by the DatePicker). */
fun dueDate(due: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(due, DAY))
fun isOverdue(due: Long) = dueDate(due).isBefore(LocalDate.now())
fun dueLabel(due: Long): String = if (isOverdue(due)) L.overdueSince(dueDate(due).label()) else L.dueOn(dueDate(due).label())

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
import java.text.DecimalFormat
import java.util.Currency
import java.util.Locale

private fun moneyFmt() = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
    currency = Money.currency
    // Use our own symbol ("zł", "₽", "CA$") instead of the locale's fallback ISO code ("PLN").
    (this as? DecimalFormat)?.let { it.decimalFormatSymbols = it.decimalFormatSymbols.apply { currencySymbol = Money.symbol } }
}
private val dateFmt get() = DateTimeFormatter.ofPattern(L.datePattern, appLocale())
private val shortFmt get() = DateTimeFormatter.ofPattern(L.shortDatePattern, appLocale())
// "November 2026", "2026年11月", "ноябрь 2026 г." – order and words as usual in each language
private val monthFmt get() = appLocale().let { DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(it, "yMMMM"), it) }

/** Keeps a name or reason in its own writing direction inside a sentence (e.g. Latin names in Arabic text). */
fun String.isolated(): String = "\u2068$this\u2069"

/** Keeps a signed amount ("+12,80 €") together, so the sign stays in front in right-to-left languages. */
fun String.ltr(): String = "\u2066$this\u2069"
const val DAY = 86_400_000L

/** One currency for the whole app. Amounts are stored without a currency, so changing it only changes the display. */
object Money {
    /** ISO code chosen in the settings, or null to follow the phone's region. Compose state, so the UI updates at once. */
    var code by mutableStateOf<String?>(null)
        private set

    /**
     * Choices offered in the settings, most widely used first (roughly by global
     * trading volume and economy size), each with the symbol people use locally.
     * Where a currency has no symbol of its own, the usual local abbreviation is used.
     */
    val symbols: Map<String, String> = linkedMapOf(
        "USD" to "$", "EUR" to "€", "JPY" to "¥", "GBP" to "£", "CNY" to "CN¥",
        "CHF" to "CHF", "CAD" to "CA$", "AUD" to "A$", "INR" to "₹", "RUB" to "₽",
        "KRW" to "₩", "BRL" to "R$", "MXN" to "MX$", "TRY" to "₺", "HKD" to "HK$",
        "SGD" to "S$", "SEK" to "kr", "NOK" to "kr", "DKK" to "kr", "PLN" to "zł",
        "NZD" to "NZ$", "ZAR" to "R", "CZK" to "Kč", "HUF" to "Ft", "RON" to "lei",
        "ILS" to "₪", "AED" to "AED", "SAR" to "SAR", "THB" to "฿", "IDR" to "Rp",
        "MYR" to "RM", "PHP" to "₱", "TWD" to "NT$", "VND" to "₫", "UAH" to "₴",
        "EGP" to "E£", "NGN" to "₦", "PKR" to "Rs", "BDT" to "৳", "ARS" to "AR$",
        "CLP" to "CL$", "COP" to "COL$", "PEN" to "S/", "KZT" to "₸", "QAR" to "QR",
        "KWD" to "KD", "MAD" to "DH", "KES" to "KSh", "RSD" to "din.", "ISK" to "kr",
        "GEL" to "₾",
    )
    val choices: List<String> get() = symbols.keys.toList()

    fun symbolOf(c: Currency): String {
        val s = symbols[c.currencyCode] ?: return c.getSymbol(Locale.getDefault())
        // At home people write just "¥" or "$" (China, Canada, Australia …); the prefix only matters abroad.
        val home = runCatching { Currency.getInstance(Locale.getDefault()) }.getOrNull()
        return if (home == c && (s.endsWith("$") || s.endsWith("¥"))) s.takeLast(1) else s
    }

    val currency: Currency get() = code?.let { runCatching { Currency.getInstance(it) }.getOrNull() } ?: regionCurrency()

    fun regionCurrency(): Currency =
        runCatching { Currency.getInstance(Locale.getDefault()) }.getOrNull()?.takeIf { it.currencyCode != "XXX" }
            ?: Currency.getInstance("EUR")

    val symbol: String get() = symbolOf(currency)

    fun load(c: Context) { code = Prefs.currency(c) }
    fun set(c: Context, newCode: String?) { Prefs.setCurrency(c, newCode); code = newCode }
}

fun Long.money(): String = moneyFmt().format(this / 100.0)

/** Whole amounts without decimals, for preset buttons ("20 €", "$20"). */
fun Long.moneyWhole(): String = moneyFmt().apply { maximumFractionDigits = 0; minimumFractionDigits = 0 }.format(this / 100.0)

/** "12,50", "12.5", "12 €", "١٢٫٥٠" → Cent */
fun parseCents(input: String): Long? {
    var t = input.mapNotNull { c ->
        when {
            c.isDigit() -> '0' + Character.digit(c, 10) // Arabic-Indic, Bengali, Devanagari … digits
            c == '\u066B' -> ',' // Arabic decimal separator
            c == ',' || c == '.' || c == '-' -> c
            else -> null // also drops the Arabic thousands separator U+066C
        }
    }.joinToString("")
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

fun centsToInput(c: Long): String = if (c % 100 == 0L) "${c / 100}" else String.format(Locale.ROOT, "%d,%02d", c / 100, c % 100)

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

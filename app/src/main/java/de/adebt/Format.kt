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
    // Symbols of several characters are kept in their own order in right-to-left text ("E£", not "£E").
    val sym = Money.symbol.let { if (it.length > 1) "\u2066$it\u2069" else it }
    (this as? DecimalFormat)?.let { it.decimalFormatSymbols = it.decimalFormatSymbols.apply { currencySymbol = sym } }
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
        // Both separators: the last one is the decimal point ("1.000,50" and "1,000.50").
        t.contains(',') && t.contains('.') ->
            if (t.lastIndexOf(',') > t.lastIndexOf('.')) t.replace(".", "").replace(',', '.') else t.replace(",", "")
        t.contains(',') -> t.replace(',', '.')
        THOUSANDS.matches(t) -> t.replace(".", "") // "1.000" means one thousand, not 1.00
        else -> t
    }
    return runCatching { BigDecimal(t).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact() }
        .getOrNull()?.takeIf { it in 1..MAX_CENTS }
}

/** What the amount fields accept while typing: digits of any script and decimal separators (also Arabic "٫"). */
fun amountInput(s: String): String = s.filter { it.isDigit() || it == ',' || it == '.' || it == '\u066B' || it == '\u066C' }.take(MAX_AMOUNT_INPUT)

private const val MAX_AMOUNT_INPUT = 20

/**
 * Cleans a name or reason before it is stored: line breaks and other control characters become
 * spaces, bidi overrides (which could make a name from an NFC tag display reversed) are removed,
 * and the text is cut to [max] characters without splitting an emoji or other surrogate pair.
 * Unpaired surrogates are dropped.
 */
fun cleanText(s: String, max: Int): String {
    val sb = StringBuilder(s.length)
    for ((i, c) in s.withIndex()) when {
        c in '\u202A'..'\u202E' || c in '\u2066'..'\u2069' -> {}
        // Half of an emoji without its other half (possible via "\ud83d" in a tag's JSON)
        Character.isHighSurrogate(c) && !(i + 1 < s.length && Character.isLowSurrogate(s[i + 1])) -> {}
        Character.isLowSurrogate(c) && !(i > 0 && Character.isHighSurrogate(s[i - 1])) -> {}
        Character.isISOControl(c) || c == '\u2028' || c == '\u2029' -> sb.append(' ')
        else -> sb.append(c)
    }
    val t = sb.toString().trim()
    if (t.length <= max) return t
    val end = if (Character.isHighSurrogate(t[max - 1])) max - 1 else max
    return t.substring(0, end).trimEnd()
}

private val THOUSANDS = Regex("""^[1-9]\d{0,2}(\.\d{3})+$""")

/** Upper bound for a single amount (10 million in the app currency); keeps sums far away from overflow. */
const val MAX_CENTS = 1_000_000_000L

fun centsToInput(c: Long): String = if (c % 100 == 0L) "${c / 100}" else String.format(Locale.ROOT, "%d,%02d", c / 100, c % 100)

/**
 * Whole percent of [part] in [total], for labels. Never shows 0 % or 100 % for a share that is
 * neither nothing nor everything ("100 % paid back" while something is still open would mislead).
 */
fun percentOf(part: Long, total: Long): Int {
    if (total <= 0 || part <= 0) return 0
    if (part >= total) return 100
    return Math.round(part * 100.0 / total).toInt().coerceIn(1, 99)
}

/** A count in the digits of the app language ("4", "٤", "৪"). */
fun Int.num(): String = NumberFormat.getIntegerInstance(appLocale()).format(this)

/** "76 %", "76%", "٧٦٪", "৭৬%": percent sign and digits as usual in the app language. */
fun Int.percent(): String = NumberFormat.getPercentInstance(appLocale()).format(this / 100.0)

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

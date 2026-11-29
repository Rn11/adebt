package de.adebt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Currency

class CurrencyTest {
    @Test fun everyChoiceIsAValidCurrencyWithASymbol() {
        assertTrue(Money.choices.size >= 40)
        Money.choices.forEach { code ->
            val c = Currency.getInstance(code)
            assertTrue(code, Money.symbolOf(c).isNotBlank())
        }
    }

    @Test fun majorCurrenciesComeFirst() {
        assertEquals(listOf("USD", "EUR", "JPY", "GBP", "CNY"), Money.choices.take(5))
        assertTrue(Money.choices.indexOf("RUB") < Money.choices.indexOf("PLN"))
    }

    @Test fun dropsCountryPrefixAtHome() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("zh-CN"))
            assertEquals("¥", Money.symbolOf(Currency.getInstance("CNY")))
            assertEquals("CA$", Money.symbolOf(Currency.getInstance("CAD")))
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("en-CA"))
            assertEquals("$", Money.symbolOf(Currency.getInstance("CAD")))
            assertEquals("CN¥", Money.symbolOf(Currency.getInstance("CNY")))
        } finally { java.util.Locale.setDefault(old) }
    }

    @Test fun usesLocalSymbols() {
        assertEquals("zł", Money.symbolOf(Currency.getInstance("PLN")))
        assertEquals("₽", Money.symbolOf(Currency.getInstance("RUB")))
        assertEquals("Kč", Money.symbolOf(Currency.getInstance("CZK")))
    }
}

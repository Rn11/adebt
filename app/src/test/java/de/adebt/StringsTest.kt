package de.adebt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StringsTest {
    @Test fun everyListedLanguageHasItsOwnTexts() {
        val objects = Languages.map { stringsFor(it.first) }
        assertEquals(Languages.size, objects.toSet().size)
    }

    @Test fun indonesianLegacyCodeAndFallback() {
        assertSame(Id, stringsFor("in"))
        assertSame(Id, stringsFor("id"))
        assertSame(En, stringsFor("sw"))
    }

    @Test fun pluralFunctionsProduceText() {
        for ((code, _) in Languages) {
            val s = stringsFor(code)
            for (n in listOf(0, 1, 2, 3, 5, 11, 21, 22, 25, 101)) {
                assertTrue(code, s.openItems(n).isNotBlank())
                assertTrue(code, s.atPersons(n).isNotBlank())
                assertTrue(code, s.entriesInRange(n).isNotBlank())
            }
            assertTrue(code, s.remindText("A", "1 €", listOf(s.noReason to "1 €")).isNotBlank())
        }
    }

    @Test fun datePatternsAreValid() {
        for ((code, _) in Languages) {
            val s = stringsFor(code)
            java.time.format.DateTimeFormatter.ofPattern(s.datePattern)
            java.time.format.DateTimeFormatter.ofPattern(s.shortDatePattern)
        }
    }

    @Test fun russianPlurals() {
        assertEquals("1 открытая позиция", Ru.openItems(1))
        assertEquals("3 открытые позиции", Ru.openItems(3))
        assertEquals("11 открытых позиций", Ru.openItems(11))
        assertEquals("21 открытая позиция", Ru.openItems(21))
    }
}

package de.adebt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatTest {
    @Test fun parsesCommonInputs() {
        assertEquals(1250L, parseCents("12,50"))
        assertEquals(1250L, parseCents("12.5"))
        assertEquals(1200L, parseCents("12 €"))
        assertEquals(100_000L, parseCents("1.000"))
        assertEquals(100_050L, parseCents("1.000,50"))
        assertEquals(MAX_CENTS, parseCents("10000000"))
    }

    @Test fun rejectsInvalidOrOutOfRangeInputs() {
        listOf("", "abc", "0", "0,00", "-5", "1,2,3", "1.2.3.4,5,6", "10000000,01", "9".repeat(400), "--", ",", ".").forEach {
            assertNull(it, parseCents(it))
        }
    }
}

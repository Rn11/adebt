package de.adebt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NfcPayloadTest {
    @Test fun readsAValidTag() {
        assertEquals(NfcTag.Data("Anna", 250, "Coffee"), NfcTag.parsePayload("""{"p":" Anna ","a":250,"r":"Coffee"}"""))
        assertEquals(NfcTag.Data("Anna", 250, null), NfcTag.parsePayload("""{"p":"Anna","a":250}"""))
        assertEquals(NfcTag.Data("Anna", 250, null), NfcTag.parsePayload("""{"p":"Anna","a":250,"r":null}"""))
        assertEquals(NfcTag.Data("Anna", 250, null), NfcTag.parsePayload("""{"p":"Anna","a":250,"r":"  "}"""))
    }

    @Test fun rejectsHostileTags() {
        listOf(
            "", "not json", "[]", """{"a":250}""", """{"p":"Anna"}""", """{"p":"  ","a":250}""",
            """{"p":"Anna","a":0}""", """{"p":"Anna","a":-250}""", """{"p":"Anna","a":${MAX_CENTS + 1}}""",
            """{"p":"Anna","a":1e30}""", """{"p":"Anna","a":"lots"}""",
        ).forEach { assertNull(it, NfcTag.parsePayload(it)) }
    }

    @Test fun cutsOverlongTexts() {
        val d = NfcTag.parsePayload("""{"p":"${"x".repeat(5000)}","a":1,"r":"${"y".repeat(5000)}"}""")!!
        assertEquals(80, d.person.length)
        assertEquals(200, d.reason!!.length)
    }
}

package ru.gigapisar.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class TinyAsrTextTest {
    @Test
    fun dropsTrailingEllipsis() {
        assertEquals("привет", clean("привет..."))
        assertEquals("привет", clean("привет…"))
        assertEquals("привет мир", clean("  привет   мир  "))
    }

    private fun clean(text: String): String =
        text
            .trim()
            .trimEnd('.', '…', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
            .removeSuffix("...")
            .trim()
}

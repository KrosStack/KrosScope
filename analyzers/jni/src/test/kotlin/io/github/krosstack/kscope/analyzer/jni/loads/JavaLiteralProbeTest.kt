package io.github.krosstack.kscope.analyzer.jni.loads

import kotlin.test.Test
import kotlin.test.assertEquals

class JavaLiteralProbeTest {
    @Test
    fun `java octal escapes name the library evaluated at runtime`() {
        val text = "System.loadLibrary(\"\\146oo\"); System.loadLibrary(\"\\3777\"); System.loadLibrary(\"\\477\");"
        assertEquals(listOf("foo", "\u00ff7", "'7"), libraries(text))
    }

    @Test
    fun `java text blocks remove the opening line and incidental indentation`() {
        val text = "System.loadLibrary(\"\"\"\n    foo\"\"\");"
        assertEquals(listOf("foo"), libraries(text))
    }

    @Test
    fun `text block indentation is stripped before escape processing`() {
        val text = "System.loadLibrary(\"\"\"\r\n    check\\\r\n    sum\\s\"\"\");"
        assertEquals(listOf("checksum "), libraries(text))
    }

    @Test
    fun `java text blocks strip non ASCII trailing whitespace`() {
        val text = "System.loadLibrary(\"\"\"\n    foo\u2003\"\"\");"
        assertEquals(listOf("foo"), libraries(text))
    }

    @Test
    fun `java text blocks strip a non ASCII space inside indentation`() {
        val text = "System.loadLibrary(\"\"\"\n \u2003  foo\"\"\");"
        assertEquals(listOf("foo"), libraries(text))
    }

    private fun libraries(text: String): List<String> = LoadCallScanner(text, JvmDialect.JAVA).scan().map { it.library }
}

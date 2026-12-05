package io.github.krosstack.kscope.analyzer.jni.loads

import kotlin.test.Test
import kotlin.test.assertEquals

class LoadCallEscapesTest {
    private fun libraries(text: String) = LoadCallScanner(text, JvmDialect.KOTLIN).scan().map { it.library }

    @Test
    fun `a unicode escape is decoded to the library name`() {
        assertEquals(listOf("foo"), libraries("System.loadLibrary(\"\\u0066oo\")"))
    }

    @Test
    fun `an escaped dollar sign is a constant and not a template`() {
        assertEquals(listOf("\$abc"), libraries("System.loadLibrary(\"\\\$abc\")"))
    }

    @Test
    fun `a real template is still skipped after an escaped backslash`() {
        assertEquals(emptyList(), libraries("System.loadLibrary(\"\\\\\$abc\")"))
    }
}

package io.github.krosstack.kscope.analyzer.jni.loads

import kotlin.test.Test
import kotlin.test.assertEquals

class RawTemplateProbeTest {
    @Test
    fun `unicode identifiers make raw library names computed arguments`() {
        val name = "\u0438\u043c\u044f"
        val text = "val $name = \"suffix\"; System.loadLibrary(\"\"\"lib\$$name\"\"\")"
        assertEquals(emptyList(), LoadCallScanner(text, JvmDialect.KOTLIN).scan())
    }
}

package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.JniScenario.external
import io.github.krosstack.kscope.analyzer.jni.JniScenario.link
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class JniTruncatedNameTest {
    @Test
    fun `a cut jvm name cannot generate a contract or bind a native prefix or original method name`() {
        val prefix = "a".repeat(500)
        val native = mapOf(CHECKSUM_PATH to "void ${shortName(prefix)}(void) {}\nvoid ${shortName("run")}(void) {}")
        for (parameter in listOf("name", "value")) {
            val symbol = external(
                crc32.copy(
                    method = "run",
                    signature = "external fun run()",
                    jvmParameters = "()",
                    parameters = "",
                    attributes = mapOf(
                        "annotations" to "kotlin.jvm.JvmName",
                        "annotation.JvmName.$parameter" to prefix,
                        "annotation.JvmName.$parameter.truncated" to "true",
                    ),
                ),
            )

            val linked = link(listOf(symbol), native)

            assertEquals(emptyList(), linked.symbols)
            assertEquals(emptyList(), linked.relationships)
            val note = linked.facts.filterIsInstance<Fact.OfDiagnostic>().single().value
            assertEquals("jni.jvm-name-truncated", note.code.value)
            assertEquals(DiagnosticSeverity.INFO, note.severity)
            assertEquals("JVM name was truncated and was not analysed.", note.message)
            assertEquals(symbol.nameLocation, note.location)
        }
    }
}

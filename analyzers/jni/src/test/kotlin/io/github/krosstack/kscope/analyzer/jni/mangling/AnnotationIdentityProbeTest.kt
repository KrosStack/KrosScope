package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class AnnotationIdentityProbeTest {
    @Test
    fun `an unrelated resolved jvm name annotation does not rename a native method`() {
        val spec = ExternalSpec(
            packageName = "p",
            types = listOf("C"),
            method = "run",
            signature = "external fun run()",
            jvmParameters = "()",
            attributes = mapOf("annotations" to "audit.JvmName", "annotation.JvmName.value" to "logged"),
        )
        val linked = JniScenario.link(
            listOf(JniScenario.external(spec)),
            mapOf(CHECKSUM_PATH to "void Java_p_C_run(void) {}"),
        )
        assertEquals(listOf("Java_p_C_run -> Java_p_C_run EXACT"), linked.bindings())
    }

    @Test
    fun `truncation of an unrelated annotation does not suppress the native method`() {
        val spec = ExternalSpec(
            packageName = "p",
            types = listOf("C"),
            method = "run",
            signature = "external fun run()",
            jvmParameters = "()",
            attributes = mapOf(
                "annotations" to "audit.JvmName",
                "annotation.JvmName.value" to "logged",
                "annotation.JvmName.value.truncated" to "true",
            ),
        )
        val linked = JniScenario.link(
            listOf(JniScenario.external(spec)),
            mapOf(CHECKSUM_PATH to "void Java_p_C_run(void) {}"),
        )
        assertEquals(listOf("Java_p_C_run -> Java_p_C_run EXACT"), linked.bindings())
    }

    @Test
    fun `colliding annotation argument keys do not select a native name`() {
        val spec = ExternalSpec(
            packageName = "p",
            types = listOf("C"),
            method = "run",
            signature = "external fun run()",
            jvmParameters = "()",
            attributes = mapOf(
                "annotations" to "audit.JvmName kotlin.jvm.JvmName",
                "annotation.JvmName.value" to "logged",
            ),
        )
        val linked = JniScenario.link(
            listOf(JniScenario.external(spec)),
            mapOf(CHECKSUM_PATH to "void Java_p_C_logged(void) {}"),
        )
        assertEquals(emptyList(), linked.symbols)
        assertEquals(emptyList(), linked.relationships)
        assertEquals(
            listOf("jni.jvm-name-ambiguous"),
            linked.facts.filterIsInstance<Fact.OfDiagnostic>().map { it.value.code.value },
        )
    }
}

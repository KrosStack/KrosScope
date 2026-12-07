package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmOwnerProbeTest {
    @Test
    fun `a top level external without file owner facts is reported instead of guessing its facade`() {
        val spec = ExternalSpec(
            packageName = "p",
            types = emptyList(),
            method = "hash",
            signature = "external fun hash()",
            path = "bridge/src/main/kotlin/p/NativeOps.kt",
        )
        val linked = JniScenario.link(
            listOf(JniScenario.external(spec)),
            mapOf(CHECKSUM_PATH to "void Java_p_Bridge_hash(void) {}"),
        )
        assertEquals(emptyList(), linked.symbols)
        assertEquals(emptyList(), linked.relationships)
        assertEquals(
            listOf("jni.jvm-owner-unknown"),
            linked.facts.filterIsInstance<Fact.OfDiagnostic>().map { it.value.code.value },
        )
    }
}

package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.JniScenario.external
import io.github.krosstack.kscope.analyzer.jni.JniScenario.link
import kotlin.test.Test
import kotlin.test.assertEquals

class JniAnnotationIdentityTest {
    @Test
    fun `a qualified JvmName argument keeps its native method binding`() {
        val spec = crc32.copy(
            method = "run",
            signature = "external fun run()",
            jvmParameters = "()",
            attributes = mapOf(
                "annotations" to "kotlin.jvm.JvmName other.JvmName",
                "annotation.kotlin.jvm.JvmName.value" to "nativeRun",
                "annotation.other.JvmName.value" to "otherRun",
            ),
        )
        val name = shortName("nativeRun")

        val linked = link(listOf(external(spec)), mapOf(CHECKSUM_PATH to "void $name(void) {}"))

        assertEquals(listOf("$name -> $name EXACT"), linked.bindings())
    }
}

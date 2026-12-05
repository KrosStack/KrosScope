package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.JniScenario.external
import io.github.krosstack.kscope.analyzer.jni.JniScenario.link
import kotlin.test.Test
import kotlin.test.assertEquals

class JniWrittenNamesTest {
    private fun definition(vararg names: String) =
        mapOf(CHECKSUM_PATH to names.joinToString("\n") { "void $it(void) {}" })

    private fun longNameOf(linked: Linked) = linked.symbols.single().attributes["jni.long-name"]

    @Test
    fun `a positional jvm name renames the native method`() {
        val spec = crc32.copy(
            method = "run",
            signature = "external fun run()",
            jvmParameters = "()",
            attributes = mapOf("annotations" to "kotlin.jvm.JvmName", "annotation.JvmName.value" to "nativeRun"),
        )
        val linked = link(listOf(external(spec)), definition(shortName("nativeRun")))
        assertEquals(listOf("${shortName("nativeRun")} -> ${shortName("nativeRun")} EXACT"), linked.bindings())
    }

    @Test
    fun `a partially qualified nested type has a descriptor`() {
        val inner = Declarations.type("p", listOf("Outer", "Inner"), "kotlin.class")
        val spec = crc32.copy(
            method = "save",
            signature = "external fun save(t: Outer.Inner)",
            parameters = "Outer.Inner",
            jvmParameters = "(Lp/Outer\$Inner;)",
        )
        val linked = link(listOf(inner, external(spec)), definition(shortName("save")))
        assertEquals("${shortName("save")}__Lp_Outer_00024Inner_2", longNameOf(linked))
    }
}

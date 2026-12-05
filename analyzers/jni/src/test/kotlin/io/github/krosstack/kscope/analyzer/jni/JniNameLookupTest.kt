package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.JniScenario.external
import io.github.krosstack.kscope.analyzer.jni.JniScenario.link
import io.github.krosstack.kscope.model.SymbolFlag
import kotlin.test.Test
import kotlin.test.assertEquals

class JniNameLookupTest {
    private fun definition(vararg names: String) =
        mapOf(CHECKSUM_PATH to names.joinToString("\n") { "void $it(void) {}" })

    private fun longNameOf(linked: Linked) = linked.symbols.single().attributes["jni.long-name"]

    private fun java(signature: String, parameters: String) = ExternalSpec(
        packageName = "p",
        types = listOf("Maths"),
        method = "f",
        signature = signature,
        jvmParameters = if (parameters == "int[]") "([I)" else "(I)",
        kind = "java.method",
        flags = setOf(SymbolFlag.EXTERNAL),
        parameters = parameters,
        path = "bridge/src/main/java/p/Maths.java",
    )

    @Test
    fun `a defined short name hides the long name of the same class`() {
        val spec = crc32.copy(
            method = "mix",
            signature = "external fun mix(a: Int)",
            parameters = "Int",
            jvmParameters = "(I)",
        )
        val linked = link(listOf(external(spec)), definition(shortName("mix"), "${shortName("mix")}__I"))
        assertEquals(listOf("${shortName("mix")} -> ${shortName("mix")} EXACT"), linked.bindings())
    }

    @Test
    fun `a type alias is no class and leaves out the long name`() {
        val alias = Declarations.type(PACKAGE, listOf("Handle"), "kotlin.typealias")
        val spec = crc32.copy(
            method = "save",
            signature = "external fun save(h: Handle)",
            parameters = "Handle",
            jvmParameters = null,
        )
        val linked = link(listOf(alias, external(spec)), definition(shortName("save")))
        assertEquals(mapOf("jni.short-name" to shortName("save")), linked.symbols.single().attributes)
    }

    @Test
    fun `a jvm name renames the native method`() {
        val spec = crc32.copy(
            method = "run",
            signature = "external fun run()",
            jvmParameters = "()",
            attributes = mapOf("annotations" to "kotlin.jvm.JvmName", "annotation.JvmName.name" to "nativeRun"),
        )
        val linked = link(listOf(external(spec)), definition(shortName("nativeRun")))
        assertEquals(listOf("${shortName("nativeRun")} -> ${shortName("nativeRun")} EXACT"), linked.bindings())
    }

    @Test
    fun `whitespace before the parameter list does not prevent the long name`() {
        val spec = java("public native void f (int x)", "int")
        assertEquals("Java_p_Maths_f__I", longNameOf(link(listOf(external(spec)), definition("Java_p_Maths_f__I"))))
    }

    @Test
    fun `array dimensions after the parameter name belong to its type`() {
        val spec = java("public native void f(int values[])", "int[]")
        assertEquals("Java_p_Maths_f___3I", longNameOf(link(listOf(external(spec)), definition("Java_p_Maths_f___3I"))))
    }

    @Test
    fun `a qualified parameter type is told apart from a class of the same simple name`() {
        val first = Declarations.type("a", listOf("Task"), "kotlin.class")
        val second = Declarations.type("b", listOf("Task"), "kotlin.class")
        val spec = crc32.copy(
            method = "save",
            signature = "external fun save(t: a.Task)",
            parameters = "a.Task",
            jvmParameters = "(La/Task;)",
        )
        val linked = link(listOf(first, second, external(spec)), definition(shortName("save")))
        assertEquals("${shortName("save")}__La_Task_2", longNameOf(linked))
    }

    @Test
    fun `a qualified kotlin primitive has a descriptor`() {
        val spec = crc32.copy(
            method = "f",
            signature = "external fun f(a: kotlin.Int, b: kotlin.ByteArray)",
            parameters = "kotlin.Int,kotlin.ByteArray",
            jvmParameters = "(I[B)",
        )
        assertEquals("${shortName("f")}__I_3B", longNameOf(link(listOf(external(spec)), definition(shortName("f")))))
    }
}

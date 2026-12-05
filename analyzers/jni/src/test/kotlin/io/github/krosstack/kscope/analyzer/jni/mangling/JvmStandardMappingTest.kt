package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.Declarations
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmStandardMappingTest {
    @Test
    fun `an explicit Kotlin String import keeps the standard descriptor beside a local namesake`() {
        val local = Declarations.type("p", listOf("String"), "kotlin.class")
        val native = "Java_p_C_f__Ljava_lang_String_2"
        val linked = JniScenario.link(
            listOf(local, JniScenario.external(kotlin("String"))),
            mapOf(
                "bridge/src/main/kotlin/p/C.kt" to
                    "package p\nimport kotlin.String\nclass C { external fun f(value: String) }",
                CHECKSUM_PATH to "void $native(void) {}\nvoid Java_p_C_f__Lp_String_2(void) {}",
            ),
        )
        assertEquals(native, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }

    @Test
    fun `a qualified Kotlin String keeps the standard descriptor beside a workspace suffix namesake`() {
        val unrelated = Declarations.type("unrelated.kotlin", listOf("String"), "kotlin.class")
        val native = "Java_p_C_f__Ljava_lang_String_2"
        val linked = JniScenario.link(
            listOf(unrelated, JniScenario.external(kotlin("kotlin.String"))),
            mapOf(
                CHECKSUM_PATH to
                    "void $native(void) {}\nvoid Java_p_C_f__Lunrelated_kotlin_String_2(void) {}",
            ),
        )
        assertEquals(native, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }

    private fun kotlin(type: String): ExternalSpec = ExternalSpec(
        packageName = "p",
        types = listOf("C"),
        method = "f",
        signature = "external fun f(value: $type)",
        parameters = type,
        jvmParameters = "(Ljava/lang/String;)",
        path = "bridge/src/main/kotlin/p/C.kt",
    )
}

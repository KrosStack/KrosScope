package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.Declarations
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmResolutionEvidenceTest {
    @Test
    fun `an omitted library import keeps the standard String descriptor beside a package local namesake`() {
        val local = Declarations.type("p", listOf("String"), "java.class")
        val linked = JniScenario.link(
            listOf(local, JniScenario.external(java("String"))),
            mapOf(
                "bridge/src/main/java/p/C.java" to
                    "package p; import java.lang.String; class C { public native void f(String value); }",
                CHECKSUM_PATH to
                    "void Java_p_C_f__Lp_String_2(void) {}\nvoid Java_p_C_f__Ljava_lang_String_2(void) {}",
            ),
        )
        assertEquals("Java_p_C_f__Ljava_lang_String_2", linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> Java_p_C_f__Ljava_lang_String_2 EXACT"), linked.bindings())
    }

    @Test
    fun `a qualified platform class cannot match a workspace package suffix`() {
        val unrelated = Declarations.type("unrelated.java.lang", listOf("String"), "java.class")
        val linked = JniScenario.link(
            listOf(unrelated, JniScenario.external(java("java.lang.String"))),
            mapOf(
                CHECKSUM_PATH to
                    "void Java_p_C_f__Lunrelated_java_lang_String_2(void) {}\n" +
                    "void Java_p_C_f__Ljava_lang_String_2(void) {}",
            ),
        )
        assertEquals("Java_p_C_f__Ljava_lang_String_2", linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> Java_p_C_f__Ljava_lang_String_2 EXACT"), linked.bindings())
    }

    @Test
    fun `an unknown qualified platform class cannot match a different package suffix`() {
        val unrelated = Declarations.type("unrelated.android.custom", listOf("Value"), "java.class")
        val linked = JniScenario.link(
            listOf(unrelated, JniScenario.external(java("android.custom.Value"))),
            mapOf(CHECKSUM_PATH to "void Java_p_C_f__Lunrelated_android_custom_Value_2(void) {}"),
        )
        assertEquals(mapOf("jni.short-name" to "Java_p_C_f"), linked.symbols.single().attributes)
        assertEquals(listOf("Java_p_C_f -> unresolved jni.definition-not-found"), linked.bindings())
    }

    @Test
    fun `workspace classes do not establish an unknown platform binary name`() {
        val exact = Declarations.type("android.custom", listOf("Value"), "java.class")
        val unrelated = Declarations.type("unrelated.android.custom", listOf("Value"), "java.class")
        val linked = JniScenario.link(
            listOf(exact, unrelated, JniScenario.external(java("android.custom.Value"))),
            mapOf(CHECKSUM_PATH to "void Java_p_C_f__Landroid_custom_Value_2(void) {}"),
        )
        assertEquals(mapOf("jni.short-name" to "Java_p_C_f"), linked.symbols.single().attributes)
        assertEquals(listOf("Java_p_C_f -> unresolved jni.definition-not-found"), linked.bindings())
    }

    private fun java(type: String): ExternalSpec = ExternalSpec(
        packageName = "p",
        types = listOf("C"),
        method = "f",
        signature = "public native void f($type value)",
        kind = "java.method",
        parameters = type,
        jvmParameters = if (type.endsWith("String")) "(Ljava/lang/String;)" else null,
        path = "bridge/src/main/java/p/C.java",
    )
}

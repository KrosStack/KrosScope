package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import kotlin.test.Test
import kotlin.test.assertEquals

class ParameterAnnotationProbeTest {
    @Test
    fun `a type annotation inside a qualified name keeps the native binding`() {
        assertLongBinding("public native void f(java.lang.@A String value, int count)")
    }

    @Test
    fun `qualified type annotations with arguments and whitespace keep the native binding`() {
        assertLongBinding("public native void f(java.lang. @p.A(\"),\") @B String value, int count)")
    }

    @Test
    fun `annotation string parentheses cannot truncate native parameters`() {
        val signature = "public native void f(@SuppressWarnings(\")\") String value, int count)"
        assertLongBinding(signature)
    }

    @Test
    fun `annotation strings cannot change parameter splitting or annotation removal`() {
        val signature = "public native void f(@A({\"(,\", \"\\\")\"}) String value, int count)"
        assertLongBinding(signature)
    }

    private fun assertLongBinding(signature: String) {
        val spec = ExternalSpec(
            packageName = "p",
            types = listOf("C"),
            method = "f",
            signature = signature,
            kind = "java.method",
            parameters = "String,int",
            jvmParameters = "(Ljava/lang/String;I)",
            path = "bridge/src/main/java/p/C.java",
        )
        val native = "Java_p_C_f__Ljava_lang_String_2I"
        val linked = JniScenario.link(
            listOf(JniScenario.external(spec)),
            mapOf(CHECKSUM_PATH to "void $native(void) {}"),
        )
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }
}

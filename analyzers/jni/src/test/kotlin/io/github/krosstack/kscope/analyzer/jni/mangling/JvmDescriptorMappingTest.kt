package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.Declarations
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmDescriptorMappingTest {
    @Test
    fun `an unimported workspace String cannot replace the standard parameter type`() {
        val unrelated = Declarations.type("unrelated", listOf("String"), "java.class")
        val native = "Java_p_C_f__Ljava_lang_String_2"
        val wrong = "Java_p_C_f__Lunrelated_String_2"
        val linked = JniScenario.link(
            listOf(unrelated, JniScenario.external(java("String"))),
            mapOf(CHECKSUM_PATH to "void $native(void) {}\nvoid $wrong(void) {}"),
        )
        assertEquals(native, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }

    @Test
    fun `qualified boxed primitive parameters retain their long JNI bindings`() {
        val boxes = listOf("Integer", "Long", "Short", "Byte", "Character", "Boolean", "Float", "Double")
        boxes.forEach { box ->
            val native = "Java_p_C_f__Ljava_lang_${box}_2"
            val linked = JniScenario.link(
                listOf(JniScenario.external(java("java.lang.$box"))),
                mapOf(CHECKSUM_PATH to "void $native(void) {}"),
            )
            assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings(), box)
        }
    }

    @Test
    fun `qualified map entries use the platform binary nested class name`() {
        val native = "Java_p_C_f__Ljava_util_Map_00024Entry_2"
        val linked = JniScenario.link(
            listOf(JniScenario.external(java("java.util.Map.Entry"))),
            mapOf(CHECKSUM_PATH to "void $native(void) {}"),
        )
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }

    @Test
    fun `a resolved package local List replaces the standard descriptor`() {
        val ownList = Declarations.type("p", listOf("List"), "java.class")
        val native = "Java_p_C_f__Lp_List_2"
        val linked = JniScenario.link(
            listOf(ownList, JniScenario.external(java("List").copy(jvmParameters = "(Lp/List;)"))),
            mapOf(CHECKSUM_PATH to "void $native(void) {}"),
        )
        assertEquals(native, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }

    @Test
    fun `unresolved workspace names never establish the standard descriptor`() {
        val first = Declarations.type("a", listOf("List"), "java.class")
        val second = Declarations.type("b", listOf("List"), "java.class")
        val native = "Java_p_C_f__Ljava_util_List_2"
        val linked = JniScenario.link(
            listOf(first, second, JniScenario.external(java("List").copy(jvmParameters = null))),
            mapOf(CHECKSUM_PATH to "void $native(void) {}"),
        )
        assertEquals(null, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> unresolved jni.definition-not-found"), linked.bindings())
    }

    @Test
    fun `unproven platform nesting does not manufacture a binary class name`() {
        val native = "Java_p_C_f__Ljava_util_Missing_Nested_2"
        val linked = JniScenario.link(
            listOf(JniScenario.external(java("java.util.Missing.Nested"))),
            mapOf(CHECKSUM_PATH to "void $native(void) {}"),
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
        jvmParameters = when {
            type == "String" -> "(Ljava/lang/String;)"
            type == "List" -> "(Ljava/util/List;)"
            type == "java.util.Map.Entry" -> "(Ljava/util/Map\$Entry;)"
            type.startsWith("java.lang.") -> "(L${type.replace('.', '/')};)"
            else -> null
        },
        path = "bridge/src/main/java/p/C.java",
    )
}

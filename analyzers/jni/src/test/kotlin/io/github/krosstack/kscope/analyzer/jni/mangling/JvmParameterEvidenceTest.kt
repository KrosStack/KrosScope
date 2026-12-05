package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.Declarations
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.spi.jvm.JvmParameterDescriptors
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmParameterEvidenceTest {
    @Test
    fun `parenthesized object and array parameters bind long names for Java and Kotlin`() {
        val cases = listOf(
            "Lp/C();" to "Java_p_C_f__Lp_C_00028_00029_2",
            "[Lp/C();" to "Java_p_C_f___3Lp_C_00028_00029_2",
            "[[L(p)/C;" to "Java_p_C_f___3_3L_00028p_00029_C_2",
        )
        for (kind in listOf("java.method", "kotlin.function")) {
            for ((descriptor, name) in cases) {
                val symbol = JniScenario.external(java("Object").copy(kind = kind)).copy(
                    attributes = JvmParameterDescriptors.attributesOf(listOf(descriptor)),
                )
                val linked = JniScenario.link(listOf(symbol), mapOf(CHECKSUM_PATH to "void $name(void) {}"))
                assertEquals(listOf("Java_p_C_f -> $name EXACT"), linked.bindings())
                assertEquals(emptyList(), linked.facts.filterIsInstance<Fact.OfDiagnostic>())
            }
        }
    }

    @Test
    fun `resolved workspace List binds only its own overload`() {
        val own = "Java_p_C_f__Lp_List_2"
        val platform = "Java_p_C_f__Ljava_util_List_2"
        val symbol = JniScenario.external(java("List")).copy(
            attributes = mapOf("jvm.parameter-descriptors" to "(Lp/List;)"),
        )
        val linked = JniScenario.link(
            listOf(Declarations.type("p", listOf("List"), "java.class"), symbol),
            mapOf(CHECKSUM_PATH to "void $own(void) {}\nvoid $platform(void) {}"),
        )
        assertEquals(listOf("Java_p_C_f -> $own EXACT"), linked.bindings())
    }

    @Test
    fun `unestablished types never create exact short bindings or guessed long names`() {
        val states = listOf(null, "unresolved", "(V)", "(Ljava.lang.String;)", "(I", "(I)junk")
        val results = states.map { state ->
            val symbol = JniScenario.external(java("List")).copy(
                attributes = state?.let { mapOf("jvm.parameter-descriptors" to it) }.orEmpty(),
            )
            val linked = JniScenario.link(
                listOf(Declarations.type("p", listOf("List"), "java.class"), symbol),
                mapOf(CHECKSUM_PATH to "void Java_p_C_f(void) {}"),
            )
            assertEquals(mapOf("jni.short-name" to "Java_p_C_f"), linked.symbols.single().attributes)
            assertEquals(
                listOf("jni.parameter-types-unresolved"),
                linked.facts.filterIsInstance<Fact.OfDiagnostic>().map { it.value.code.value },
            )
            linked.bindings()
        }
        assertEquals(List(states.size) { listOf("Java_p_C_f -> Java_p_C_f PROBABLE") }, results)
    }

    @Test
    fun `a partial parameter list never creates a long name`() {
        val symbol = JniScenario.external(java("String")).copy(
            attributes = mapOf("jvm.parameter-descriptors" to "(Ljava/lang/String;?)"),
        )
        val linked = JniScenario.link(listOf(symbol), mapOf(CHECKSUM_PATH to "void Java_p_C_f(void) {}"))
        assertEquals(listOf("Java_p_C_f -> Java_p_C_f PROBABLE"), linked.bindings())
    }

    private fun java(type: String): ExternalSpec = ExternalSpec(
        packageName = "p",
        types = listOf("C"),
        method = "f",
        signature = "public native void f($type value)",
        kind = "java.method",
        parameters = type,
    )
}

package io.github.krosstack.kscope.spi.jvm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JvmParameterDescriptorsTest {
    @Test
    fun `all descriptors including arrays and nested classes survive the stored contract`() {
        val descriptors = listOf("I", "[[B", "Ljava/util/Map\$Entry;", "[Lp/With space;")
        assertEquals(descriptors, JvmParameterDescriptors.read(JvmParameterDescriptors.attributesOf(descriptors)))
    }

    @Test
    fun `parentheses in class and package names survive the stored contract`() {
        val descriptors = listOf("Lp/C();", "[Lp/C(;", "[[Lp/C);", "L(p)/C;", "Lp/Outer\$Inner();", "I")
        assertEquals(descriptors, JvmParameterDescriptors.read(JvmParameterDescriptors.attributesOf(descriptors)))
    }

    @Test
    fun `an established empty list differs from unresolved types`() {
        assertNull(JvmParameterDescriptors.read(JvmParameterDescriptors.attributesOf(null)))
        assertNull(JvmParameterDescriptors.read(JvmParameterDescriptors.attributesOf(listOf("I", null))))
        assertEquals(emptyList(), JvmParameterDescriptors.read(JvmParameterDescriptors.attributesOf(emptyList())))
    }

    @Test
    fun `missing malformed partial and return descriptors establish no types`() {
        val invalid = listOf(
            "unresolved", "(V)", "([V)", "(Ljava.lang.String;)", "(I?)", "(I)V", "I", "(L;)", "(L/;)", "(Lp//C;)",
        )
        assertEquals(
            List(invalid.size + 1) { null },
            invalid.map { JvmParameterDescriptors.read(mapOf(JvmParameterDescriptors.ATTRIBUTE to it)) } +
                listOf(JvmParameterDescriptors.read(emptyMap())),
        )
    }
}

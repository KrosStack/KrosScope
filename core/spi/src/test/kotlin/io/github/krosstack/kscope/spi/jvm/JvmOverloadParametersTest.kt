package io.github.krosstack.kscope.spi.jvm

import kotlin.test.Test
import kotlin.test.assertEquals

class JvmOverloadParametersTest {
    @Test
    fun `default facts retain parameter positions across storage`() {
        val attributes = JvmOverloadParameters.attributesOf(listOf(false, true, false, true))

        assertEquals(mapOf("kotlin.parameter-defaults" to "0101"), attributes)
        assertEquals(listOf(false, true, false, true), JvmOverloadParameters.read(attributes))
    }

    @Test
    fun `an empty established parameter list differs from unresolved or absent facts`() {
        val empty = JvmOverloadParameters.read(JvmOverloadParameters.attributesOf(emptyList()))
        val unresolved = JvmOverloadParameters.read(JvmOverloadParameters.attributesOf(null))
        val absent = JvmOverloadParameters.read(emptyMap())

        assertEquals(emptyList(), empty)
        assertEquals(null, unresolved)
        assertEquals(null, absent)
    }

    @Test
    fun `malformed facts do not recover partial default information`() {
        val results = listOf("unresolved", "true,false", "01 ", "0?", "2", "01,", "\n").map {
            JvmOverloadParameters.read(mapOf("kotlin.parameter-defaults" to it))
        }

        assertEquals(List(7) { null }, results)
    }

    @Test
    fun `only complete supported annotation names enable JVM overloads`() {
        val results = listOf("JvmOverloads", "kotlin.jvm.JvmOverloads", "other.JvmOverloads", "JvmOverloadsExtra").map {
            JvmOverloadParameters.isAnnotated(mapOf("annotations" to it))
        }

        assertEquals(listOf(true, true, false, false), results)
    }
}

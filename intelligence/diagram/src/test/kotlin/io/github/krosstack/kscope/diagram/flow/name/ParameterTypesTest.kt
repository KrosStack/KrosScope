package io.github.krosstack.kscope.diagram.flow.name

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** Shapes from overloads-extensions.jsonl and mixed-kotlin-java.jsonl in the Kotlin analyzer golden files. */
internal class ParameterTypesTest {
    @Test
    fun `generic arguments and nullable marks are absent from Kotlin parameter types`() {
        assertEquals(listOf("Map", "List", "String"), ParameterTypes.parse("Map,List,String"))
    }

    @Test
    fun `nested Kotlin types contain only their simple name`() {
        assertEquals(listOf("Inner"), ParameterTypes.parse("Inner"))
    }

    @Test
    fun `function types use Function without their arguments or result`() {
        assertEquals(listOf("Function", "Int"), ParameterTypes.parse("Function,Int"))
    }

    @Test
    fun `Java arrays retain dimensions while Kotlin arrays use their simple name`() {
        assertEquals(listOf("List", "Map", "String[]", "int[][]"), ParameterTypes.parse("List,Map,String[],int[][]"))
        assertEquals(listOf("Array", "ByteArray"), ParameterTypes.parse("Array,ByteArray"))
    }

    @Test
    fun `varargs retain the identity prefix`() {
        assertEquals(listOf("vararg:Int"), ParameterTypes.parse("vararg:Int"))
    }

    @Test
    fun `extension receivers precede ordinary parameters`() {
        assertEquals(listOf("this:List", "Int"), ParameterTypes.parse("this:List,Int"))
    }

    @Test
    fun `an empty disambiguator has no parameters`() {
        assertEquals(emptyList(), ParameterTypes.parse(""))
    }
}

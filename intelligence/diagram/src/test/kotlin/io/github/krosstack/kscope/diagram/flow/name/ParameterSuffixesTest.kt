package io.github.krosstack.kscope.diagram.flow.name

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ParameterSuffixesTest {
    private fun callable(vararg parameters: String): DeclarationName =
        DeclarationName("run", "Owner", "Owner", parameters.toList())

    @Test
    fun `a unique callable needs no parameter suffix`() {
        assertEquals(listOf(""), parameterSuffixes(listOf(callable("String"))))
        assertEquals(emptyList(), parameterSuffixes(emptyList()))
    }

    @Test
    fun `overloads differing in their first parameter show the first two types`() {
        val names = listOf(callable("String", "Boolean", "Int"), callable("Int", "Boolean", "Int"))
        assertEquals(listOf("(String, Boolean, …)", "(Int, Boolean, …)"), parameterSuffixes(names))
    }

    @Test
    fun `overloads differing in their third parameter grow until distinct`() {
        val names = listOf(callable("String", "Boolean", "Int", "Long"), callable("String", "Boolean", "Float", "Long"))
        assertEquals(listOf("(String, Boolean, Int, …)", "(String, Boolean, Float, …)"), parameterSuffixes(names))
    }

    @Test
    fun `overloads that never differ show every parameter`() {
        val names = listOf(callable("String", "Boolean", "Int"), callable("String", "Boolean", "Int"))
        assertEquals(listOf("(String, Boolean, Int)", "(String, Boolean, Int)"), parameterSuffixes(names))
    }

    @Test
    fun `each overload uses its own shortest distinguishing prefix`() {
        val names = listOf(
            callable("Int", "Boolean", "Int"),
            callable("String", "Boolean", "Int"),
            callable("String", "Boolean", "Long"),
        )
        val expected = listOf("(Int, Boolean, …)", "(String, Boolean, Int)", "(String, Boolean, Long)")
        assertEquals(expected, parameterSuffixes(names))
    }

    @Test
    fun `different owners and names do not cause overload suffixes`() {
        val first = callable("String")
        val names = listOf(first, first.copy(owner = "Other"), first.copy(name = "stop"))
        assertEquals(listOf("", "", ""), parameterSuffixes(names))
    }

    @Test
    fun `a property with the same name does not make a callable overloaded`() {
        val first = callable("String")
        assertEquals(listOf("", ""), parameterSuffixes(listOf(first, first.copy(parameterTypes = null))))
    }

    @Test
    fun `zero and single parameter overloads show only their complete parameters`() {
        assertEquals(listOf("()", "(String)"), parameterSuffixes(listOf(callable(), callable("String"))))
        assertEquals(listOf("()", "()"), parameterSuffixes(listOf(callable(), callable())))
    }

    @Test
    fun `suffixes retain array dimensions and vararg prefixes`() {
        val names = listOf(callable("String[]", "vararg:Int"), callable("String[]", "Int"))
        assertEquals(listOf("(String[], vararg:Int)", "(String[], Int)"), parameterSuffixes(names))
    }

    @Test
    fun `the ellipsis distinguishes a longer overload without adding another type`() {
        val names = listOf(callable("String", "Boolean"), callable("String", "Boolean", "Int"))
        assertEquals(listOf("(String, Boolean)", "(String, Boolean, …)"), parameterSuffixes(names))
    }
}

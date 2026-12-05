package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.DeclaredParameterType
import io.github.krosstack.kscope.model.MethodDisambiguator
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolIdentity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryDeclarationTest {
    @Test
    fun `encoded commas are decoded after separating receivers and varargs`() {
        val parameters = listOf(
            DeclaredParameterType("Value, with space", isVararg = true),
            DeclaredParameterType("Int"),
        )
        val disambiguator = MethodDisambiguator.render("Owner, with space", parameters)
        val declaration = LibraryDeclaration(id(SymbolDescriptor().method("run", disambiguator)))

        assertEquals(listOf("this:Owner, with space", "vararg:Value, with space", "Int"), declaration.parameterTypes)
    }

    @Test
    fun `a nested type retains its enclosing type chain`() {
        val descriptor = SymbolDescriptor().namespace("p").type("Outer").type("Inner").type("Contract")
        val declaration = LibraryDeclaration(id(descriptor))

        assertEquals("Contract", declaration.simpleName)
        assertEquals(listOf("Outer", "Inner"), declaration.owningTypes)
        assertEquals(id(SymbolDescriptor().namespace("p").type("Outer").type("Inner")), declaration.owner)
        assertNull(declaration.parameterTypes)
        assertFalse(declaration.isConstructor)
    }

    @Test
    fun `a constructor retains its type identity and parameter types`() {
        val descriptor = SymbolDescriptor().namespace("java").namespace("lang").type("String")
        val declaration = LibraryDeclaration(id(descriptor.method("<init>", "byte[],Int")))

        assertEquals(listOf("String"), declaration.owningTypes)
        assertEquals(id(descriptor), declaration.owner)
        assertEquals(listOf("byte[]", "Int"), declaration.parameterTypes)
        assertTrue(declaration.isConstructor)
    }

    @Test
    fun `generic member parameters retain their boundaries and shorten qualified types`() {
        val descriptor = SymbolDescriptor().namespace("p").type("Outer").type("Api")
            .method("parse", "java.util.Map<java.lang.String,java.util.List<p.Value>>,kotlin.Int")
        val declaration = LibraryDeclaration(id(descriptor))

        assertEquals("parse", declaration.simpleName)
        assertEquals(listOf("Outer", "Api"), declaration.owningTypes)
        assertEquals(listOf("Map<String,List<Value>>", "Int"), declaration.parameterTypes)
        assertFalse(declaration.isConstructor)
    }

    @Test
    fun `a top level library function has no owning type`() {
        val declaration = LibraryDeclaration(id(SymbolDescriptor().namespace("p").method("parse", "String")))

        assertEquals("parse", declaration.simpleName)
        assertEquals(emptyList(), declaration.owningTypes)
        assertNull(declaration.owner)
        assertEquals(listOf("String"), declaration.parameterTypes)
        assertFalse(declaration.isConstructor)
    }

    private fun id(descriptor: SymbolDescriptor): SymbolId =
        SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()
}

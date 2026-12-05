package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.DeclaredParameterType
import io.github.krosstack.kscope.model.MethodDisambiguator
import io.github.krosstack.kscope.model.SymbolDescriptor
import kotlin.test.Test
import kotlin.test.assertEquals

internal class EscapedParameterNamesTest {
    @Test
    fun `declaration names decode the escaped names stored by the producer`() {
        val disambiguator = MethodDisambiguator.render(null, listOf(DeclaredParameterType("A(B)")))
        val symbols = NameSymbols()
        val escaped = symbols.symbol(SymbolDescriptor().method("take", disambiguator))
        val ordinary = symbols.symbol(SymbolDescriptor().method("take", "Int"))
        val names = listOf(escaped, ordinary).map(::declarationName)

        assertEquals(listOf("A(B)"), names.first().parameterTypes)
        assertEquals(listOf("(A(B))", "(Int)"), parameterSuffixes(names))
    }

    @Test
    fun `library parameter names decode percent escapes exactly once`() {
        val disambiguator = MethodDisambiguator.render(
            "Rate%28",
            listOf(DeclaredParameterType("A(B)"), DeclaredParameterType("Rate%")),
        )
        val symbol = NameSymbols().symbol(SymbolDescriptor().method("take", disambiguator))

        assertEquals(listOf("this:Rate%28", "A(B)", "Rate%"), LibraryDeclaration(symbol.id).parameterTypes)
        assertEquals("Rate%28.take", declarationName(symbol).displayName)
    }
}

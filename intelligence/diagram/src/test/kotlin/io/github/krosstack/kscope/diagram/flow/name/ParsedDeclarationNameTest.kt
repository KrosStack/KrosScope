package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.DeclaredParameterType
import io.github.krosstack.kscope.model.MethodDisambiguator
import io.github.krosstack.kscope.model.SymbolDescriptor
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Callable shapes follow SymbolIdentityFactsTest and overloads-extensions.jsonl in the Kotlin analyzer tests. */
internal class ParsedDeclarationNameTest {
    private val symbols = NameSymbols()
    private val pack = SymbolDescriptor().namespace("org").namespace("example")

    @Test
    fun `a nested class function uses its nearest type`() {
        val symbol = symbols.symbol(pack.type("Outer").type("Inner").method("run"))
        assertEquals(DeclarationName("run", "Inner", "Inner", emptyList()), declarationName(symbol))
    }

    @Test
    fun `a real type ending in Kt is retained when the declaration names its container`() {
        val descriptor = pack.type("WidgetKt").method("run")
        val symbol = symbols.symbol(descriptor, owner = symbols.symbol(pack.type("WidgetKt"), kind = "kotlin.class").id)
        assertEquals("WidgetKt", declarationName(symbol).owner)
    }

    @Test
    fun `escaped declaration names retain spaces while parameter names are unquoted`() {
        val descriptor = pack.type("Owner with space").method("with spaces", "Int")
        val name = declarationName(symbols.symbol(descriptor))
        assertEquals("with spaces", name.name)
        assertEquals("Owner with space", name.owner)
        assertEquals(listOf("Int"), name.parameterTypes)
    }

    @Test
    fun `a comma in a type name remains part of one parameter`() {
        val disambiguator = MethodDisambiguator.render(null, listOf(DeclaredParameterType("Value, with space")))
        val descriptor = pack.method("run", disambiguator)
        assertEquals(listOf("Value, with space"), declarationName(symbols.symbol(descriptor)).parameterTypes)
    }

    @Test
    fun `generic parameter types contain no type arguments`() {
        val descriptor = pack.method("run", "Map,Boolean")
        assertEquals(listOf("Map", "Boolean"), declarationName(symbols.symbol(descriptor)).parameterTypes)
    }

    @Test
    fun `an extension property remains a property despite its method descriptor`() {
        val symbol = symbols.symbol(pack.extensionProperty("length", "String"), kind = "kotlin.property")
        assertNull(declarationName(symbol).parameterTypes)
    }

    @Test
    fun `the stored name takes precedence over the descriptor name`() {
        val symbol = symbols.symbol(pack.method("run")).copy(name = "storedName")
        assertEquals(DeclarationName("storedName", null, "Foo.kt", emptyList()), declarationName(symbol))
    }
}

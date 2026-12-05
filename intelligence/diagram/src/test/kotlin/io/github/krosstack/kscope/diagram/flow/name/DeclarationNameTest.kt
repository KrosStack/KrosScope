package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolOrigin
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** Callable shapes follow overloads-extensions.jsonl in the Kotlin analyzer golden files. */
internal class DeclarationNameTest {
    private val symbols = NameSymbols()
    private val pack = SymbolDescriptor().namespace("org").namespace("example")

    @Test
    fun `a member function shows its parsed name owner and simple parameter types`() {
        val descriptor = pack.type("ForYouViewModel").method("updateTopicSelection", "String,Boolean")
        assertEquals(
            DeclarationName("updateTopicSelection", "ForYouViewModel", "ForYouViewModel", listOf("String", "Boolean")),
            declarationName(symbols.symbol(descriptor)),
        )
    }

    @Test
    fun `a top level function shows the name of its declaring file`() {
        assertEquals(
            DeclarationName("run", null, "Foo.kt", emptyList()),
            declarationName(symbols.symbol(pack.method("run"))),
        )
    }

    @Test
    fun `a facade uses the artifact name before its own spelling`() {
        val symbol = symbols.symbol(pack.type("FooKt").method("run"), file = "src/main/Actual.kt")
        assertEquals(DeclarationName("run", null, "Actual.kt", emptyList()), declarationName(symbol))
    }

    @Test
    fun `a facade without an artifact has no invented file home`() {
        val symbol = symbols.symbol(pack.type("FooKt").method("run"), file = null)
        assertEquals(DeclarationName("run", null, null, emptyList()), declarationName(symbol))
    }

    @Test
    fun `a generated function without a file shows its generator`() {
        val symbol = symbols.symbol(
            pack.method("fetch"),
            file = null,
            origin = SymbolOrigin.Generated("api.codegen", null),
        )
        assertEquals(DeclarationName("fetch", null, "api.codegen", emptyList()), declarationName(symbol))
    }

    @Test
    fun `a generated member without a file shows its owner before its generator`() {
        val symbol = symbols.symbol(
            pack.type("Api").method("fetch"),
            file = null,
            origin = SymbolOrigin.Generated("api.codegen", null),
        )
        assertEquals(DeclarationName("fetch", "Api", "Api", emptyList()), declarationName(symbol))
    }

    @Test
    fun `a property has no callable parameter list`() {
        val symbol = symbols.symbol(pack.type("Topics").term("selection"), kind = "kotlin.property")
        assertEquals(DeclarationName("selection", "Topics", "Topics", null), declarationName(symbol))
    }

    @Test
    fun `a top level class has no owner and shows its file`() {
        val symbol = symbols.symbol(pack.type("Topics"), kind = "kotlin.class")
        assertEquals(DeclarationName("Topics", null, "Foo.kt", null), declarationName(symbol))
    }
}

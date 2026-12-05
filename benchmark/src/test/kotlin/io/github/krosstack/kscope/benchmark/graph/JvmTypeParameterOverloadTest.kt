package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmTypeParameterOverloadTest {
    private val file = "src/Example.kt"
    private val method = Graphs.symbol(
        file,
        "p.Example.f",
        "kotlin.function",
        1,
        Graphs.method("Example", "f", "T,Int"),
    ).copy(
        kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
        attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to "01"),
    )
    private val address = GoldAddress(file = file, fqName = "p.Example.f", signature = "(T)")

    @Test
    fun `a generic function retains its generated overload`() {
        val resolver = resolver("@JvmOverloads fun <T> f(value: T, flags: Int = 0)")

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `a nested type bound retains the generated overload`() {
        val resolver = resolver("@JvmOverloads fun <T : Comparable<T>> f(value: T, flags: Int = 0)")

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `a function type bound retains the generated overload`() {
        val resolver = resolver("@JvmOverloads fun <T : (Int) -> Int> f(value: T, flags: Int = 0)")

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `an incomplete signature header does not hide a generated overload`() {
        val resolver = resolver("@JvmOverloads fun <T : Comparable<T> f(value: T, flags: Int = 0)")

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    private fun resolver(signature: String) = GoldAddressResolver(
        FakeGraph(
            symbols = listOf(method.copy(signature = signature)),
            artifacts = listOf(Graphs.artifact(file)),
        ),
    )
}

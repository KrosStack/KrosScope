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

class JvmGenericDefaultOverloadTest {
    private val file = "src/Example.kt"
    private val owner = Graphs.symbol(file, "p.Example", "kotlin.class", 1, Graphs.type("Example"))
    private val method = Graphs.symbol(
        file,
        "p.Example.f",
        "kotlin.function",
        1,
        Graphs.method("Example", "f", "Int,Map"),
    ).copy(
        kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
        container = owner.id,
        attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to "01"),
    )

    @Test
    fun `a generic call in a default does not add a parameter`() {
        val signature = "fun f(required: Int, optional: Map<String, Int> = emptyMap<String, Int>())"
        val resolver = resolver(signature)

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address("(Int)")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `nested type arguments in a default do not add parameters`() {
        val signature = "fun f(required: Int, optional: Map<String, List<Int>> = emptyMap<String, List<Int>>())"
        val resolver = resolver(signature)

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address("(Int)")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `function types in generic defaults do not close type arguments early`() {
        val signature = "fun f(required: Int, optional: Map<String, (Int) -> Int> = emptyMap<String, (Int) -> Int>())"
        val resolver = resolver(signature)

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address("(Int)")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    @Test
    fun `a generic cast in a default retains the generated overload`() {
        val signature = "fun f(required: Int, optional: Map<String, Int> = values as Map<String, Int>)"
        val resolver = resolver(signature)

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address("(Int)")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
    }

    private fun address(signature: String) = GoldAddress(file = file, fqName = "p.Example.f", signature = signature)

    private fun resolver(signature: String) = GoldAddressResolver(
        FakeGraph(
            symbols = listOf(owner, method.copy(signature = signature)),
            artifacts = listOf(Graphs.artifact(file)),
        ),
    )
}

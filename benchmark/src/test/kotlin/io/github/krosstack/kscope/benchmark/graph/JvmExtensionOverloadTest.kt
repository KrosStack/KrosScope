package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JvmExtensionOverloadTest {
    @Test
    fun `an extension overload retains its receiver and resolves to its declaration`() {
        val file = "src/Example.kt"
        val method = Graphs.symbol(
            file,
            "p.f",
            "kotlin.function",
            1,
            SymbolDescriptor().namespace("p").method("f", "this:String,Int"),
        ).copy(
            kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
            signature = "@JvmOverloads fun String.f(flags: Int = 0)",
            attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to "01"),
        )
        val resolver = GoldAddressResolver(
            FakeGraph(symbols = listOf(method), artifacts = listOf(Graphs.artifact(file))),
        )
        val address = GoldAddress(file = file, fqName = "p.f", signature = "(String)", line = 1)

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))
        val missing = assertIs<AddressResolution.Unmapped>(resolver.resolve(address.copy(signature = "()")))

        assertEquals(NodeRef.OfSymbol(method.id), found.node)
        assertEquals(false, found.approximateLine)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, missing.reason)
    }

    @Test
    fun `a default fact cannot make an extension receiver optional`() {
        val file = "src/Example.kt"
        val method = Graphs.symbol(
            file,
            "p.f",
            "kotlin.function",
            1,
            SymbolDescriptor().namespace("p").method("f", "this:String,Int"),
        ).copy(attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to "11"))
        val resolver = GoldAddressResolver(FakeGraph(symbols = listOf(method)))
        val address = GoldAddress(file = file, fqName = "p.f", signature = "()")

        val missing = assertIs<AddressResolution.Unmapped>(resolver.resolve(address))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, missing.reason)
    }
}

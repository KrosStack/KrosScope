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

class JvmConstructorOverloadTest {
    private val file = "src/PriorityDotView.kt"
    private val owner = Graphs.symbol(file, "p.PriorityDotView", "kotlin.class", 3, Graphs.type("PriorityDotView"))
    private val constructor = Graphs.symbol(
        file,
        "p.PriorityDotView.<init>",
        "kotlin.constructor",
        3,
        Graphs.method("PriorityDotView", "<init>", "Context,AttributeSet,Int"),
    ).copy(
        kind = SymbolKind("kotlin.constructor", SymbolCategory.CALLABLE),
        container = owner.id,
        signature = "@JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, style: Int = 0)",
        attributes = mapOf("annotations" to "JvmOverloads", "kotlin.parameter-defaults" to "011"),
    )

    @Test
    fun `a generated constructor overload maps to its Kotlin declaration`() {
        val resolver = GoldAddressResolver(
            FakeGraph(symbols = listOf(owner, constructor), artifacts = listOf(Graphs.artifact(file))),
        )
        val address = GoldAddress(
            file = file,
            fqName = "p.PriorityDotView",
            kind = "constructor",
            line = 3,
            signature = "(Context)",
        )

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))
        val missing = assertIs<AddressResolution.Unmapped>(resolver.resolve(address.copy(signature = "()")))

        assertEquals(NodeRef.OfSymbol(constructor.id), found.node)
        assertEquals(false, found.approximateLine)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, missing.reason)
    }
}

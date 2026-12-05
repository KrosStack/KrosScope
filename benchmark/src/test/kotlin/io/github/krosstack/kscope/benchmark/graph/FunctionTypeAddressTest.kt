package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolDescriptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class FunctionTypeAddressTest {
    private val file = "ui/src/main/kotlin/p/TaskCard.kt"
    private val card = Graphs.symbol(
        file,
        "p.TaskCard",
        "kotlin.function",
        29,
        SymbolDescriptor().namespace("p").method("TaskCard", "Task,Modifier,Function"),
    )
    private val resolver = GoldAddressResolver(
        FakeGraph(symbols = listOf(card), artifacts = listOf(Graphs.artifact(file))),
    )

    @Test
    fun `a gold callback type resolves to the function type emitted by the analyzer`() {
        val address = GoldAddress(
            fqName = "p.TaskCard",
            signature = "(sample.Task,androidx.compose.ui.Modifier,kotlin.Function0)",
            file = file,
            line = 29,
        )

        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(card.id), found.node)
        assertEquals(false, found.approximateLine)
    }

    @Test
    fun `normalizing a callback still checks every other parameter`() {
        val address = GoldAddress(
            fqName = "p.TaskCard",
            signature = "(sample.Other,androidx.compose.ui.Modifier,kotlin.Function0)",
            file = file,
            line = 29,
        )

        val missing = assertIs<AddressResolution.Unmapped>(resolver.resolve(address))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, missing.reason)
    }
}

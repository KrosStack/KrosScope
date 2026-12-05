package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DeclarationIdentityTest {
    private val file = "core/src/main/kotlin/p/Service.kt"
    private val kotlin = "kotlin.function"
    private val runString = Graphs.symbol(file, "p.Service.run", kotlin, 5, Graphs.method("Service", "run", "String"))
    private val runInt = Graphs.symbol(file, "p.Service.run", kotlin, 7, Graphs.method("Service", "run", "Int"))
    private val solo = Graphs.symbol(file, "p.Service.solo", kotlin, 11, Graphs.method("Service", "solo", "Int"))
    private val graph = FakeGraph(
        symbols = listOf(runString, runInt, solo),
        artifacts = listOf(Graphs.artifact(file)),
    )
    private val resolver = GoldAddressResolver(graph)

    private fun resolved(address: GoldAddress): Symbol {
        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))
        return graph.symbol((found.node as NodeRef.OfSymbol).id) ?: error("The resolved symbol is not in the graph")
    }

    private fun address(fqName: String, line: Int, kind: String? = null, path: String = file) =
        GoldAddress(fqName = fqName, line = line, file = path, kind = kind)

    @Test
    fun `a sole candidate must match the supplied parameter count`() {
        val wrong = address("p.Service.solo", 11).copy(signature = "(Int, Int)")

        val result = assertIs<AddressResolution.Unmapped>(resolver.resolve(wrong))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, result.reason)
    }

    @Test
    fun `a sole candidate must match the supplied module`() {
        val wrong = address("p.Service.solo", 11).copy(module = ":other")

        val result = assertIs<AddressResolution.Unmapped>(resolver.resolve(wrong))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, result.reason)
    }

    @Test
    fun `a module recorded in symbol identity resolves without a module record`() {
        val wanted = address("p.Service.solo", 11).copy(module = ":core", sourceSet = "main", signature = "(Int)")

        assertEquals(solo, resolved(wanted))
    }

    @Test
    fun `a sole candidate must match the supplied source set`() {
        val wrong = address("p.Service.solo", 11).copy(sourceSet = "test")

        val result = assertIs<AddressResolution.Unmapped>(resolver.resolve(wrong))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, result.reason)
    }

    @Test
    fun `supplied identity fields are checked before an approximate line`() {
        val wanted = address("p.Service.run", 5).copy(sourceSet = "main", signature = "(Int)")

        assertEquals(runInt, resolved(wanted))
    }
}

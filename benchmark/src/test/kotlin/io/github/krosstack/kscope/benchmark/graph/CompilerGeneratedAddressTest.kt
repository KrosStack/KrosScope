package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.NodeRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CompilerGeneratedAddressTest {
    private val file = "core/src/main/kotlin/p/Service.kt"
    private val service = Graphs.symbol(file, "p.Service", "kotlin.class", 3, Graphs.type("Service"))
    private val root = Graphs.buildRoot("")
    private val resolver = GoldAddressResolver(
        FakeGraph(
            symbols = listOf(service),
            artifacts = listOf(Graphs.artifact(file)),
            modules = listOf(Graphs.module(":core", "core", root.id)),
            buildRoots = listOf(root),
        ),
    )
    private val address = GoldAddress(
        module = ":core",
        sourceSet = "main",
        fqName = "p.Service.copy",
        signature = "(String)",
        file = file,
        line = 3,
        compilerGenerated = true,
    )

    @Test
    fun `a compiler generated method signature does not filter out its owning class`() {
        val found = assertIs<AddressResolution.Found>(resolver.resolve(address))

        assertEquals(NodeRef.OfSymbol(service.id), found.node)
        assertEquals(false, found.approximateLine)
    }

    @Test
    fun `a compiler generated method still requires its owning module and source set`() {
        val wrongModule = assertIs<AddressResolution.Unmapped>(resolver.resolve(address.copy(module = ":other")))
        val wrongSource = assertIs<AddressResolution.Unmapped>(resolver.resolve(address.copy(sourceSet = "test")))

        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, wrongModule.reason)
        assertEquals(UnmappedReason.NO_MATCHING_SYMBOL, wrongSource.reason)
    }
}

package io.github.krosstack.kscope.diagram.flow.walk.starter

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.state.StateWorld
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StarterBoundedReadingTest {
    @Test
    fun `five thousand callers use link order and only look up drawn production starters`() {
        val world = StarterHubWorld()
        world.flag(0)
        world.flag(2)
        world.remove(1)
        world.remove(4_001)
        world.duplicate(4_000)
        val graph = FlowGraph(world.fixture.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(world.root.value)) as FlowResult.Built).flow
        assertEquals(world.drawn(3, 4, 5, 6), flow.boxes.filter { it.isStarter }.map { it.symbol })
        assertEquals(1_002, flow.counts.testStarters)
        assertEquals(3_993, flow.counts.moreStarters)
        assertEquals(8, graph.count("symbol:"))
        assertEquals(1, graph.count("incoming:"))
        assertEquals(1, graph.count("outgoing:"))
        assertEquals(0, graph.count("symbols:"))
        assertEquals(11, graph.log.size)
        assertFalse(flow.counts.isCutByReadLimit)
    }

    @Test
    fun `lookup allowance ends after twelve candidates and counts the unexamined callers`() {
        val world = StarterHubWorld()
        repeat(12) { world.flag(it) }
        val graph = FlowGraph(world.fixture.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(world.root.value)) as FlowResult.Built).flow
        assertEquals(0, flow.boxes.count { it.isStarter })
        assertEquals(1_012, flow.counts.testStarters)
        assertEquals(3_988, flow.counts.moreStarters)
        assertEquals(13, graph.count("symbol:"))
        assertEquals(16, graph.log.size)
        assertFalse(flow.counts.isCutByReadLimit)
    }

    @Test
    fun `a hub draws the first four by site with eight total reads`() {
        val world = StarterHubWorld()
        val graph = FlowGraph(world.fixture.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(world.root.value)) as FlowResult.Built).flow
        assertEquals(world.drawn(0, 1, 2, 3), flow.boxes.filter { it.isStarter }.map { it.symbol })
        assertEquals(1_000, flow.counts.testStarters)
        assertEquals(3_996, flow.counts.moreStarters)
        assertEquals(5, graph.count("symbol:"))
        assertEquals(1, graph.count("incoming:"))
        assertEquals(1, graph.count("outgoing:"))
        assertEquals(0, graph.count("symbols:"))
        assertEquals(8, graph.log.size)
    }

    @Test
    fun `site order compares file line column and id before callers without sites`() {
        val fixture = FlowWorld()
        val root = fixture.function("root")
        val names = listOf("z", "b", "a", "c", "d", "e")
        names.forEach { fixture.call(fixture.function(it), root) }
        val artifact = checkNotNull(fixture.world.symbols.getValue(root).declaration).artifact
        val lines = listOf(1, 2, 1, 1, 1, 1)
        val columns = listOf(1, 1, 2, 1, 1, 1)
        fixture.world.relationships.forEachIndexed { index, link ->
            val path = if (index == 0) "src/z.kt" else "src/a.kt"
            val site = checkNotNull(link.site)
            fixture.world.relationships[index] = link.copy(
                site = site.copy(
                    artifact = artifact.copy(path = RepoPath(path)),
                    range = TextRange(lines[index], columns[index], lines[index], columns[index] + 1),
                ).takeUnless { index == 5 },
            )
        }
        val flows = (0..2).map { fixture.flow(root, it) }
        assertEquals(1, flows.distinct().size)
        assertEquals(listOf("c", "d", "a", "b"), flows.first().boxes.filter { it.isStarter }.map { it.name })
        assertEquals(2, flows.first().counts.moreStarters)
    }

    @Test
    fun `hub selection is invariant under shuffled links including missing sites and generated callers`() {
        val world = StarterHubWorld()
        world.withoutSite(0)
        world.flag(1)
        val generated = world.generated(2)
        val flows = (0..2).map { world.fixture.flow(world.root, it) }
        assertEquals(1, flows.distinct().size)
        assertEquals(world.drawn(2, 3, 4, 5), flows.first().boxes.filter { it.isStarter }.map { it.symbol })
        assertTrue(flows.first().boxes.any { it.symbol == generated.value && it.isStarter })
        assertEquals(1_001, flows.first().counts.testStarters)
        assertEquals(3_995, flows.first().counts.moreStarters)
    }

    @Test
    fun `declaration type and state flows reject unbounded symbol queries`() {
        val declaration = FlowWorld()
        val root = declaration.function("root")
        declaration.call(declaration.function("caller"), root)
        declaration.flow(root)
        val type = FlowWorld()
        val owner = type.type("Owner")
        val member = type.function("member", owner)
        type.call(type.function("caller"), member)
        type.flow(owner)
        val state = StateWorld()
        state.fixture.call(state.property("value", 1), state.read)
        val flow = state.fixture.flow(state.root, request = state.request)
        assertEquals(1, flow.counts.stateProperties)
    }

    @Test
    fun `each type member reads its incoming links once and resolves three starters`() {
        val fixture = FlowWorld()
        val root = fixture.type("Owner")
        val members = listOf("first", "second").map { fixture.function(it, root) }
        members.forEachIndexed { index, member ->
            repeat(5_000) { caller -> fixture.call(fixture.function("caller${index}_$caller"), member) }
        }
        val graph = FlowGraph(fixture.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(root.value)) as FlowResult.Built).flow
        assertEquals(2, flow.counts.membersWalked)
        assertEquals(6, flow.boxes.count { it.isStarter })
        assertEquals(2, graph.count("incoming:"))
        assertEquals(2, graph.count("outgoing:"))
        assertEquals(9, graph.count("symbol:"))
        assertEquals(1, graph.count("symbols:"))
        assertEquals(15, graph.log.size)
        assertFalse(flow.counts.isCutByReadLimit)
    }

    @Test
    fun `test source identities are counted without declarations or lookups`() {
        val world = StarterHubWorld()
        val test = SymbolIdentity.workspace(ModuleId("alpha//:app"), "test", SymbolDescriptor().method("test"))
            .toSymbolId()
        val link = world.fixture.world.relationships.first().copy(from = NodeRef.OfSymbol(test))
        world.fixture.world.relationships += listOf(link, link)
        val graph = FlowGraph(world.fixture.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(world.root.value)) as FlowResult.Built).flow
        assertEquals(1_001, flow.counts.testStarters)
        assertEquals(3_996, flow.counts.moreStarters)
        assertEquals(0, graph.count("symbol:${test.value}"))
        assertEquals(8, graph.log.size)
    }

    @Test
    fun `the logging reader forbids unbounded queries on the symbol path`() {
        val graph = FlowGraph(FlowWorld().world)
        assertFailsWith<IllegalStateException> { graph.symbols(SymbolQuery(limit = Int.MAX_VALUE)) }
        assertEquals(1, graph.count("forbidden:"))
    }
}

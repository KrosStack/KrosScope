package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.SymbolFlag
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FlowQueryBudgetTest {
    @Test
    fun `a starter is classified by its own source set without a test query`() {
        val world = chain()
        val caller = world.world.symbols.values.single { it.name == "caller" }
        val sourceSet = SourceSetId("alpha//:app@test")
        world.world.symbols[caller.id] = caller.copy(scope = Scope(sourceSet = sourceSet))
        val incoming = world.world.relationships.first()
        world.world.relationships[0] = incoming.copy(scope = Scope(sourceSet = sourceSet))
        world.world.sourceSets += SourceSet(
            sourceSet,
            ModuleId("alpha//:app"),
            "test",
            SourceSetRole.UNIT_TEST,
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            EvidenceClass.BUILD_MODEL,
            Certainty.EXACT,
        )
        val root = world.world.symbols.values.single { it.name == "root" }.id
        val graph = FlowGraph(world.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(root.value)) as FlowResult.Built).flow
        assertEquals(1, flow.counts.testStarters)
        assertEquals(3, flow.boxes.size)
        assertEquals(0, graph.log.count { it.startsWith("symbol:${caller.id.value}") })
        assertTrue(graph.log.filter { it.startsWith("symbols:") }.none { it.contains("flag=TEST") })
    }

    @Test
    fun `unrelated test symbols cost no reads and cannot starve starters or downstream calls`() {
        val world = chain()
        val baseline = readChain(world)
        repeat(1_500) { index ->
            val id = world.function("test$index")
            val symbol = world.world.symbols.getValue(id)
            world.world.symbols[id] = symbol.copy(flags = setOf(SymbolFlag.TEST))
        }
        assertEquals(baseline, readChain(world))
    }

    @Test
    fun `unrelated declarations in starter files cost no reads`() {
        val world = chain()
        val baseline = readChain(world)
        val caller = world.world.symbols.values.single { it.name == "caller" }
        repeat(2_000) { index ->
            val id = world.function("unrelated$index")
            val symbol = world.world.symbols.getValue(id)
            world.world.symbols[id] = symbol.copy(declaration = caller.declaration)
        }
        assertEquals(baseline, readChain(world))
    }

    private fun chain(): FlowWorld {
        val world = FlowWorld()
        val nodes = listOf("caller", "root", "child", "tail").map { world.function(it) }
        nodes.zipWithNext().forEach { (from, to) -> world.call(from, to) }
        return world
    }

    private fun readChain(world: FlowWorld): Int {
        val root = world.world.symbols.values.single { it.name == "root" }.id
        val graph = FlowGraph(world.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(root.value)) as FlowResult.Built).flow
        assertFalse(flow.counts.isCutByReadLimit)
        assertEquals(setOf("caller", "root", "child", "tail"), flow.boxes.map { it.name }.toSet())
        assertTrue(flow.boxes.single { it.name == "caller" }.isStarter)
        assertEquals(0, flow.counts.testStarters)
        assertTrue(graph.log.size < 20)
        return graph.log.size
    }
}

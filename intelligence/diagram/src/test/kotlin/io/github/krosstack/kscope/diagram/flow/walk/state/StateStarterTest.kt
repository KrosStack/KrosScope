package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

internal class StateStarterTest {
    @Test
    fun `constructor reads draw state from the owning type starter`() {
        val world = constructorWorld()
        val property = world.property("state", 2)
        world.fixture.call(property, world.read)
        assertState(world, listOf(property), world.request)
    }

    @Test
    fun `two constructors sharing the last starter slot retain both property reads`() {
        val world = constructorWorld()
        val first = world.property("first", 2)
        val second = world.fixture.world.property("second", world.screen)
        val constructor = world.fixture.function("initializeAgain", world.screen)
        makeConstructor(world, constructor, "java.constructor")
        world.fixture.call(constructor, world.root)
        world.fixture.step(constructor, second, RelationKind.REFERENCES, "read", 3)
        world.fixture.call(first, world.read)
        world.fixture.call(second, world.read)
        assertState(world, listOf(first, second), world.request.copy(starters = 1))
    }

    @Test
    fun `function starter reads keep their function arrow and cached outgoing read`() {
        val world = StateWorld()
        val property = world.property("state", 2)
        world.fixture.call(property, world.read)
        val graph = FlowGraph(world.fixture.world)
        val flow = (FlowBuilder(graph).build(world.request) as FlowResult.Built).flow
        val starter = flow.boxes.single { it.isStarter }
        assertEquals(world.starter.value, starter.symbol)
        assertEquals(1, flow.counts.stateProperties)
        assertEquals(starter.key, assertNotNull(flow.state).arrows.single { it.how == FlowStepKind.READS }.from)
        assertEquals(1, graph.count("outgoing:${world.starter.value}"))
    }

    @Test
    fun `constructor state is invariant under reader row permutations`() {
        val world = constructorWorld()
        world.fixture.call(world.property("state", 2), world.read)
        val flows = (0..2).map { world.fixture.flow(world.root, it, world.request) }
        assertEquals(1, flows.distinct().size)
        assertEquals(1, flows.first().counts.stateProperties)
    }

    @Test
    fun `initializer reads use the owning type without reading its outgoing links`() {
        val world = constructorWorld()
        makeConstructor(world, world.starter, "kotlin.initializer")
        world.fixture.call(world.property("state", 2), world.read)
        val graph = FlowGraph(world.fixture.world)
        val flow = (FlowBuilder(graph).build(world.request) as FlowResult.Built).flow
        assertEquals(1, flow.counts.stateProperties)
        assertEquals(1, graph.count("outgoing:${world.starter.value}"))
        assertEquals(0, graph.log.count { it == "outgoing:${world.screen.value}" })
    }

    private fun constructorWorld(): StateWorld {
        val world = StateWorld()
        makeConstructor(world, world.starter, "kotlin.constructor")
        return world
    }

    private fun makeConstructor(world: StateWorld, id: SymbolId, kind: String) {
        val symbol = world.fixture.world.symbols.getValue(id)
        world.fixture.world.symbols[id] = symbol.copy(kind = SymbolKind(kind, symbol.kind.category))
    }

    private fun assertState(world: StateWorld, properties: List<SymbolId>, request: FlowRequest) {
        val flow = world.fixture.flow(world.root, request = request)
        val starter = flow.boxes.single { it.isStarter }
        val state = assertNotNull(flow.state)
        val keys = state.boxes.associate { it.symbol to it.key }
        assertEquals(world.screen.value, starter.symbol)
        assertEquals(properties.size, flow.counts.stateProperties)
        val reads = state.arrows.filter { it.how == FlowStepKind.READS && it.from == starter.key }
        assertEquals(properties.map { keys.getValue(it.value) }, reads.map { it.to })
        assertEquals(0, flow.counts.moreStarters)
        assertFalse(flow.counts.isCutByReadLimit)
    }
}

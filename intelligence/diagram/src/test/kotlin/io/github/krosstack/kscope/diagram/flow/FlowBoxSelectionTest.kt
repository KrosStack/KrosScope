package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.StarterFlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.starter.StarterHubWorld
import io.github.krosstack.kscope.diagram.flow.walk.state.StateWorld
import io.github.krosstack.kscope.diagram.flow.walk.type.TypeAggregationWorld
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class FlowBoxSelectionTest {
    @Test
    fun `every declaration kind drawn by the fixtures offers a flow`() {
        val symbols = contractBoxes() + starterBoxes() + stateBoxes() + typeBoxes() + declarationBoxes()
        val kinds = symbols.map { it.kind.id }.toSet()
        assertTrue(
            kinds.containsAll(
                listOf(
                    "kotlin.class",
                    "kotlin.function",
                    "kotlin.property",
                    "jni.function",
                    "jni.native-function",
                    "ktor.route",
                    "openapi.operation",
                ),
            ),
            kinds.toString(),
        )
        symbols.forEach { assertNotNull(flowKind(it), it.id.value) }
    }

    private fun contractBoxes(): List<Symbol> {
        val world = FlowContractWorld()
        return listOf(world.external, world.contract, world.native, world.operation, world.route, world.generated)
            .flatMap { drawn(world.fixture, it) }
    }

    private fun starterBoxes(): List<Symbol> {
        val called = StarterFlowWorld()
        called.called()
        val passed = StarterFlowWorld()
        passed.passed()
        val hub = StarterHubWorld()
        return drawn(called.fixture, called.root) + drawn(passed.fixture, passed.root) + drawn(hub.fixture, hub.root)
    }

    private fun stateBoxes(): List<Symbol> {
        val world = StateWorld()
        world.sharedProperty()
        return drawn(world.fixture, world.root, world.request)
    }

    private fun typeBoxes(): List<Symbol> {
        val starter = TypeAggregationWorld()
        val repeated = TypeAggregationWorld()
        val passed = TypeAggregationWorld()
        return drawn(starter.fixture, starter.root, starter.downstreamStarter()) +
            drawn(repeated.fixture, repeated.root, repeated.repeatedFacts()) +
            drawn(passed.fixture, passed.root, passed.passedStarter())
    }

    private fun drawn(world: FlowWorld, root: SymbolId, request: FlowRequest = FlowRequest(root.value)): List<Symbol> {
        val flow = world.flow(root, request = request)
        return (flow.boxes + flow.state?.boxes.orEmpty()).mapNotNull { it.symbol }
            .map { world.world.symbols.getValue(SymbolId(it)) }
    }

    private fun declarationBoxes(): List<Symbol> {
        val world = FlowWorld()
        val owner = world.type("Screen")
        val root = world.function("start", owner)
        val constructor = world.function("initialize", owner)
        val parameter = world.function("parameter")
        val original = world.world.symbols.getValue(constructor)
        world.world.symbols[constructor] = original.copy(kind = SymbolKind("java.constructor", SymbolCategory.CALLABLE))
        val target = world.world.symbols.getValue(parameter)
        world.world.symbols[parameter] = target.copy(kind = SymbolKind("kotlin.parameter", SymbolCategory.VARIABLE))
        world.call(constructor, root)
        world.call(root, parameter)
        world.depthShortcut(root)
        return world.world.symbols.values.filter { flowKind(it) != null }.flatMap { drawn(world, it.id) }
    }
}

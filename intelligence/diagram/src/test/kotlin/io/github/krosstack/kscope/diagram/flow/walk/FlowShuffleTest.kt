package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.state.StateWorld
import io.github.krosstack.kscope.diagram.flow.walk.type.TypeAggregationWorld
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class FlowShuffleTest {
    @Test
    fun `type starter depths and overlapping counts are invariant under reader row permutations`() {
        val starter = TypeAggregationWorld()
        assertStable(starter.fixture, starter.root, starter.downstreamStarter())
        val repeated = TypeAggregationWorld()
        assertStable(repeated.fixture, repeated.root, repeated.repeatedFacts())
        val passed = TypeAggregationWorld()
        assertStable(passed.fixture, passed.root, passed.passedStarter())
    }

    @Test
    fun `shared property readers are invariant under reader row permutations`() {
        val world = StateWorld()
        world.sharedProperty()
        assertStable(world.fixture, world.root, world.request)
    }

    @Test
    fun `late shorter routes are invariant under reader row permutations`() {
        val world = FlowWorld()
        val root = world.function("root")
        world.depthShortcut(root)
        assertStable(world, root, FlowRequest(root.value, depth = 3))
    }

    @Test
    fun `whole declaration flows are invariant under reader row permutations`() {
        val world = FlowWorld()
        val root = world.function("start")
        val callback = world.function("callback")
        val caller = world.function("caller", module = "other")
        world.step(root, callback, RelationKind.REFERENCES, "callable-reference")
        world.call(root, caller, 2)
        world.call(caller, callback)
        world.world.unresolvedCall(callback, 4)
        world.world.notAnalysedCall(callback, 3)
        world.call(world.function("starter"), root)
        assertStable(world, root, FlowRequest(root.value))
    }

    @Test
    fun `implementation flows are invariant under reader row permutations`() {
        val world = FlowWorld()
        val root = world.function("load", world.type("Contract", kind = "kotlin.interface"))
        repeat(3) {
            val implementation = world.function("load", world.type("Real$it", module = "storage"))
            world.step(implementation, root, RelationKind.OVERRIDES)
            world.call(implementation, world.function("end$it"))
        }
        assertStable(world, root, FlowRequest(root.value))
    }

    @Test
    fun `state flows are invariant under reader row permutations`() {
        val world = StateWorld()
        repeat(8) { world.fixture.call(world.property("state$it", it + 1), world.read) }
        assertStable(world.fixture, world.root, world.request)
    }

    @Test
    fun `type flows are invariant under reader row permutations`() {
        val world = FlowWorld()
        val root = world.type("Model")
        repeat(3) { index ->
            val member = world.function("action$index", root, line = index + 1)
            world.call(member, world.function("effect$index", world.type("Store$index")))
        }
        assertStable(world, root, FlowRequest(root.value))
    }

    @Test
    fun `downstream starter expansion is invariant under reader row permutations`() {
        val world = StarterFlowWorld()
        world.called()
        assertStable(world.fixture, world.root, FlowRequest(world.root.value))
    }

    @Test
    fun `passed starter activation is invariant under reader row permutations`() {
        val world = StarterFlowWorld()
        world.passed()
        assertStable(world.fixture, world.root, FlowRequest(world.root.value))
    }

    @Test
    fun `downstream starter depth is invariant under reader row permutations`() {
        val world = StarterFlowWorld()
        world.called()
        assertStable(world.fixture, world.root, world.limited())
    }

    private fun assertStable(world: FlowWorld, root: SymbolId, request: FlowRequest) {
        val flows = (0..2).map { world.flow(root, it, request) }
        assertEquals(1, flows.distinct().size)
    }
}

package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowContractSelectionTest {
    @Test
    fun `native selection has its JNI starter and the contract has its external starter`() {
        val world = FlowContractWorld()
        world.fixture.world.unresolvedCall(world.native, 4)
        val native = world.fixture.flow(world.native)
        assertEquals(world.native.value, native.boxes.single { it.isSelected }.symbol)
        assertEquals(listOf(world.contract.value), native.boxes.filter { it.isStarter }.map { it.symbol })
        assertEquals(FlowStepKind.NATIVE, native.arrows.single().how)
        assertEquals(listOf("missing"), native.boxes.single { it.isSelected }.outside)
        val contract = world.fixture.flow(world.contract)
        assertTrue(contract.boxes.any { it.symbol == world.native.value })
        assertEquals(listOf(world.external.value), contract.boxes.filter { it.isStarter }.map { it.symbol })
        assertTrue(contract.arrows.any { it.how == FlowStepKind.FROM })
    }

    @Test
    fun `route selection follows calls and bindings and keeps its operation starter and outside names`() {
        val world = FlowContractWorld()
        val bound = world.library()
        world.fixture.step(world.route, bound, RelationKind.BINDS, "native-library")
        world.fixture.world.unresolvedCall(world.route, 3)
        val flow = world.fixture.flow(world.route)
        assertEquals(setOf(world.route, world.handler, bound, world.operation), symbols(flow))
        assertEquals(listOf(world.operation.value), flow.boxes.filter { it.isStarter }.map { it.symbol })
        assertEquals(listOf("missing"), flow.boxes.single { it.isSelected }.outside)
        assertEquals(
            setOf(FlowStepKind.CALLS, FlowStepKind.LOADS, FlowStepKind.SERVES),
            flow.arrows.map { it.how }.toSet(),
        )
    }

    @Test
    fun `operation selection follows its serving route and generated code`() {
        val world = FlowContractWorld()
        val caller = world.fixture.function("consumer")
        world.fixture.call(caller, world.operation)
        world.fixture.world.unresolvedCall(world.operation, 3)
        val flow = world.fixture.flow(world.operation)
        assertEquals(setOf(world.operation, world.route, world.generated, world.handler, caller), symbols(flow))
        assertEquals(listOf(caller.value), flow.boxes.filter { it.isStarter }.map { it.symbol })
        assertEquals(FlowKind.DECLARATION, flow.kind)
        assertEquals(listOf("missing"), flow.boxes.single { it.isSelected }.outside)
        assertTrue(flow.arrows.any { it.how == FlowStepKind.SERVES })
        assertTrue(flow.arrows.any { it.how == FlowStepKind.GENERATES })
        assertTrue(flow.order.any { it.outside == listOf("missing") })
    }

    private fun symbols(flow: Flow): Set<SymbolId> = flow.boxes.mapNotNull { it.symbol?.let(::SymbolId) }.toSet()
}

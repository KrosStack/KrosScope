package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class GeneratedFlowTest {
    @Test
    fun `generated declarations lead back to their spec and the route serving it`() {
        val world = FlowContractWorld()
        val flow = world.fixture.flow(world.generated)
        assertEquals(listOf(FlowStepKind.FROM, FlowStepKind.SERVES, FlowStepKind.CALLS), flow.arrows.map { it.how })
        assertEquals(":api", flow.bands[flow.boxes.first().band].label)
    }

    @Test
    fun `external functions reach native definitions through their generated JNI contract`() {
        val world = FlowContractWorld()
        val flow = world.fixture.flow(world.external)
        assertEquals(listOf(FlowStepKind.GENERATES, FlowStepKind.NATIVE), flow.arrows.map { it.how })
        assertEquals(3, flow.boxes.size)
    }

    @Test
    fun `a declaration without a file uses the module embedded in its id`() {
        val world = FlowWorld()
        val root = world.function("generated", module = "codegen")
        val symbol = world.world.symbols.getValue(root)
        world.world.symbols[root] = symbol.copy(declaration = null)
        val flow = world.flow(root)
        assertEquals(":codegen", flow.bands.single().label)
        assertTrue(flow.boxes.single().isSelected)
    }
}

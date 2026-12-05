package io.github.krosstack.kscope.diagram.flow.walk.steps

import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.diagram.flow.walk.DeclarationWalk
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.StepReader
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class ProducerStepsTest {
    @Test
    fun `JVM library loads keep their target arrow box and count`() {
        for (kind in listOf("cmake.library", "cargo.library", "ndk.library")) {
            val world = FlowContractWorld()
            val library = world.library(kind)
            val root = world.load(library)
            for (mix in 0..2) {
                val flow = world.fixture.flow(root, mix)
                val target = flow.boxes.single { it.symbol == library.value }
                assertEquals(2, flow.counts.boxes)
                assertEquals(flow.root, flow.arrows.single().from)
                assertEquals(target.key, flow.arrows.single().to)
                assertEquals(FlowStepKind.LOADS, flow.arrows.single().how)
                assertEquals(0, flow.boxes.sumOf { it.moreCalls })
            }
        }
    }

    @Test
    fun `every step kind retains every producer shaped target as a box with a flow`() {
        val world = ProducerStepsWorld()
        for (mix in 0..2) {
            val reader = FlowReader(FlowGraph(world.fixture.world, mix))
            val places = FlowPlaces(reader)
            val request = FlowRequest(world.root.value)
            val walk = DeclarationWalk(reader, StepReader(reader, places), places, request)
            val graph = walk.walkState(world.fixture.world.symbols.getValue(world.root))
            val symbols = graph.boxes.associate { it.box.key to it.declaration.id }
            val targets = graph.arrows.filter { it.arrow.from == graph.root }.groupBy { it.arrow.how }
                .mapValues { (_, arrows) -> arrows.map { symbols.getValue(it.arrow.to) }.toSet() }
            assertEquals(FlowStepKind.entries.toSet(), world.targets.keys)
            assertEquals(world.targets, targets)
            assertEquals(graph.boxes.size, graph.counts.boxes)
            graph.boxes.forEach { assertNotNull(flowKind(it.declaration), it.declaration.kind.id) }
        }
    }

    @Test
    fun `native libraries can be selected as single box flows`() {
        val world = ProducerStepsWorld()
        for (library in world.targets.getValue(FlowStepKind.LOADS)) {
            val flow = world.fixture.flow(library, request = FlowRequest(library.value, starters = 0))
            assertEquals(FlowKind.DECLARATION, flow.kind)
            assertEquals(library.value, flow.boxes.single().symbol)
            assertEquals(1, flow.counts.boxes)
        }
    }
}

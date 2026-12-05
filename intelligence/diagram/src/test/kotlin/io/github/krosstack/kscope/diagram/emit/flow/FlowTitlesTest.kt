package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertTrue

internal class FlowTitlesTest {
    @Test
    fun `a capped title states boxes and calls not drawn in both formats`() {
        val world = FlowWorld()
        val root = world.function("start")
        world.call(root, world.function("first"))
        world.call(root, world.function("second"), 2)
        val flow = world.flow(root, request = FlowRequest(root.value, boxes = 1))
        val ending = ": 1 box, 2 calls not drawn"
        assertTrue(ending in FlowMermaid.render(flow))
        assertTrue(ending in SequenceMermaid.render(flow))
        assertTrue(ending in FlowDot.render(flow))
    }

    @Test
    fun `a depth cut title counts calls beyond the depth`() {
        val world = FlowWorld()
        val root = world.function("start")
        val next = world.function("next")
        world.call(root, next)
        world.call(next, world.function("last"))
        val flow = world.flow(root, request = FlowRequest(root.value, depth = 1))
        assertTrue(": 2 boxes, 1 call not drawn" in FlowMermaid.render(flow))
        assertTrue("+1 call" in FlowMermaid.render(flow))
    }

    @Test
    fun `a read limited title states exhaustion without inventing a call count`() {
        val world = FlowWorld()
        val root = world.function("start")
        val next = world.function("next")
        world.call(root, next)
        world.call(next, world.function("last"))
        val flow = (FlowBuilder(FlowGraph(world.world), 6).build(FlowRequest(root.value)) as FlowResult.Built).flow
        val title = FlowMermaid.render(flow).lineSequence().first { it.startsWith("title:") }
        assertTrue("the read limit ended the walk" in title)
        assertTrue("calls not drawn" !in title)
        assertTrue("%% the read limit ended the walk\n" in SequenceMermaid.render(flow))
    }

    @Test
    fun `a cap that removes only an incoming starter still appears in the title`() {
        val world = FlowWorld()
        val root = world.function("start")
        world.call(world.function("caller"), root)
        val flow = world.flow(root, request = FlowRequest(root.value, boxes = 1))
        assertTrue(": 1 box, 1 starter not drawn" in FlowMermaid.render(flow))
    }

    @Test
    fun `both title forms describe call and starter cuts in singular and plural`() {
        listOf(1, 2).forEach { count ->
            val original = FlowFixture.function()
            val flow = original.copy(
                boxes = original.boxes.take(count).map { it.copy(moreCalls = 0) }.mapIndexed { index, box ->
                    if (index == 0) box.copy(moreCalls = count) else box
                },
                arrows = emptyList(),
                order = emptyList(),
                counts = FlowCounts(count, moreStarters = count),
            )
            val ending = if (count == 1) {
                ": 1 box, 1 call not drawn, 1 starter not drawn"
            } else {
                ": 2 boxes, 2 calls not drawn, 2 starters not drawn"
            }
            assertTrue("Flow of ForYouViewModel.updateTopicSelection$ending" in FlowMermaid.render(flow))
            assertTrue("Sequence of ForYouViewModel.updateTopicSelection$ending" in SequenceMermaid.render(flow))
            assertTrue(ending in FlowDot.render(flow))
        }
    }
}

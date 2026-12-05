package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class FlowReadingCutsTest {
    @Test
    fun `type title names the class and counts its unwalked member functions`() {
        val flow = FlowFixture.type()

        assertEquals("Flow of the class ForYouViewModel", FlowReading.title(flow))
        assertEquals(listOf("2 member functions not walked"), FlowReading.counts(flow))
    }

    @Test
    fun `cap title counts calls that the visible root cannot draw`() {
        val world = FlowWorld()
        val root = world.function("start")
        world.call(root, world.function("first"))
        world.call(root, world.function("second"), 2)
        val flow = world.flow(root, request = FlowRequest(root.value, boxes = 1))

        assertEquals("Flow of start.kt.start: 1 box, 2 calls not drawn", FlowReading.title(flow))
        assertEquals("Sequence of start.kt.start: 1 box, 2 calls not drawn", SequenceReading.read(flow).title)
        assertEquals(listOf("2 calls not drawn"), FlowReading.counts(flow))
    }

    @Test
    fun `depth title counts the call after the last drawn level`() {
        val world = FlowWorld()
        val root = world.function("start")
        val next = world.function("next")
        world.call(root, next)
        world.call(next, world.function("last"))
        val flow = world.flow(root, request = FlowRequest(root.value, depth = 1))

        assertEquals("Flow of start.kt.start: 2 boxes, 1 call not drawn", FlowReading.title(flow))
        assertEquals("Sequence of start.kt.start: 2 boxes, 1 call not drawn", SequenceReading.read(flow).title)
        assertEquals(listOf("1 call not drawn"), FlowReading.counts(flow))
    }

    @Test
    fun `read limit title states exhaustion without inventing unread calls`() {
        val world = FlowWorld()
        val root = world.function("start")
        val next = world.function("next")
        world.call(root, next)
        world.call(next, world.function("last"))
        val flow = (FlowBuilder(FlowGraph(world.world), 6).build(FlowRequest(root.value)) as FlowResult.Built).flow

        assertEquals("Flow of start.kt.start: 2 boxes, the read limit ended the walk", FlowReading.title(flow))
        assertEquals(
            "Sequence of start.kt.start: 2 boxes, the read limit ended the walk",
            SequenceReading.read(flow).title,
        )
        assertEquals(listOf("the read limit ended the walk"), FlowReading.counts(flow))
    }
}

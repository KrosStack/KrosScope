package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.RelationKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class DeclarationWalkTest {
    @Test
    fun `a shorter route reopens depth cuts and propagates distances to descendants`() {
        val world = FlowWorld()
        val root = world.function("root")
        val nodes = world.depthShortcut(root)
        for (depth in listOf(3, null)) {
            val flow = world.flow(root, request = FlowRequest(root.value, depth = depth))
            assertEquals(7, flow.boxes.size)
            assertEquals(2, flow.boxes.single { it.symbol == nodes.getValue("d").value }.depth)
            assertEquals(3, flow.boxes.single { it.symbol == nodes.getValue("e").value }.depth)
            assertEquals(0, flow.boxes.sumOf { it.moreCalls })
        }
    }

    @Test
    fun `a chain crosses three module bands in execution order`() {
        val world = FlowWorld()
        val root = world.function("start", module = "ui")
        val middle = world.function("save", module = "domain")
        val last = world.function("write", module = "storage")
        world.call(root, middle)
        world.call(middle, last)
        val flow = world.flow(root)
        assertEquals(listOf(":ui", ":domain", ":storage"), flow.bands.map { it.label })
        assertEquals(listOf("start", "save", "write"), flow.boxes.map { it.name })
        assertEquals(listOf(0, 1, 2), flow.boxes.map { it.band })
        assertEquals(listOf(0, 0, 0), flow.boxes.map { it.row })
        assertEquals(listOf("b1", "b2"), flow.order.map { it.to })
        assertEquals(listOf(1, 2), flow.order.map { it.depth })
        assertEquals(2, flow.arrows.size)
    }

    @Test
    fun `a callback is drawn without following its calls`() {
        val world = FlowWorld()
        val root = world.function("start")
        val callback = world.function("callback")
        val hidden = world.function("hidden")
        world.step(root, callback, RelationKind.REFERENCES, "callable-reference")
        world.call(callback, hidden)
        val flow = world.flow(root)
        assertEquals(2, flow.boxes.size)
        assertTrue(flow.boxes.last().isPassedOn)
        assertEquals(FlowStepKind.PASSES, flow.arrows.single().how)
    }

    @Test
    fun `a callback later reached by a call is followed regardless of row order`() {
        val world = FlowWorld()
        val root = world.function("start")
        val callback = world.function("callback")
        val caller = world.function("caller")
        val end = world.function("end")
        world.step(root, callback, RelationKind.REFERENCES, "callable-reference")
        world.call(root, caller, 2)
        world.call(caller, callback)
        world.call(callback, end)
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            assertEquals(4, flow.boxes.size)
            assertFalse(flow.boxes.single { it.symbol == callback.value }.isPassedOn)
        }
    }

    @Test
    fun `same band calls occupy descending rows`() {
        val world = FlowWorld()
        val root = world.function("start")
        val end = world.function("end")
        world.call(root, end)
        assertEquals(listOf(0, 1), world.flow(root).boxes.map { it.row })
    }

    @Test
    fun `an index without links is a valid one box flow`() {
        val world = FlowWorld()
        val root = world.function("alone")
        val flow = world.flow(root)
        assertEquals(1, flow.boxes.size)
        assertEquals(flow.root, flow.boxes.single().key)
        assertTrue(flow.boxes.single().isSelected)
        assertTrue(flow.order.isEmpty())
    }
}

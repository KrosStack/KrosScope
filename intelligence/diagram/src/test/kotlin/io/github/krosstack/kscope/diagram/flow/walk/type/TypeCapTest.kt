package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class TypeCapTest {
    @Test
    fun `one omitted type arrow counts all calls from separate member declarations`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val store = world.type("Store")
        val read = world.function("read", store)
        val write = world.function("write", store)
        repeat(2) { index ->
            val member = world.function("member$index", root, line = index + 1)
            world.call(member, read)
            world.call(member, write, 2)
        }
        val full = world.flow(root)
        assertEquals(1, full.arrows.size)
        val cut = world.flow(root, request = FlowRequest(root.value, boxes = 1))
        assertEquals(listOf(root.value), cut.boxes.map { it.symbol })
        assertEquals(4, cut.boxes.single().moreCalls)
        assertEquals(1, cut.counts.boxes)
        assertTrue(cut.arrows.isEmpty())
    }

    @Test
    fun `one omitted starter type counts every declaration that started the flow`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("save", root)
        val screen = world.type("Screen")
        world.call(world.function("first", screen), member)
        world.call(world.function("second", screen), member)
        assertEquals(1, world.flow(root).boxes.count { it.isStarter })
        val cut = world.flow(root, request = FlowRequest(root.value, boxes = 1))
        assertEquals(1, cut.boxes.size)
        assertEquals(2, cut.counts.moreStarters)
        assertTrue(cut.boxes.none { it.isStarter })
    }
}

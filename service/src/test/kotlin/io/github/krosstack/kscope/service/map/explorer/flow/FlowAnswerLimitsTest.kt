package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.emit.flow.FlowReading
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FlowAnswerLimitsTest {
    @Test
    fun `default walk draws four starters and preserves whole depth and computed grid positions`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        var tail = root
        repeat(6) {
            val next = world.symbol(":app", "step$it")
            world.link(tail, next)
            tail = next
        }
        repeat(6) { world.link(world.symbol(":app", "starter$it"), root) }
        val map = world.map()
        val builder = DiagramBuilder(SnapshotGraph(map.explorer))
        val flow = (builder.flow(FlowRequest(root.id.value)) as FlowResult.Built).flow
        val answer = assertNotNull(map.explorerFlow("f:repo//app/main/start.kt", root.id.value))

        assertEquals(11, answer.boxes.size)
        assertEquals(
            listOf("starter0", "starter1", "starter2", "starter3"),
            answer.boxes.filter { it.isStarter }.map { it.name },
        )
        assertEquals(6, answer.boxes.single { it.symbol == tail.id.value }.depth)
        assertEquals(FlowReading.title(flow), answer.title)
        assertEquals(listOf("2 starters not drawn"), answer.notes)
        assertEquals(flow.boxes.map { it.key }, answer.boxes.map { it.key })
        assertEquals(
            flow.boxes.map { Triple(it.band, it.row, it.depth) },
            answer.boxes.map { Triple(it.band, it.row, it.depth) },
        )
        assertEquals(flow.arrows.map { it.from to it.to }, answer.arrows.map { it.from to it.to })
    }
}

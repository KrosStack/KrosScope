package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FlowStateArrowsTest {
    @Test
    fun `state switch is offered when returning state adds arrows between boxes already drawn`() {
        val fixture = FlowAnswersFixture()
        fixture.world.link(fixture.root, fixture.state, RelationKind.REFERENCES)
        fixture.world.links[fixture.world.links.lastIndex] =
            fixture.world.links.last().copy(subKind = "callable-reference")
        fixture.world.link(fixture.root, fixture.read)
        val map = fixture.world.map()
        val node = fixture.node(fixture.root)
        val plain = assertNotNull(map.explorerFlow(node, fixture.root.id.value))
        val state = assertNotNull(map.explorerFlowWithState(node, fixture.root.id.value))

        assertEquals(plain.boxes.map { it.key }, state.boxes.map { it.key })
        assertEquals(2, state.arrows.size - plain.arrows.size)
        assertEquals(1, state.arrows.count { it.kind == FlowStepKind.READS })
        assertEquals(listOf(ExplorerChip("state", "+2 state arrows")), plain.chips)
        assertEquals(plain.chips, state.chips)
    }
}

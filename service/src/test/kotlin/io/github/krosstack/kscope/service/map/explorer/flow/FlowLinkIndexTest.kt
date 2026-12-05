package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.edges.EdgeTable
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FlowLinkIndexTest {
    @Test
    fun `flow and sequence share one lazy edge pass across readers and declaration links in a snapshot`() {
        val fixture = FlowAnswersFixture()
        val original = fixture.world.map()
        val data = original.explorer.data
        val edges = data.edges
        val counted = object : AbstractList<Relationship>() {
            var passes = 0
            override val size: Int get() = edges.relationships.size

            override fun get(index: Int): Relationship = edges.relationships[index]

            override fun iterator(): Iterator<Relationship> {
                passes++
                return edges.relationships.iterator()
            }
        }
        val snapshot = WorkspaceMap(
            original.overview,
            data.copy(edges = EdgeTable(counted, edges.fromNodes, edges.toNodes)),
        )
        val node = fixture.node(fixture.root)
        assertEquals(fixture.world.symbols.size, snapshot.explorer.declarations.all.size)
        assertEquals(0, counted.passes)
        val first = assertNotNull(snapshot.explorerFlow(node, fixture.root.id.value))
        assertEquals(1, counted.passes)
        assertEquals(first, snapshot.explorerFlow(node, fixture.root.id.value))
        assertNotNull(snapshot.explorerFlowWithState(node, fixture.root.id.value))
        assertNotNull(snapshot.explorerSequence(node, fixture.root.id.value))
        snapshot.explorer.links.outgoing(setOf(fixture.root.id.value)).toList()
        snapshot.explorer.links.incoming(setOf(fixture.root.id.value)).toList()
        assertEquals(1, counted.passes)
    }
}

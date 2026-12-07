package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.ScanLevel
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeclaredDependencyRowsTest {
    @Test
    fun `declared dependencies without uses remain rows without tags at every index level`() {
        val world = RelationsWorld()
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(world.modules.getValue(":one").id),
            RelationKind.DEPENDS_ON,
        ).copy(evidenceClass = EvidenceClass.BUILD_MODEL, attributes = mapOf("configuration" to "implementation"))
        (ScanLevel.wireNames + listOf(null, "unknown")).forEach { level ->
            val map = WorkspaceMapBuilder(world.facts().copy(level = level)).build()
            val outgoing = checkNotNull(map.explorerUses("m:repo//:app")).uses
            val incoming = checkNotNull(map.explorerUses("m:repo//:one")).usedBy

            listOf(outgoing to "m:repo//:one", incoming to "m:repo//:app").forEach { (side, peer) ->
                assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size }, level)
                assertTrue(side.tests.isEmpty(), level)
                val row = side.groups.single().rows.single()
                assertEquals(peer, row.node, level)
                assertTrue(row.counts.isEmpty(), level)
                assertTrue(row.tags.isEmpty(), level)
            }
        }
    }
}

package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals

class ProductionPathsTest {
    @Test
    fun `production entries preserve the path and its weakest edge`() {
        val world = RelationsWorld()
        val app = NodeRef.OfModule(world.modules.getValue(":app").id)
        val one = NodeRef.OfSourceSet(world.main.getValue(":one").id)
        val two = NodeRef.OfModule(world.modules.getValue(":two").id)
        val first = edge(two, app, RelationKind.DEPENDS_ON, Certainty.HEURISTIC).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "implementation"),
        )
        val second = edge(one, two, RelationKind.DEPENDS_ON).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "implementation"),
        )
        val test = edge(one, app, RelationKind.DEPENDS_ON).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "testImplementation"),
        )
        world.links += listOf(first, second, test)

        val entry = world.map().explorer.productionDependencies.entries(listOf(app)).getValue(one)

        assertEquals(2, entry.distance)
        assertEquals("heuristic", entry.certainty)
        assertEquals(listOf(first, second), entry.path)
    }
}

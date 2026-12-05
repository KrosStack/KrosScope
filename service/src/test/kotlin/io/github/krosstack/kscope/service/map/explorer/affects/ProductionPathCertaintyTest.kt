package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ProductionPathCertaintyTest {
    @Test
    fun `a heuristic production route keeps its certainty when an exact test route is shorter`() {
        val world = RelationsWorld()
        val app = NodeRef.OfModule(world.modules.getValue(":app").id)
        val one = NodeRef.OfModule(world.modules.getValue(":one").id)
        val two = NodeRef.OfModule(world.modules.getValue(":two").id)
        world.links += edge(one, app, RelationKind.DEPENDS_ON).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "testImplementation"),
        )
        world.links += edge(one, two, RelationKind.DEPENDS_ON, Certainty.HEURISTIC).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "implementation"),
        )
        world.links += edge(two, app, RelationKind.DEPENDS_ON).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "implementation"),
        )
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "m:repo//:app", null))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)
        assertEquals("exact", result.affected.single { it.node == one }.certainty)
        assertEquals(1, result.affected.single { it.node == one }.distance)

        val answer = assertNotNull(AffectsAnswer(index, selection).of(result))
        val group = answer.groups.single { it.module == ":one" }

        assertEquals("2 steps", group.steps)
        assertEquals(listOf("heuristic"), group.tags.map { it.tag })
        assertEquals(emptyList(), answer.tests)
    }
}

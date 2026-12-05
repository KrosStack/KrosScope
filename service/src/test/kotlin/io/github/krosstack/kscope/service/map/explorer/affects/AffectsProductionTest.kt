package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Checks production reachability independently of the first path kept by the impact engine. */
class AffectsProductionTest {
    private val world = RelationsWorld()

    @Test
    fun `a longer production path overrides the shortest test path with its production distance`() {
        world.links += dependency(module(":one"), module(":app"), "testImplementation")
        world.links += dependency(module(":one"), module(":two"), "implementation")
        world.links += dependency(module(":two"), module(":app"), "implementation")
        val answer = answer()

        assertEquals(listOf(":two", ":one"), answer.groups.map { it.module })
        assertEquals(listOf("1 step", "2 steps"), answer.groups.map { it.steps })
        assertEquals(emptyList(), answer.tests)
    }

    @Test
    fun `a longer production source set path overrides the shortest test path`() {
        val main = NodeRef.OfSourceSet(world.main.getValue(":one").id)
        world.links += dependency(main, module(":app"), "testImplementation")
        world.links += dependency(main, module(":two"), "implementation")
        world.links += dependency(module(":two"), module(":app"), "implementation")
        val answer = answer()

        assertEquals(listOf(":two", ":one"), answer.groups.map { it.module })
        assertEquals(listOf("1 step", "2 steps"), answer.groups.map { it.steps })
        assertEquals(emptyList(), answer.tests)
    }

    @Test
    fun `a chain through a test source set is not a production path`() {
        val tests = NodeRef.OfSourceSet(world.tests.getValue(":one").id)
        world.links += dependency(tests, module(":app"), "implementation")
        world.links += dependency(module(":two"), tests, "implementation")
        val answer = answer()

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one", ":two"), answer.tests.map { it.module })
        assertEquals(listOf("1 step", "2 steps"), answer.tests.map { it.steps })
    }

    @Test
    fun `production cycles end at the shortest production distances`() {
        world.links += dependency(module(":one"), module(":app"), "implementation")
        world.links += dependency(module(":two"), module(":one"), "implementation")
        world.links += dependency(module(":one"), module(":two"), "implementation")
        val answer = answer()

        assertEquals(listOf(":one", ":two"), answer.groups.map { it.module })
        assertEquals(listOf("1 step", "2 steps"), answer.groups.map { it.steps })
        assertEquals(emptyList(), answer.tests)
    }

    @Test
    fun `a production source set root starts the dependency walk`() {
        val root = NodeRef.OfSourceSet(world.main.getValue(":app").id)
        world.links += dependency(module(":one"), root, "implementation")
        val distances = world.map().explorer.productionDependencies.distances(listOf(root))

        assertEquals(mapOf(root to 0, module(":one") to 1), distances)
    }

    @Test
    fun `production distance uses the certainty of the production path`() {
        world.links += dependency(module(":one"), module(":app"), "testImplementation")
        world.links += dependency(module(":one"), module(":two"), "implementation")
        world.links += dependency(module(":two"), module(":app"), "implementation")
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "m:repo//:app", null))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)
        assertEquals(1, result.affected.single { it.node == module(":one") }.distance)
        val qualified = result.copy(
            affected = result.affected.map { if (it.node == module(":one")) it.copy(certainty = "probable") else it },
        )
        val answer = assertNotNull(AffectsAnswer(index, selection).of(qualified))
        val group = answer.groups.single { it.module == ":one" }

        assertEquals("2 steps", group.steps)
        assertEquals(emptyList(), group.tags)
        assertEquals(emptyList(), answer.tests)
    }

    private fun module(path: String): NodeRef = NodeRef.OfModule(world.modules.getValue(path).id)

    private fun dependency(from: NodeRef, to: NodeRef, configuration: String): Relationship =
        edge(from, to, RelationKind.DEPENDS_ON).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to configuration),
        )

    private fun answer(): ExplorerAffects {
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "m:repo//:app", null))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)
        return assertNotNull(AffectsAnswer(index, selection).of(result))
    }
}

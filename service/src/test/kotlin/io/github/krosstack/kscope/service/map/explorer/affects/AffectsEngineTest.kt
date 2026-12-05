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

class AffectsEngineTest {
    private val world = RelationsWorld()

    @Test
    fun `a real impact walk of module dependencies makes no rows from unrelated files`() {
        world.symbol(":one", "Unrelated")
        world.testSymbol(":one", "UnrelatedTest")
        val selected = world.modules.getValue(":app")
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":one").id),
            NodeRef.OfModule(selected.id),
            RelationKind.DEPENDS_ON,
        )
        val answer = answer("m:${selected.id.value}")

        assertEquals(listOf(":one"), answer.groups.map { it.module })
        assertEquals("1 step", answer.groups.single().steps)
        assertEquals(emptyList(), answer.groups.single().rows)
        assertEquals(emptyList(), answer.tests)
    }

    @Test
    fun `a real impact walk of a test source set dependency makes only a test group`() {
        world.testSymbol(":one", "UnrelatedTest")
        val selected = world.modules.getValue(":app")
        world.links += edge(
            NodeRef.OfSourceSet(world.tests.getValue(":one").id),
            NodeRef.OfModule(selected.id),
            RelationKind.DEPENDS_ON,
        )
        val answer = answer("m:${selected.id.value}")

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("1 step", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().rows)
    }

    /** Heading certainty must be chosen after partitioning the entries into production and tests. */
    @Test
    fun `a module has independent production and test headings with their own certainty`() {
        val selected = NodeRef.OfModule(world.modules.getValue(":app").id)
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":one").id),
            selected,
            RelationKind.DEPENDS_ON,
        ).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "testImplementation"),
        )
        world.links += edge(
            NodeRef.OfSourceSet(world.main.getValue(":one").id),
            selected,
            RelationKind.DEPENDS_ON,
            certainty = Certainty.PROBABLE,
        ).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "implementation"),
        )
        world.links += edge(
            NodeRef.OfSourceSet(world.tests.getValue(":one").id),
            selected,
            RelationKind.DEPENDS_ON,
            certainty = Certainty.HEURISTIC,
        ).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "testImplementation"),
        )
        val answer = answer("m:repo//:app")

        assertEquals(listOf(":one"), answer.groups.map { it.module })
        assertEquals("m:repo//:one", answer.groups.single().node)
        assertEquals("1 step", answer.groups.single().steps)
        assertEquals(listOf("probable"), answer.groups.single().tags.map { it.tag })
        assertEquals(emptyList(), answer.groups.single().rows)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("m:repo//:one", answer.tests.single().node)
        assertEquals("1 step", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().tags)
        assertEquals(emptyList(), answer.tests.single().rows)
    }

    @Test
    fun `a real impact walk excludes a selected test file and declaration from covering tests`() {
        val symbol = world.testSymbol(":app", "OnlyTest")
        val node = "f:repo//app/checks/OnlyTest.kt"
        val file = answer(node)
        val declaration = answer(node, symbol.id.value)

        assertEquals(emptyList(), file.tests)
        assertEquals("Nothing else in the project is affected by changing this file.", file.finding)
        assertEquals(emptyList(), declaration.tests)
        assertEquals("Nothing else in the project is affected by changing this declaration.", declaration.finding)
    }

    private fun answer(node: String, symbol: String? = null): ExplorerAffects {
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, node, symbol))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)
        return assertNotNull(AffectsAnswer(index, selection).of(result))
    }
}

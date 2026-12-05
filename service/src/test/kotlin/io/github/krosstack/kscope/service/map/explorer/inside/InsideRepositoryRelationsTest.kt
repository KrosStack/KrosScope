package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.inside.pair.explorerInsidePair
import io.github.krosstack.kscope.service.map.tree.MapFacts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideRepositoryRelationsTest {
    @Test
    fun `repository arrows lift both files and declarations while their rows show modules`() {
        val map = WorkspaceMapBuilder(repositoryFacts()).build()
        val answer = assertNotNull(map.explorerInside("w:"))
        val pair = assertNotNull(map.explorerInsidePair("w:", "r:repo", "r:other"))

        assertEquals("repository", answer.mode)
        assertEquals(listOf("repo", "other"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1), answer.boxes.map { it.layer })
        assertEquals(listOf("1 module", "1 module"), answer.boxes.map { it.fact })
        assertEquals("plain", answer.arrows.single().style)
        assertEquals(listOf("1 use"), answer.arrows.single().counts)
        assertEquals(emptyList(), answer.arrows.single().tags)
        assertEquals(listOf(":app" to ":one"), pair.rows.map { it.from.label to it.to.label })
        assertEquals(listOf(listOf("1 use")), pair.rows.map { it.counts })
        assertEquals(listOf(emptyList()), pair.rows.map { it.tags })
    }

    private fun repositoryFacts(): MapFacts {
        val world = RelationsWorld(listOf(":app", ":one"))
        val facts = world.facts()
        val repository = Repository(RepositoryId("other"), "other", null, null)
        val root = facts.structure.buildRoots.single().copy(id = BuildRootId("other//"), repository = repository.id)
        val module = world.modules.getValue(":one").copy(id = ModuleId("other//:one"), buildRoot = root.id)
        val source = world.main.getValue(":one").copy(id = SourceSetId("other//:one@main"), module = module.id)
        val from = artifactAt("app/main/A.kt", world.main.getValue(":app"))
        val original = artifactAt("one/main/B.kt", source)
        val to = original.copy(ref = original.ref.copy(repository = repository.id))
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + repository,
            buildRoots = facts.structure.buildRoots + root,
            modules = listOf(world.modules.getValue(":app"), module),
            sourceSets = listOf(world.main.getValue(":app"), source),
        )
        val dependency = edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(module.id),
            RelationKind.DEPENDS_ON,
        ).copy(evidenceClass = EvidenceClass.BUILD_MODEL, attributes = mapOf("configuration" to "implementation"))
        return facts.copy(
            structure = structure,
            artifacts = listOf(from, to),
            relationships = listOf(edge(NodeRef.OfArtifact(from.ref), NodeRef.OfArtifact(to.ref)), dependency),
        )
    }
}

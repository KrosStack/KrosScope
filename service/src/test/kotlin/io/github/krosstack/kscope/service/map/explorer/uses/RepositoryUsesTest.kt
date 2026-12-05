package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RepositoryUsesTest {
    @Test
    fun `repository selection lifts external peers and leaves the rows ungrouped`() {
        val map = repositoryMap()
        val side = checkNotNull(map.explorerUses("r:repo")).uses
        val group = side.groups.single()

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("r:other", group.rows.single().node)
        assertEquals("Other", group.rows.single().name)
        assertNull(group.module)
        assertNull(group.repository)
    }

    @Test
    fun `file groups name a peers repository only when it differs from the selection`() {
        val map = repositoryMap()
        val side = checkNotNull(map.explorerUses("f:repo//one/main/One.kt")).uses

        assertEquals(":two", side.groups.single().module)
        assertEquals("Other", side.groups.single().repository)
        assertEquals("Two.kt", side.groups.single().rows.single().name)
    }

    private fun repositoryMap() = run {
        val one = moduleOf(":one", "one")
        val two = moduleOf(":two", "two").copy(id = ModuleId("other//:two"), buildRoot = BuildRootId("other//"))
        val first = sourceSetOf(one, "main")
        val second = sourceSetOf(two, "main")
        val structure = structureOf(listOf(one, two), listOf(first, second))
        val other = RepositoryId("other")
        val roots = structure.buildRoots + structure.buildRoots.single().copy(id = two.buildRoot, repository = other)
        val twoFile = artifactAt("two/main/Two.kt", second).copy(ref = ArtifactRef(other, RepoPath("two/main/Two.kt")))
        val oneFile = artifactAt("one/main/One.kt", first)
        val facts = sampleFacts().copy(
            structure = structure.copy(
                repositories = listOf(
                    Repository(RepositoryId("repo"), "Here", null, null, RepoPath("here")),
                    Repository(other, "Other", null, null, RepoPath("there")),
                ),
                buildRoots = roots,
            ),
            artifacts = listOf(oneFile, twoFile),
            symbols = emptyList(),
            relationships = listOf(edge(NodeRef.OfArtifact(oneFile.ref), NodeRef.OfArtifact(twoFile.ref))),
        )
        WorkspaceMapBuilder(facts).build()
    }
}

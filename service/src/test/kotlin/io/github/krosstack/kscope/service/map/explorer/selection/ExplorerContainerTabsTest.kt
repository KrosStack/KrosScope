package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.fileOf
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.symbolOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerContainerTabsTest {
    @Test
    fun `containers offer uses for links below the selection and the workspace never does`() {
        val module = moduleOf(":feature:app", "feature/app")
        val sourceSet = sourceSetOf(module, "main")
        val structure = structureOf(listOf(module), listOf(sourceSet))
        val facts = sampleFacts().copy(
            structure = structure.copy(
                repositories = structure.repositories + Repository(RepositoryId("other"), "other", null, null),
            ),
            artifacts = listOf(artifactAt("feature/app/A.kt", sourceSet)),
            symbols = emptyList(),
            relationships = listOf(edge(fileOf("feature/app/A.kt"), NodeRef.OfExternal("native:outside"))),
        )
        val linked = WorkspaceMapBuilder(facts).build()
        val unlinked = WorkspaceMapBuilder(facts.copy(relationships = emptyList())).build()

        listOf("r:repo", "g:r:repo/repo//:feature", "m:repo//:feature:app").forEach { id ->
            val affects = if (id.startsWith("m:")) listOf("affects") else emptyList()
            assertEquals(
                listOf("inside", "uses") + affects,
                checkNotNull(linked.explorerSelection(id)).tabs.map { it.id },
            )
            assertEquals(listOf("inside") + affects, checkNotNull(unlinked.explorerSelection(id)).tabs.map { it.id })
        }
        assertEquals(listOf("inside"), checkNotNull(linked.explorerSelection("w:")).tabs.map { it.id })
        assertEquals(emptyList(), checkNotNull(linked.explorerSelection("r:other")).tabs.map { it.id })
        assertEquals("Workspace of 2 repositories", checkNotNull(linked.explorerSelection("w:")).subject.facts.first())
    }

    @Test
    fun `a retained library without links does not offer uses`() {
        val library = symbolOf("external", origin = SymbolOrigin.Library("maven:sample:library:1"))
        val facts = sampleFacts().copy(symbols = listOf(library), relationships = emptyList())
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(emptyList(), checkNotNull(map.explorerSelection("x:maven:sample:library:1")).tabs.map { it.id })
    }
}

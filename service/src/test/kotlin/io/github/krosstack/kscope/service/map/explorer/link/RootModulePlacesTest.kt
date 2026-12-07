package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.hierarchy.explorerHierarchy
import io.github.krosstack.kscope.service.map.explorer.search.explorerSearch
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses
import kotlin.test.Test
import kotlin.test.assertEquals

class RootModulePlacesTest {
    @Test
    fun `a root declaration without a scope gets its module from the artifact facts`() {
        val fixture = RootModuleFixture()
        val map = WorkspaceMapBuilder(fixture.facts()).build()
        val hierarchy = checkNotNull(map.explorerHierarchy(fixture.rootType.id.value))
        val declarations = checkNotNull(map.explorerUses("m:repo//:peer", fixture.peerType.id.value)).usedBy
        val files = checkNotNull(map.explorerUses("f:repo//peer/Peer.kt")).usedBy

        assertEquals("root", hierarchy.here.where)
        assertEquals("root", declarations.groups.single().module)
        assertEquals("root", files.groups.single().module)
        assertEquals(fixture.rootType.id.value, declarations.groups.single().rows.single().symbol)
    }

    @Test
    fun `multiple repositories qualify root with the same words as search`() {
        val fixture = RootModuleFixture()
        val facts = fixture.facts()
        val repositories = listOf(
            facts.structure.repositories.single().copy(name = "Here"),
            Repository(id = RepositoryId("other"), name = "Other", headRevision = null, originUrl = null),
        )
        val map = WorkspaceMapBuilder(facts.copy(structure = facts.structure.copy(repositories = repositories))).build()
        val hierarchy = checkNotNull(map.explorerHierarchy(fixture.rootType.id.value))
        val declarations = checkNotNull(map.explorerUses("m:repo//:peer", fixture.peerType.id.value)).usedBy
        val hit = map.explorerSearch("Root").groups.first().hits.single()

        assertEquals("Here root", hierarchy.here.where)
        assertEquals("root", declarations.groups.single().module)
        assertEquals("Here, root, Root.kt:1", hit.where)
    }

    @Test
    fun `files without source sets keep their module from the snapshot directories`() {
        val fixture = RootModuleFixture()
        val facts = fixture.facts()
        val artifacts = facts.artifacts.map { it.copy(sourceSet = null) }
        val map = WorkspaceMapBuilder(facts.copy(artifacts = artifacts)).build()
        val uses = checkNotNull(map.explorerUses("f:repo//Root.kt")).uses

        assertEquals(":peer", uses.groups.single().module)
        assertEquals("root", checkNotNull(map.explorerHierarchy(fixture.rootType.id.value)).here.where)
    }
}

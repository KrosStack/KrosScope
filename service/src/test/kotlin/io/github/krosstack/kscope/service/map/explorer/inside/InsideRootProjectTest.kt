package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.inside.pair.explorerInsidePair
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBuildRootsFixture
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import io.github.krosstack.kscope.service.map.moduleOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideRootProjectTest {
    private val root = moduleOf(":", "tools").copy(
        id = ModuleId("repo//tools:"),
        buildRoot = BuildRootId("repo//tools"),
    )
    private val other = moduleOf(":feature:one", "feature/one")
    private val facts = ExplorerBuildRootsFixture().facts(listOf(root, other))
    private val rootId = "m:${root.id.value}"
    private val groupId = "g:w:/repo//:feature"

    @Test
    fun `an included root project keeps its tree label in a loose box`() {
        val map = WorkspaceMapBuilder(facts).build()
        val treeLabel = map.explorerTree().root.children.single { it.id == rootId }.label
        val answer = assertNotNull(map.explorerInside("w:"))

        assertEquals("tools", treeLabel)
        assertEquals(":", assertNotNull(map.explorerSelection(rootId)).subject.title)
        assertEquals(treeLabel, answer.loose.single { it.node == rootId }.label)
    }

    @Test
    fun `an included root project keeps its tree label in boxes tips and both pair row ends`() {
        val links = listOf(
            edge(NodeRef.OfModule(root.id), NodeRef.OfModule(other.id), RelationKind.DEPENDS_ON),
            edge(NodeRef.OfModule(other.id), NodeRef.OfModule(root.id), RelationKind.DEPENDS_ON),
        )
        val map = WorkspaceMapBuilder(facts.copy(relationships = links)).build()
        val answer = assertNotNull(map.explorerInside("w:"))
        val forward = assertNotNull(map.explorerInsidePair("w:", rootId, groupId)).rows.single()
        val reverse = assertNotNull(map.explorerInsidePair("w:", groupId, rootId)).rows.single()

        assertEquals("tools", answer.boxes.single { it.node == rootId }.label)
        assertEquals("tools \u2192 feature", answer.arrows.single { it.from == rootId }.tip)
        assertEquals("feature \u2192 tools", answer.arrows.single { it.to == rootId }.tip)
        assertEquals(InsideNode(rootId, "module", "tools", icon = "module"), forward.from)
        assertEquals(InsideNode(rootId, "module", "tools", icon = "module"), reverse.to)
        assertEquals(InsideNode("m:${other.id.value}", "module", ":feature:one", icon = "module"), forward.to)
        assertEquals(forward.to, reverse.from)
    }
}

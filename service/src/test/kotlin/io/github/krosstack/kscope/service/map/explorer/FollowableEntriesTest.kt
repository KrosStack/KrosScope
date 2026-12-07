package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsAnswer
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsFixture
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsSelection
import io.github.krosstack.kscope.service.map.explorer.flow.explorerFlow
import io.github.krosstack.kscope.service.map.explorer.flow.explorerFlowWithState
import io.github.krosstack.kscope.service.map.explorer.hierarchy.explorerHierarchy
import io.github.krosstack.kscope.service.map.explorer.inside.explorerInside
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerNode
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import io.github.krosstack.kscope.service.map.explorer.uses.UsesBorderFixture
import io.github.krosstack.kscope.service.map.explorer.uses.UsesSide
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FollowableEntriesTest {
    private val world = RelationsWorld()
    private val map: WorkspaceMap = build()

    @Test
    fun `every followable row box and reached module heading selects its own subject`() {
        var followed = 0
        declarations().forEach { (node, symbol) ->
            val uses = assertNotNull(map.explorerUses(node, symbol, RowLimit.ALL))
            (rows(uses.usedBy) + rows(uses.uses)).forEach { followed += assertFollows(it) }
            pictureEntries(node, symbol).forEach { followed += assertFollows(it) }
        }
        tree(map.explorerTree().root).forEach { node ->
            val uses = assertNotNull(map.explorerUses(node.id, limit = RowLimit.ALL))
            (rows(uses.usedBy) + rows(uses.uses)).forEach { followed += assertFollows(it) }
        }
        questionEntries(map, world).forEach { (node, symbol) ->
            followed += assertFollows(Entry(node, symbol, symbol ?: node))
        }

        assertTrue(followed > 20, "The fixtures must exercise followable entries: $followed")
        val module = world.modules.getValue(":one")
        val selection = assertNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", null))
        val entry = ImpactEntry(NodeRef.OfModule(module.id), 1, "exact", emptyList())
        val result = AffectsFixture().result(listOf(entry))
        val answer = assertNotNull(AffectsAnswer(map.explorer, selection).of(result))
        val group = answer.groups.single()

        assertEquals(emptyList(), answer.tests)
        assertEquals(emptyList(), group.rows)
        assertEquals("m:repo//:one", group.node)
        assertEquals(1, assertFollows(Entry(group.node, null, ":one")))
        assertEquals(":one", assertNotNull(map.explorerSelection(assertNotNull(group.node))).subject.title)
    }

    @Test
    fun `the tabs offer inside uses and hierarchy exactly when the answers have something to show`() {
        val mismatches = mutableListOf<String>()
        val snapshots = listOf(map, UsesBorderFixture().map())
        val nodes = snapshots.flatMap { snapshot ->
            tree(snapshot.explorerTree().root).map { node ->
                val offered = "uses" in assertNotNull(snapshot.explorerSelection(node.id)).tabs.map { it.id }
                val uses = assertNotNull(snapshot.explorerUses(node.id))
                val shown = hasRows(uses.usedBy) || hasRows(uses.uses)
                if (shown != offered) mismatches += "uses ${node.id} (${node.kind}) shown=$shown"
                val inside = assertNotNull(snapshot.explorerInside(node.id))
                val hasBoxes = inside.boxes.isNotEmpty() || inside.loose.isNotEmpty()
                val hasInside = "inside" in assertNotNull(snapshot.explorerSelection(node.id)).tabs.map { it.id }
                if (hasBoxes != hasInside) mismatches += "inside ${node.id} (${node.kind}) shown=$hasBoxes"
                val tabs = assertNotNull(snapshot.explorerSelection(node.id)).tabs.map { it.id }
                assertTrue("flow" !in tabs && "sequence" !in tabs, node.id)
                assertNull(snapshot.explorerFlow(node.id))
                assertNull(snapshot.explorerSequence(node.id))
                offered
            }
        }
        val symbols = snapshots.flatMap { snapshot ->
            declarations(snapshot).map { (node, symbol) -> tabsOf(snapshot, node, symbol, mismatches) }
        }

        assertEquals(emptyList(), mismatches)
        assertTrue(nodes.count { it } + symbols.count { "uses" in it } > 5)
        assertTrue(symbols.count { "hierarchy" in it } > 1)
    }

    @Test
    fun `pictures that have no uses answer empty sides for the workspace and source sets`() {
        val unsupported = tree(map.explorerTree().root).filter { it.kind in NO_PICTURE_KINDS }

        unsupported.forEach { node ->
            val uses = assertNotNull(map.explorerUses(node.id, limit = RowLimit.ALL), node.id)
            assertEquals("Used by", uses.usedBy.heading, node.id)
            assertEquals("Uses", uses.uses.heading, node.id)
        }
        assertTrue(unsupported.map { it.kind }.toSet().containsAll(setOf("workspace", "source-set")))
    }

    private fun tabsOf(
        snapshot: WorkspaceMap,
        node: String,
        symbol: String,
        mismatches: MutableList<String>,
    ): List<String> {
        val tabs = assertNotNull(snapshot.explorerSelection(node, symbol)).tabs.map { it.id }
        assertTrue("inside" !in tabs, symbol)
        val uses = assertNotNull(snapshot.explorerUses(node, symbol))
        val shown = hasRows(uses.usedBy) || hasRows(uses.uses)
        if (shown != ("uses" in tabs)) mismatches += "uses $symbol shown=$shown"
        val family = snapshot.explorerHierarchy(symbol)?.hasContent == true
        if (family != ("hierarchy" in tabs)) mismatches += "hierarchy $symbol shown=$family"
        assertEquals("flow" in tabs, snapshot.explorerFlow(node, symbol) != null, symbol)
        assertEquals("sequence" in tabs, snapshot.explorerSequence(node, symbol) != null, symbol)
        return tabs
    }

    private fun assertFollows(entry: Entry): Int {
        val node = entry.node
        if (node == null) {
            assertNull(entry.symbol, "A symbol without a node cannot be followed: ${entry.name}")
            return 0
        }
        val selected = assertNotNull(map.explorerSelection(node, entry.symbol), entry.name)
        assertNotNull(map.explorerSelection(node), "The node of ${entry.name} must be a tree node")
        if (entry.symbol != null) assertNotNull(selected.subject.role, entry.name)
        return 1
    }

    private fun declarations(snapshot: WorkspaceMap = map): List<Pair<String, String>> =
        tree(snapshot.explorerTree().root)
            .filter { it.kind == "file" }
            .flatMap { file ->
                snapshot.explorerSelection(file.id)?.members.orEmpty().map { file.id to it.symbol }
            }
            .distinct()

    private fun tree(node: ExplorerNode): List<ExplorerNode> = listOf(node) + node.children.flatMap(::tree)

    private fun rows(side: UsesSide): List<Entry> = (side.groups + side.tests).flatMap { it.rows }
        .map { Entry(it.node, it.symbol, it.name) }

    private fun pictureEntries(node: String, symbol: String): List<Entry> {
        val answer = map.explorerHierarchy(symbol, RowLimit.ALL)
        val groups = answer?.overrides.orEmpty() + answer?.overriding.orEmpty()
        val boxes = answer?.above?.boxes.orEmpty() + answer?.below?.boxes.orEmpty() + listOfNotNull(answer?.here) +
            groups.flatMap { it.others }
        val hierarchy = boxes.map { Entry(it.node, it.symbol, it.name) } +
            groups.map { Entry(it.node, it.symbol, it.name) }
        val flow = map.explorerFlowWithState(node, symbol)?.boxes.orEmpty().map { Entry(it.node, it.symbol, it.name) }
        val sequence = map.explorerSequence(node, symbol)
        val participants = sequence?.participants.orEmpty().map { Entry(it.node, it.symbol, it.label) }
        val steps = sequence?.steps.orEmpty().map { Entry(it.node, it.symbol, it.text.orEmpty()) }
        val trail = map.explorerSelection(node, symbol)?.trail.orEmpty().map { Entry(it.node, it.symbol, it.label) }
        return hierarchy + flow + participants + steps + trail
    }

    private fun hasRows(side: UsesSide): Boolean =
        side.groups.isNotEmpty() || side.tests.isNotEmpty() || side.outside != null

    private fun build(): WorkspaceMap {
        val contract = world.symbol(":app", "Contract", "kotlin.interface")
        val contractRun = world.symbol(":app", "run", owner = contract)
        val impl = world.symbol(":one", "Impl", "kotlin.class")
        val implRun = world.symbol(":one", "run", owner = impl)
        val helper = world.symbol(":two", "helper")
        val caller = world.symbol(":app", "start")
        val check = world.testSymbol(":app", "check")
        world.symbol(":two", "Loner", "kotlin.class")
        world.link(impl, contract, RelationKind.IMPLEMENTS)
        world.link(implRun, contractRun, RelationKind.OVERRIDES)
        world.link(caller, implRun)
        world.link(caller, helper)
        world.link(check, helper)
        world.open(impl, "java.lang.Runnable", RelationKind.IMPLEMENTS)
        world.open(helper, "external.Thing")
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(world.modules.getValue(":one").id),
            RelationKind.DEPENDS_ON,
        )
        return world.map()
    }

    private data class Entry(val node: String?, val symbol: String?, val name: String)

    private companion object {
        val NO_PICTURE_KINDS = setOf("workspace", "source-set", "directory", "libraries", "library-group", "library")
    }
}

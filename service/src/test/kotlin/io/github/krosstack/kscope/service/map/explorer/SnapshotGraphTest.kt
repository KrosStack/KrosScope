package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.uses.LibraryUsesFixture
import io.github.krosstack.kscope.service.map.notAnalysedFrom
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SnapshotGraphTest {
    @Test
    fun `indexed ends equal scanning ends in stored order for every node and kind filter`() {
        val fixture = LibraryUsesFixture()
        val world = fixture.world
        val root = world.symbol(":app", "start")
        val idle = world.symbol(":app", "idle")
        val from = NodeRef.OfSymbol(root.id)
        val module = NodeRef.OfModule(world.modules.getValue(":app").id)
        val sourceSet = NodeRef.OfSourceSet(world.main.getValue(":app").id)
        val artifact = NodeRef.OfArtifact(checkNotNull(root.declaration).artifact)
        world.links += listOf(
            edge(module, sourceSet, RelationKind.CONTAINS),
            edge(sourceSet, artifact, RelationKind.CONTAINS),
            edge(artifact, from, RelationKind.CONTAINS),
            edge(module, NodeRef.OfModule(world.modules.getValue(":one").id), RelationKind.DEPENDS_ON),
            edge(from, NodeRef.OfSymbol(fixture.worker.id), RelationKind.CALLS),
            edge(from, NodeRef.OfExternal("maven:sample:library"), RelationKind.REFERENCES),
            edge(from, from, RelationKind.CALLS),
            notAnalysedFrom(from),
        )
        world.open(root, "outside")
        world.links += world.links.first()
        val library = (world.links.first().resolution as Resolution.Resolved).target
        world.links += edge(library, NodeRef.OfSymbol(root.id))
        val index = world.map().explorer
        val indexed = SnapshotGraph(index)
        val scanning = scanning(index)
        assertEnds(indexed, scanning, nodes(index))
        assertNull(indexed.symbol((library as NodeRef.OfSymbol).id))
        assertFalse(indexed.outgoing(library, emptySet()).isEmpty())
        assertFalse(indexed.incoming(library, emptySet()).isEmpty())
        assertEquals(emptyList(), indexed.outgoing(NodeRef.OfSymbol(idle.id), emptySet()))
        assertEquals(emptyList(), indexed.incoming(NodeRef.OfSymbol(idle.id), emptySet()))
    }

    @Test
    fun `kind queries equal scanning queries in stored order for every kind set and limit`() {
        val fixture = LibraryUsesFixture()
        val world = fixture.world
        val from = NodeRef.OfSymbol(world.symbol(":app", "start").id)
        val app = NodeRef.OfModule(world.modules.getValue(":app").id)
        world.links += listOf(
            edge(from, NodeRef.OfSymbol(fixture.worker.id), RelationKind.CALLS),
            edge(from, NodeRef.OfExternal("maven:sample:library"), RelationKind.REFERENCES),
            edge(app, NodeRef.OfModule(world.modules.getValue(":one").id), RelationKind.DEPENDS_ON),
            notAnalysedFrom(from),
        )
        val index = world.map().explorer
        val indexed = SnapshotGraph(index)
        val kindSets = listOf(
            emptySet(),
            setOf(RelationKind.DEPENDS_ON),
            setOf(RelationKind.REFERENCES, RelationKind.CALLS),
            setOf(RelationKind.CALLS, RelationKind.REFERENCES),
            RelationKind.entries.toSet(),
        )
        kindSets.forEach { kinds ->
            listOf(Int.MAX_VALUE, 2, 0).forEach { limit ->
                val query = RelationshipQuery(kinds = kinds, resolved = true.takeIf { limit == 2 }, limit = limit)
                val expected = index.data.edges.relationships.filter { it.matches(query) }.take(limit)
                assertEquals(expected, indexed.relationships(query), "$kinds $limit")
            }
        }
    }

    @Test
    fun `endpoint indexes belong to their snapshot and missing ends have no links`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val target = world.symbol(":app", "target")
        val before = SnapshotGraph(world.map().explorer)
        val from = NodeRef.OfSymbol(root.id)
        val to = NodeRef.OfSymbol(target.id)
        assertEquals(emptyList(), before.outgoing(from, emptySet()))
        world.link(root, target)
        val after = SnapshotGraph(world.map().explorer)

        assertEquals(world.links, after.outgoing(from, emptySet()))
        assertEquals(world.links, after.incoming(to, emptySet()))
        assertEquals(emptyList(), before.outgoing(from, emptySet()))
        assertEquals(emptyList(), before.incoming(to, emptySet()))
        val missing = NodeRef.OfExternal("maven:missing:library")
        assertEquals(emptyList(), after.outgoing(missing, emptySet()))
        assertEquals(emptyList(), after.incoming(missing, emptySet()))
    }

    @Test
    fun `declaration links retain stored order but exclude containment and unknown declaration ids`() {
        val fixture = LibraryUsesFixture()
        val world = fixture.world
        val root = world.symbol(":app", "start")
        val from = NodeRef.OfSymbol(root.id)
        val library = (world.links.first().resolution as Resolution.Resolved).target as NodeRef.OfSymbol
        val call = edge(from, library)
        val back = edge(library, from)
        val open = notAnalysedFrom(from)
        world.links += listOf(call, back, open, edge(NodeRef.OfSymbol(fixture.worker.id), from, RelationKind.CONTAINS))
        world.links += call
        val index = world.map().explorer
        val ids = linkedSetOf(library.id.value, root.id.value)

        assertEquals(listOf(call, open, call), index.links.outgoing(ids).toList())
        assertEquals(listOf(back), index.links.incoming(ids).toList())
    }

    private fun nodes(index: ExplorerIndex): List<NodeRef> {
        val facts = checkNotNull(index.data.facts)
        return buildList<NodeRef> {
            addAll(facts.symbols.map { NodeRef.OfSymbol(it.id) })
            addAll(facts.structure.modules.map { NodeRef.OfModule(it.id) })
            addAll(facts.structure.sourceSets.map { NodeRef.OfSourceSet(it.id) })
            addAll(facts.artifacts.map { NodeRef.OfArtifact(it.ref) })
            facts.relationships.forEach {
                add(it.from)
                (it.resolution as? Resolution.Resolved)?.target?.let { target -> add(target) }
            }
        }.distinct()
    }

    private fun assertEnds(indexed: GraphReader, scanning: GraphReader, nodes: List<NodeRef>) {
        val filters = listOf(
            emptySet(),
            setOf(RelationKind.CALLS),
            setOf(RelationKind.CONTAINS),
            setOf(RelationKind.REFERENCES, RelationKind.BINDS),
            RelationKind.entries.toSet(),
        )
        nodes.forEach { node ->
            filters.forEach { kinds ->
                assertEquals(scanning.outgoing(node, kinds), indexed.outgoing(node, kinds), "$node $kinds outgoing")
                assertEquals(scanning.incoming(node, kinds), indexed.incoming(node, kinds), "$node $kinds incoming")
            }
        }
    }

    private fun scanning(index: ExplorerIndex): GraphReader = object : GraphReader by SnapshotGraph(index) {
        override fun outgoing(node: NodeRef, kinds: Set<RelationKind>) = index.data.edges.relationships.filter {
            it.from == node && (kinds.isEmpty() || it.kind in kinds)
        }

        override fun incoming(node: NodeRef, kinds: Set<RelationKind>) = index.data.edges.relationships.filter {
            (it.resolution as? Resolution.Resolved)?.target == node && (kinds.isEmpty() || it.kind in kinds)
        }
    }
}

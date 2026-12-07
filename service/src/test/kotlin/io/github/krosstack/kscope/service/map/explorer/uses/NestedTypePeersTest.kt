package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NestedTypePeersTest {
    @Test
    fun `stored nested type peers remain separate types in both directions`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val outer = world.symbol(":one", "Outer", "kotlin.class")
        val nested = listOf("First", "Second").map { world.symbol(":one", it, "kotlin.class", outer) }
        nested.forEach { peer ->
            world.link(selected, peer, RelationKind.TYPE_USES)
            world.link(peer, selected, RelationKind.TYPE_USES)
        }
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        listOf(answer.uses, answer.usedBy).forEach { side ->
            assertEquals(2, (side.groups + side.tests).sumOf { it.rows.size })
            val rows = side.groups.single().rows
            assertEquals(nested.map { it.id.value }, rows.map { it.symbol })
            assertEquals(listOf("Outer.First", "Outer.Second"), rows.map { it.name })
            assertEquals(listOf(listOf("1 use"), listOf("1 use")), rows.map { it.counts })
        }
    }

    @Test
    fun `stored members lift to their nested declaring type`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val outer = world.symbol(":one", "Outer", "kotlin.class")
        val nested = world.symbol(":one", "Inner", "kotlin.class", outer)
        val peers = listOf(
            world.symbol(":one", "run", owner = nested),
            world.symbol(":one", "value", "kotlin.property", nested),
            world.symbol(":one", "<init>", "kotlin.constructor", nested),
        )
        peers.forEach { peer ->
            world.link(selected, peer)
            world.link(peer, selected)
        }
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        listOf(answer.uses, answer.usedBy).forEach { side ->
            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            val row = side.groups.single().rows.single()
            assertEquals(nested.id.value, row.symbol)
            assertEquals(listOf("3 uses"), row.counts)
        }
    }

    @Test
    fun `unstored nested library type peers remain separate in both directions`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val outer = SymbolDescriptor().namespace("example").type("Outer")
        listOf("First", "Second").forEach { name ->
            val id = SymbolIdentity.library(SymbolEcosystem.MAVEN, "example:api:1", outer.type(name)).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id), RelationKind.TYPE_USES)
            world.links += edge(NodeRef.OfSymbol(id), NodeRef.OfSymbol(selected.id), RelationKind.TYPE_USES)
        }
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        listOf(answer.uses, answer.usedBy).forEach { side ->
            assertEquals(2, (side.groups + side.tests).sumOf { it.rows.size })
            val rows = side.groups.single().rows
            assertEquals(listOf("First", "Second"), rows.map { it.name })
            assertEquals(listOf(listOf("1 use"), listOf("1 use")), rows.map { it.counts })
            rows.forEach { row ->
                assertNull(row.symbol)
                assertNull(row.node)
            }
        }
    }

    @Test
    fun `unstored library members lift to their nested declaring type`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val nested = SymbolDescriptor().namespace("example").type("Outer").type("Inner")
        listOf(nested.method("run"), nested.term("value"), nested.method("<init>")).forEach { descriptor ->
            val id = SymbolIdentity.library(SymbolEcosystem.MAVEN, "example:api:1", descriptor).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id))
            world.links += edge(NodeRef.OfSymbol(id), NodeRef.OfSymbol(selected.id))
        }
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        listOf(answer.uses, answer.usedBy).forEach { side ->
            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            val row = side.groups.single().rows.single()
            assertEquals("Inner", row.name)
            assertEquals(listOf("3 uses"), row.counts)
            assertNull(row.symbol)
            assertNull(row.node)
        }
    }
}

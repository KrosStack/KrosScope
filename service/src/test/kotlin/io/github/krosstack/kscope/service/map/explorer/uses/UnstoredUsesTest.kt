package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnstoredUsesTest {
    private val descriptor = SymbolDescriptor().namespace("java").namespace("lang").type("Runnable")
    private val runnable = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()

    @Test
    fun `unstored resolved targets are rows after project groups even with greater weight`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        world.link(selected, world.symbol(":one", "Peer", "kotlin.class"), RelationKind.TYPE_USES)
        repeat(3) {
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(runnable), RelationKind.IMPLEMENTS)
        }
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses
        val group = side.groups.last()
        val row = group.rows.single()
        val json = Json.parseToJsonElement(MapJson.encode(row)).jsonObject

        assertEquals(2, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals(listOf(":one", "jdk"), side.groups.map { it.module })
        assertEquals("Runnable", row.name)
        assertEquals("library", row.icon)
        assertNull(row.symbol)
        assertNull(row.node)
        assertNull(side.outside)
        assertEquals("implements", row.tags.single().title)
        assertTrue("symbol" !in json && "node" !in json)
    }

    @Test
    fun `unstored member identity supplies a readable peer in both directions`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "run")
        val member = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor.method("run")).toSymbolId()
        world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(member))
        world.links += edge(NodeRef.OfSymbol(member), NodeRef.OfSymbol(selected.id))
        val answer = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        listOf(answer.uses, answer.usedBy).forEach { side ->
            val row = side.groups.single().rows.single()
            assertEquals("Runnable.run", row.name)
            assertEquals(listOf("1 use"), row.counts)
            assertNull(row.symbol)
            assertNull(row.node)
        }
    }

    @Test
    fun `an unstored workspace caller is an unselectable row in a separate unnamed group`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "run")
        val caller = world.symbol(":one", "Caller", "kotlin.class")
        world.link(caller, selected)
        world.symbols.remove(caller)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).usedBy
        val group = side.groups.single()
        val row = group.rows.single()

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("Caller", row.name)
        assertEquals(listOf("1 use"), row.counts)
        assertNull(group.module)
        assertNull(row.symbol)
        assertNull(row.node)
    }

    @Test
    fun `a named library has its own group and distinct target ids retain separate rows`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        listOf("a", "b").forEach { namespace ->
            val id = SymbolIdentity.library(
                SymbolEcosystem.MAVEN,
                "example:contracts:1",
                SymbolDescriptor().namespace(namespace).type("Contract"),
            ).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id), RelationKind.TYPE_USES)
        }
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses

        assertEquals(2, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("example:contracts:1", side.groups.single().module)
        assertEquals(2, side.groups.single().rows.size)
    }

    @Test
    fun `module selection keeps its existing library row`() {
        val world = RelationsWorld()
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfExternal("example:contracts:1"),
            RelationKind.TYPE_USES,
        )
        val side = checkNotNull(world.map().explorerUses("m:repo//:app")).uses

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("libraries", side.groups.single().rows.single().icon)
        assertEquals(listOf("1 use"), side.groups.single().rows.single().counts)
    }
}

package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NestedLibraryNamesTest {
    @Test
    fun `enclosing library types distinguish hierarchy boxes and uses rows before packages`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        val caller = world.symbol(":app", "start")
        listOf("Left", "Right").forEach { owner ->
            val id = SymbolIdentity.library(
                SymbolEcosystem.MAVEN,
                "example:contracts:1",
                SymbolDescriptor().namespace("p").type(owner).type("Contract"),
            ).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id), RelationKind.IMPLEMENTS)
            world.links += edge(NodeRef.OfSymbol(caller.id), NodeRef.OfSymbol(id), RelationKind.TYPE_USES)
        }
        val map = world.map()
        val boxes = checkNotNull(map.explorerHierarchy(selected.id.value)).above.boxes
        val rows = checkNotNull(map.explorerUses("m:repo//:app", caller.id.value)).uses.groups.single().rows

        assertEquals(listOf("Left.Contract", "Right.Contract"), boxes.map { it.name })
        assertTrue(boxes.all { it.isOutside && it.symbol == null })
        assertEquals(listOf("Left.Contract", "Right.Contract"), rows.map { it.name })
    }

    @Test
    fun `stored hierarchy homonyms retain recorded names when their packages distinguish them`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        listOf("a", "b").forEach { namespace ->
            val base = world.symbol(":one", namespace, "kotlin.interface")
            val id = SymbolIdentity.workspace(
                world.modules.getValue(":one").id,
                "main",
                SymbolDescriptor().namespace(namespace).type("DescriptorName"),
            ).toSymbolId()
            val peer = base.copy(id = id, name = "Contract")
            world.symbols[world.symbols.lastIndex] = peer
            world.link(selected, peer, RelationKind.IMPLEMENTS)
        }
        val boxes = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes

        assertEquals(listOf("a.Contract", "b.Contract"), boxes.map { it.name })
    }
}

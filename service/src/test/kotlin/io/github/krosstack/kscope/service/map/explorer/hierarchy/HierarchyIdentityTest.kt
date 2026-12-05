package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HierarchyIdentityTest {
    @Test
    fun `different resolved identities retain separate boxes and independent certainty`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        listOf("a" to Certainty.EXACT, "b" to Certainty.PROBABLE).forEach { (namespace, certainty) ->
            val id = SymbolIdentity.library(
                SymbolEcosystem.MAVEN,
                "example:contracts:1",
                SymbolDescriptor().namespace(namespace).type("Contract"),
            ).toSymbolId()
            world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id), RelationKind.IMPLEMENTS, certainty)
        }
        val boxes = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes

        assertEquals(listOf("a.Contract", "b.Contract"), boxes.map { it.name })
        assertTrue(boxes.all { it.isOutside && it.symbol == null })
        assertFalse(boxes.first().isLikely)
        assertTrue(boxes.last().isLikely)
    }

    @Test
    fun `resolved and unresolved names stay distinct while repeated written names combine`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        val id = SymbolIdentity.library(
            SymbolEcosystem.JDK,
            null,
            SymbolDescriptor().namespace("a").type("Contract"),
        ).toSymbolId()
        world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(id), RelationKind.IMPLEMENTS)
        repeat(2) { world.open(selected, "Contract", RelationKind.IMPLEMENTS) }
        val boxes = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes

        assertEquals(2, boxes.size)
        assertFalse(boxes.single { it.name == "a.Contract" }.isLikely)
        assertTrue(boxes.single { it.name == "Contract" }.isLikely)
    }
}

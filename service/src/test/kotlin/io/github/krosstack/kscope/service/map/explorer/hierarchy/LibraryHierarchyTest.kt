package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.symbolOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LibraryHierarchyTest {
    private val descriptor = SymbolDescriptor().namespace("java").namespace("lang").type("Runnable")
    private val runnable = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()

    @Test
    fun `an override of an unstored library function retains its group and readable outside peer`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        val member = world.symbol(":app", "run", owner = selected)
        val target = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor.method("run")).toSymbolId()
        world.links += edge(NodeRef.OfSymbol(member.id), NodeRef.OfSymbol(target), RelationKind.OVERRIDES)
        val group = checkNotNull(world.map().explorerHierarchy(selected.id.value)).overriding.single()
        val other = group.others.single()

        assertEquals(member.id.value, group.symbol)
        assertEquals("run", group.name)
        assertEquals("1 overridden", group.count)
        assertEquals("Runnable.run", other.name)
        assertTrue(other.isOutside)
        assertNull(other.symbol)
    }

    @Test
    fun `a resolved library supertype is named from its parsed identity`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(runnable), RelationKind.IMPLEMENTS)
        val parent = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes.single()

        assertEquals("Runnable", parent.name)
        assertTrue(parent.isOutside)
        assertFalse(parent.isLikely)
        assertNull(parent.symbol)
    }

    @Test
    fun `stored library symbols remain outside and cannot navigate`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(runnable), RelationKind.IMPLEMENTS)
        val library = symbolOf(runnable.value, origin = SymbolOrigin.Library(null)).copy(name = "Runnable")
        val facts = world.facts().copy(symbols = world.symbols + library)
        val parent = checkNotNull(WorkspaceMapBuilder(facts).build().explorerHierarchy(selected.id.value))
            .above.boxes.single()

        assertEquals("Runnable", parent.name)
        assertTrue(parent.isOutside)
        assertNull(parent.symbol)
    }

    @Test
    fun `an unresolved superclass is both outside and likely`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        world.open(selected, "Parent", RelationKind.EXTENDS)
        val parent = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes.single()

        assertTrue(parent.isOutside)
        assertTrue(parent.isLikely)
    }

    @Test
    fun `outside certainty is combined independently of outside status`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Worker", "kotlin.class")
        val link = edge(
            NodeRef.OfSymbol(selected.id),
            NodeRef.OfSymbol(runnable),
            RelationKind.IMPLEMENTS,
            Certainty.PROBABLE,
        )
        world.links += link
        val probable = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes.single()
        world.links += edge(NodeRef.OfSymbol(selected.id), NodeRef.OfSymbol(runnable), RelationKind.IMPLEMENTS)
        val exact = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes.single()

        assertTrue(probable.isOutside)
        assertTrue(probable.isLikely)
        assertTrue(exact.isOutside)
        assertFalse(exact.isLikely)
    }
}

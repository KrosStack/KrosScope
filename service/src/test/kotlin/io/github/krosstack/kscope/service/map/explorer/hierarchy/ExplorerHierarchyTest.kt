package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExplorerHierarchyTest {
    @Test
    fun `interface has three implementations across two modules`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Contract", "kotlin.interface")
        val children = listOf(
            world.symbol(":one", "Zulu", "kotlin.class"),
            world.symbol(":two", "Alpha", "kotlin.class"),
            world.symbol(":two", "Beta", "kotlin.class"),
        )
        children.forEach { world.link(it, selected, RelationKind.IMPLEMENTS) }
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))

        assertEquals(listOf("Alpha", "Beta", "Zulu"), answer.below.boxes.map { it.name })
        assertEquals(listOf(":two", ":two", ":one"), answer.below.boxes.map { it.where })
        assertEquals("3 implement it", answer.below.word)
        assertEquals(Role.INTERFACE, answer.here.role)
        assertTrue(answer.below.boxes.all { it.word == null })
    }

    @Test
    fun `an external superclass keeps its written name and cannot navigate`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Screen", "kotlin.class")
        world.open(selected, "android.app.Activity", RelationKind.EXTENDS)
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))
        val parent = answer.above.boxes.single()

        assertEquals("android.app.Activity", parent.name)
        assertNull(parent.symbol)
        assertNull(parent.where)
        assertTrue(parent.isOutside)
        assertTrue(parent.isLikely)
        assertEquals("extends", answer.above.word)
    }

    @Test
    fun `a mixed level carries words on each box`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val parent = world.symbol(":one", "Parent", "kotlin.class")
        val contract = world.symbol(":two", "Contract", "kotlin.interface")
        world.link(selected, parent, RelationKind.EXTENDS)
        world.link(selected, contract, RelationKind.IMPLEMENTS)
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))

        assertNull(answer.above.word)
        assertEquals(listOf("implements", "extends"), answer.above.boxes.map { it.word })
    }

    @Test
    fun `overrides are unique and grouped in both directions by the selected types member`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val member = world.symbol(":app", "run", owner = selected)
        val parent = world.symbol(":one", "Parent", "kotlin.class")
        val parentMember = world.symbol(":one", "run", owner = parent)
        val child = world.symbol(":two", "Child", "kotlin.class")
        val childMember = world.symbol(":two", "run", owner = child)
        repeat(2) { world.link(member, parentMember, RelationKind.OVERRIDES) }
        world.link(childMember, member, RelationKind.OVERRIDES)
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))

        assertEquals(member.id.value, answer.overriding.single().symbol)
        assertEquals("run", answer.overriding.single().name)
        assertEquals("1 overridden", answer.overriding.single().count)
        assertEquals(parentMember.id.value, answer.overriding.single().others.single().symbol)
        assertEquals("1 override", answer.overrides.single().count)
        assertEquals(childMember.id.value, answer.overrides.single().others.single().symbol)
    }

    @Test
    fun `an unrelated type has an empty family and retains its middle box`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Alone", "kotlin.class")
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))

        assertEquals("Alone", answer.here.name)
        assertTrue(answer.above.boxes.isEmpty())
        assertTrue(answer.below.boxes.isEmpty())
        assertTrue(answer.overriding.isEmpty())
        assertTrue(answer.overrides.isEmpty())
        assertNull(answer.above.word)
        assertNull(answer.below.word)
    }

    @Test
    fun `functions and unknown symbols have no hierarchy answer`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "run")
        val map = world.map()

        assertNull(map.explorerHierarchy(selected.id.value))
        assertNull(map.explorerHierarchy("unknown"))
    }

    @Test
    fun `any exact link upgrades a duplicated likely relation`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val parent = world.symbol(":one", "Parent", "kotlin.class")
        world.link(selected, parent, RelationKind.EXTENDS, Certainty.PROBABLE)
        val likely = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes.single()
        world.link(selected, parent, RelationKind.EXTENDS)
        val exact = checkNotNull(world.map().explorerHierarchy(selected.id.value)).above.boxes.single()

        assertTrue(likely.isLikely)
        assertFalse(exact.isLikely)
    }

    @Test
    fun `same file subtypes are included once`() {
        val world = RelationsWorld()
        val parent = world.symbol(":app", "Parent", "kotlin.class")
        val child = world.symbol(":app", "Child", "kotlin.class", parent)
        world.link(child, parent, RelationKind.EXTENDS)
        val answer = checkNotNull(world.map().explorerHierarchy(parent.id.value))

        assertEquals(1, answer.below.boxes.size)
        assertEquals(child.id.value, answer.below.boxes.single().symbol)
        assertEquals("1 extends it", answer.below.word)
    }

    @Test
    fun `boxes of a level are ordered by name ordinal ignoring case`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Contract", "kotlin.interface")
        listOf("beta", "Charlie", "Alpha").forEach {
            world.link(world.symbol(":one", it, "kotlin.class"), selected, RelationKind.IMPLEMENTS)
        }
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))

        assertEquals(listOf("Alpha", "beta", "Charlie"), answer.below.boxes.map { it.name })
    }
}

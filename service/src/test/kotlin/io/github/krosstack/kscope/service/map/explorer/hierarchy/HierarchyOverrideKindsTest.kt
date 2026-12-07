package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HierarchyOverrideKindsTest {
    @Test
    fun `function override links populate both directions and offer hierarchy`() {
        assertOverrideDirections("kotlin.function", Role.FUNCTION)
    }

    @Test
    fun `property override links populate both directions and offer hierarchy`() {
        assertOverrideDirections("kotlin.property", Role.PROPERTY)
    }

    @Test
    fun `anonymous object overrides belong to the enclosing property`() {
        val world = RelationsWorld()
        val owner = world.symbol(":app", "Owner", "kotlin.class")
        val enclosing = world.symbol(":app", "listener", "kotlin.property", owner)
        val contract = world.symbol(":one", "Contract", "kotlin.interface")
        val method = world.symbol(":one", "run", owner = contract)
        world.links += edge(
            NodeRef.OfSymbol(enclosing.id),
            NodeRef.OfSymbol(method.id),
            RelationKind.OVERRIDES,
        ).copy(subKind = "anonymous")
        val map = world.map()
        val overriding = checkNotNull(map.explorerHierarchy(owner.id.value)).overriding.single()
        val overridden = checkNotNull(map.explorerHierarchy(contract.id.value)).overrides.single()

        assertEquals(enclosing.id.value, overriding.symbol)
        assertEquals(Role.PROPERTY, overriding.role)
        assertEquals(method.id.value, overriding.others.single().symbol)
        assertEquals(method.id.value, overridden.symbol)
        assertEquals(enclosing.id.value, overridden.others.single().symbol)
        listOf(":app" to owner, ":one" to contract).forEach { (module, type) ->
            val tabs = checkNotNull(map.explorerSelection("m:repo//$module", type.id.value)).tabs.map { it.id }
            assertTrue("hierarchy" in tabs)
        }
    }

    private fun assertOverrideDirections(kind: String, role: Role) {
        val world = RelationsWorld()
        val parent = world.symbol(":app", "Parent", "kotlin.class")
        val child = world.symbol(":app", "Child", "kotlin.class")
        val original = world.symbol(":app", "value", kind, parent)
        val replacement = world.symbol(":app", "value", kind, child)
        val unrelated = world.symbol(":app", "unrelated", kind, child)
        world.link(replacement, original, RelationKind.OVERRIDES)
        world.link(unrelated, original, RelationKind.REFERENCES)
        val map = world.map()
        val overriding = checkNotNull(map.explorerHierarchy(child.id.value)).overriding.single()
        val overridden = checkNotNull(map.explorerHierarchy(parent.id.value)).overrides.single()

        assertEquals(replacement.id.value, overriding.symbol)
        assertEquals(original.id.value, overridden.symbol)
        assertEquals(role, overriding.role)
        assertEquals(role, overridden.role)
        assertEquals("1 overridden", overriding.count)
        assertEquals("1 override", overridden.count)
        assertEquals(original.id.value, overriding.others.single().symbol)
        assertEquals(replacement.id.value, overridden.others.single().symbol)
        listOf(parent, child).forEach { type ->
            val tabs = checkNotNull(map.explorerSelection("m:repo//:app", type.id.value)).tabs.map { it.id }
            assertTrue("hierarchy" in tabs)
        }
    }
}

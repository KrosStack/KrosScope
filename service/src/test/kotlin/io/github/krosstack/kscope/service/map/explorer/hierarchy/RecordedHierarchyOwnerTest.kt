package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecordedHierarchyOwnerTest {
    @Test
    fun `both override directions select members by their recorded declaring type`() {
        val world = RelationsWorld()
        val contract = world.symbol(":app", "Contract", "kotlin.interface")
        val owner = world.symbol(":app", "Owner", "kotlin.class")
        val member = world.symbol(":app", "run", owner = contract).copy(container = owner.id)
        world.symbols.removeAll { it.id == member.id }
        world.symbols += member
        world.link(member, world.symbol(":one", "parent"), RelationKind.OVERRIDES)
        world.link(world.symbol(":two", "child"), member, RelationKind.OVERRIDES)
        val map = world.map()
        val answer = checkNotNull(map.explorerHierarchy(owner.id.value))
        val other = checkNotNull(map.explorerHierarchy(contract.id.value))

        assertEquals(member.id.value, answer.overriding.single().symbol)
        assertEquals(member.id.value, answer.overrides.single().symbol)
        assertTrue(other.overriding.isEmpty())
        assertTrue(other.overrides.isEmpty())
    }
}

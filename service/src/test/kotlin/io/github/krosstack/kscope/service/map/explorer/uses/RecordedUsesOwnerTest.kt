package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordedUsesOwnerTest {
    @Test
    fun `member links belong to their recorded container rather than the descriptor type`() {
        val world = RelationsWorld()
        val contract = world.symbol(":app", "Contract", "kotlin.interface")
        val owner = world.symbol(":app", "Owner", "kotlin.class")
        val member = world.symbol(":app", "run", owner = contract).copy(container = owner.id)
        world.symbols.removeAll { it.id == member.id }
        world.symbols += member
        val peer = world.symbol(":one", "Peer", "kotlin.class")
        world.link(member, world.symbol(":one", "work", owner = peer))
        val map = world.map()
        val ownerUses = checkNotNull(map.explorerUses("m:repo//:app", owner.id.value)).uses
        val contractUses = checkNotNull(map.explorerUses("m:repo//:app", contract.id.value)).uses

        assertEquals(peer.id.value, ownerUses.groups.single().rows.single().symbol)
        assertEquals(0, (contractUses.groups + contractUses.tests).sumOf { it.rows.size })
    }

    @Test
    fun `peer lifting uses the recorded declaring type for types and constructors`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val caller = world.symbol(":app", "start", owner = selected)
        val contract = world.symbol(":one", "Contract", "kotlin.interface")
        val owner = world.symbol(":one", "Owner", "kotlin.class")
        val member = world.symbol(":one", "new", "kotlin.constructor", contract).copy(container = owner.id)
        world.symbols.removeAll { it.id == member.id }
        world.symbols += member
        world.link(caller, member)
        val map = world.map()
        val typeUses = checkNotNull(map.explorerUses("m:repo//:app", selected.id.value)).uses
        val callableUses = checkNotNull(map.explorerUses("m:repo//:app", caller.id.value)).uses

        assertEquals(owner.id.value, typeUses.groups.single().rows.single().symbol)
        assertEquals(owner.id.value, callableUses.groups.single().rows.single().symbol)
    }
}

package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals

class DeclarationNamesTest {
    @Test
    fun `a property and function with the same name remain distinguishable`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "start")
        val owner = world.symbol(":one", "Peer", "kotlin.class")
        val property = world.symbol(":one", "value", "kotlin.property", owner)
        val function = world.symbol(":one", "value", owner = owner)
        world.link(selected, property, RelationKind.REFERENCES)
        world.link(selected, function)
        val rows = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses.groups.single().rows

        assertEquals(listOf("Peer.value", "Peer.value()"), rows.map { it.name })
    }
}

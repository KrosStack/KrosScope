package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HierarchyWordsTest {
    @Test
    fun `uniform supertype words include the number only for a plural level`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        world.link(selected, world.symbol(":one", "Alpha", "kotlin.interface"), RelationKind.IMPLEMENTS)
        world.link(selected, world.symbol(":two", "Beta", "kotlin.interface"), RelationKind.IMPLEMENTS)
        val answer = checkNotNull(world.map().explorerHierarchy(selected.id.value))

        assertEquals("implements 2", answer.above.word)
        assertTrue(answer.above.boxes.all { it.word == null })
    }

    @Test
    fun `multiple overriders use the plural count and preserve all functions`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val member = world.symbol(":app", "run", owner = selected)
        val first = world.symbol(":one", "first")
        val second = world.symbol(":two", "second")
        world.link(first, member, RelationKind.OVERRIDES)
        world.link(second, member, RelationKind.OVERRIDES)
        val group = checkNotNull(world.map().explorerHierarchy(selected.id.value)).overrides.single()

        assertEquals("2 overrides", group.count)
        assertEquals(listOf("first", "second"), group.others.map { it.name })
    }
}

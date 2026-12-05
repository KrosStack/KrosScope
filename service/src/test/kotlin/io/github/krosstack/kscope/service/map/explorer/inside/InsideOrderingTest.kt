package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.inside.pair.explorerInsidePair
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideOrderingTest {
    @Test
    fun `picture and pair bytes are identical for three stored link orders`() {
        val world = RelationsWorld(listOf(":feature:a", ":feature:b", ":core:c", ":extra:d"))
        val a = world.symbol(":feature:a", "Alpha")
        val b = world.symbol(":feature:b", "Beta")
        val c = world.symbol(":core:c", "Core")
        val d = world.symbol(":extra:d", "Other")
        world.link(a, c)
        world.link(b, c)
        world.link(c, d)
        world.link(d, c)
        world.link(a, d)
        world.link(a, c, RelationKind.BINDS)
        world.link(world.testSymbol(":core:c", "Check"), a)
        val facts = world.facts()
        val links = facts.relationships
        val orders = listOf(links, links.reversed(), links.drop(3) + links.take(3))
        val answers = orders.map { order ->
            val map = WorkspaceMapBuilder(facts.copy(relationships = order)).build()
            val picture = assertNotNull(map.explorerInside("w:", InsideLimit.ALL))
            val pair = assertNotNull(map.explorerInsidePair("w:", "g:w:/repo//:feature", "g:w:/repo//:core"))
            MapJson.encode(picture) to MapJson.encode(pair)
        }

        assertEquals(answers[0], answers[1])
        assertEquals(answers[0], answers[2])
    }
}

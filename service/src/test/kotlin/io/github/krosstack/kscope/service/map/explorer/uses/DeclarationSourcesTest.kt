package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals

class DeclarationSourcesTest {
    @Test
    fun `a test flag cannot fold a different caller in the same main file`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        val normal = world.symbol(":one", "normal")
        val flagged = world.symbol(":one", "flagged")
        world.symbols[world.symbols.lastIndex] = flagged.copy(
            declaration = normal.declaration,
            flags = setOf(SymbolFlag.TEST),
        )
        world.link(normal, selected)
        world.link(flagged, selected)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).usedBy

        assertEquals("normal", side.groups.single().rows.single().name)
        assertEquals("flagged", side.tests.single().rows.single().name)
    }

    @Test
    fun `artifact source roles remain authoritative when a symbol has no scope`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        val caller = world.testSymbol(":one", "caller")
        world.link(caller, selected)
        val facts = world.facts()
        val symbols = facts.symbols.map { if (it.id == caller.id) it.copy(scope = Scope()) else it }
        val map = WorkspaceMapBuilder(facts.copy(symbols = symbols)).build()
        val declaration = checkNotNull(map.explorerUses("m:repo//:app", selected.id.value)).usedBy
        val file = checkNotNull(map.explorerUses("f:repo//app/main/target.kt")).usedBy

        assertEquals("caller", declaration.tests.single().rows.single().name)
        assertEquals(listOf("tests"), file.tests.single().rows.single().tags.map { it.tag })
    }
}

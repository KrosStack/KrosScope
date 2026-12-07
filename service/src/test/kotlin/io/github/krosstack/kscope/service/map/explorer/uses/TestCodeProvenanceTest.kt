package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerPlaces
import io.github.krosstack.kscope.service.map.explorer.link.LinkProvenance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TestCodeProvenanceTest {
    @Test
    fun `a flagged test in main supplies test provenance and a tests only relation`() {
        val world = RelationsWorld()
        val original = world.symbol(":app", "check")
        val caller = original.copy(flags = setOf(SymbolFlag.TEST))
        world.symbols[world.symbols.indexOf(original)] = caller
        world.link(caller, world.symbol(":one", "target"))
        world.links[0] = world.links.single().copy(scope = caller.scope)
        val map = world.map()
        val index = map.explorer
        val declaration = index.declarations.byId.getValue(caller.id.value)
        val row = checkNotNull(map.explorerUses("m:repo//:one")).usedBy.tests.single().rows.single()
        val incoming = checkNotNull(map.explorerUses("m:repo//:one", world.symbols.last().id.value)).usedBy

        assertTrue(LinkProvenance(index).fromUsingEnd(world.links.single()).isFromTests)
        assertTrue(ExplorerPlaces(index).isTest(declaration))
        assertEquals(listOf("undeclared", "tests"), row.tags.map { it.tag })
        assertEquals(
            listOf("undeclared", "tests"),
            checkNotNull(map.explorerUses("m:repo//:app")).uses.groups.single().rows.single().tags.map { it.tag },
        )
        assertTrue(incoming.groups.isEmpty())
        assertEquals("check", incoming.tests.single().rows.single().name)
    }

    @Test
    fun `row places and link provenance agree for every source set role`() {
        SourceSetRole.entries.forEach { role ->
            val world = RelationsWorld()
            val caller = world.symbol(":app", "start")
            world.link(caller, world.symbol(":one", "target"))
            val facts = world.facts()
            val structure = facts.structure.copy(
                sourceSets = facts.structure.sourceSets.map {
                    if (it.id == caller.scope.sourceSet) it.copy(role = role) else it
                },
            )
            val index = WorkspaceMapBuilder(facts.copy(structure = structure)).build().explorer
            val declaration = index.declarations.byId.getValue(caller.id.value)
            val expected = role in setOf(
                SourceSetRole.UNIT_TEST,
                SourceSetRole.INSTRUMENTED_TEST,
                SourceSetRole.TEST_FIXTURES,
            )

            assertEquals(expected, ExplorerPlaces(index).isTest(declaration), role.name)
            assertEquals(expected, LinkProvenance(index).fromUsingEnd(world.links.single()).isFromTests, role.name)
        }
    }

    @Test
    fun `a main file of flagged tests that imports and calls the selection is one test row`() {
        val world = RelationsWorld()
        val caller = flaggedCaller(world)
        val target = world.symbol(":one", "target")
        world.links += imported(caller, target)
        world.link(caller, target)
        world.links[world.links.lastIndex] = world.links.last().copy(scope = caller.scope, site = caller.declaration)
        val map = world.map()

        listOf("f:repo//one/main/target.kt", "m:repo//:one").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).usedBy

            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            assertTrue(side.groups.isEmpty())
            val row = side.tests.single().rows.single()
            assertEquals(listOf("1 use"), row.counts)
            assertTrue(row.tags.any { it.tag == "tests" })
        }
        assertTrue(LinkProvenance(map.explorer).fromUsingEnd(world.links.first()).isFromTests)
    }

    @Test
    fun `a production caller beside a flagged caller makes the importing file a production row`() {
        val world = RelationsWorld()
        val caller = flaggedCaller(world)
        val normal = world.symbol(":app", "normal").copy(declaration = caller.declaration)
        world.symbols[world.symbols.lastIndex] = normal
        val target = world.symbol(":one", "target")
        world.links += imported(caller, target)
        listOf(caller, normal).forEach {
            world.link(it, target)
            world.links[world.links.lastIndex] = world.links.last().copy(scope = it.scope, site = it.declaration)
        }
        val map = world.map()

        listOf("f:repo//one/main/target.kt", "m:repo//:one").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).usedBy

            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            assertTrue(side.tests.isEmpty())
            val row = side.groups.single().rows.single()
            assertEquals(listOf("2 uses"), row.counts)
            assertFalse(row.tags.any { it.tag == "tests" })
        }
    }

    @Test
    fun `an import alone makes no row`() {
        val world = RelationsWorld()
        val caller = flaggedCaller(world)
        val target = world.symbol(":one", "target")
        world.links += imported(caller, target)
        val map = world.map()

        listOf("f:repo//one/main/target.kt", "m:repo//:one").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).usedBy

            assertEquals(0, (side.groups + side.tests).sumOf { it.rows.size })
            assertTrue(side.groups.isEmpty())
            assertTrue(side.tests.isEmpty())
        }
    }

    @Test
    fun `a production import cannot move a test call out of tests`() {
        val world = RelationsWorld()
        val caller = flaggedCaller(world)
        val normal = world.symbol(":app", "normal").copy(declaration = caller.declaration)
        world.symbols[world.symbols.lastIndex] = normal
        val target = world.symbol(":one", "target")
        world.link(caller, target)
        world.links[0] = world.links.single().copy(scope = caller.scope, site = caller.declaration)
        val map = world.map()
        world.links += imported(normal, target)
        val withImport = world.map()

        listOf("f:repo//one/main/target.kt", "m:repo//:one").forEach { selection ->
            val before = checkNotNull(map.explorerUses(selection)).usedBy
            val after = checkNotNull(withImport.explorerUses(selection)).usedBy

            assertEquals(before, after)
            assertEquals(1, (after.groups + after.tests).sumOf { it.rows.size })
            assertTrue(after.groups.isEmpty())
            assertTrue(after.tests.single().rows.single().tags.any { it.tag == "tests" })
        }
    }

    private fun flaggedCaller(world: RelationsWorld): Symbol {
        val original = world.symbol(":app", "check")
        val caller = original.copy(flags = setOf(SymbolFlag.TEST))
        world.symbols[world.symbols.lastIndex] = caller
        return caller
    }

    private fun imported(caller: Symbol, target: Symbol) = edge(
        NodeRef.OfArtifact(checkNotNull(caller.declaration).artifact),
        NodeRef.OfSymbol(target.id),
        RelationKind.IMPORTS,
    ).copy(scope = caller.scope, site = caller.declaration)
}

package io.github.krosstack.kscope.diagram.relation

import io.github.krosstack.kscope.diagram.dependency.ModuleDependencyKind
import io.github.krosstack.kscope.model.RelationKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RelationFactsTest {
    @Test
    fun `counts all six use kinds and bindings`() {
        val links = RelationKind.entries.map { SummedLink(it, count = 2) }
        val facts = relationOf(links)

        assertEquals(12, facts.uses)
        assertEquals(2, facts.bindings)
        assertTrue(facts.isDeclared)
    }

    @Test
    fun `imports and co changes cannot affect test provenance`() {
        val links = listOf(
            SummedLink(RelationKind.CALLS, count = 3, isFromTests = true),
            SummedLink(RelationKind.IMPORTS),
            SummedLink(RelationKind.CO_CHANGES_WITH),
        )

        assertTrue(relationOf(links).isOnlyFromTests)
        assertFalse(relationOf(emptyList()).isOnlyFromTests)
    }

    @Test
    fun `declared dependencies use the dependency kind for provenance`() {
        val tests = SummedLink(RelationKind.DEPENDS_ON, dependencyKind = ModuleDependencyKind.TEST)
        val shipped = SummedLink(RelationKind.DEPENDS_ON, isFromTests = true)

        assertTrue(relationOf(listOf(tests)).isOnlyFromTests)
        assertFalse(relationOf(listOf(tests, shipped)).isOnlyFromTests)
    }

    @Test
    fun `shipped code prevents the tests tag`() {
        val links = listOf(
            SummedLink(RelationKind.CALLS, isFromTests = true),
            SummedLink(RelationKind.BINDS),
        )

        assertFalse(relationOf(links).isOnlyFromTests)
    }

    @Test
    fun `formats singular plural and grouped thousands`() {
        val one = relationOf(listOf(SummedLink(RelationKind.CALLS), SummedLink(RelationKind.BINDS)))
        val many = relationOf(
            listOf(SummedLink(RelationKind.CALLS, count = 12_345), SummedLink(RelationKind.BINDS, count = 2)),
        )

        assertEquals(listOf("1 use", "1 binding"), one.short(RelationContext()).counts)
        assertEquals(listOf("12,345 uses", "2 bindings"), many.short(RelationContext()).counts)
    }

    @Test
    fun `undeclared requires code uses and a declarable pair`() {
        val uses = relationOf(listOf(SummedLink(RelationKind.REFERENCES)))
        val declared = relationOf(listOf(SummedLink(RelationKind.REFERENCES), SummedLink(RelationKind.DEPENDS_ON)))

        assertEquals(listOf("undeclared"), uses.short(RelationContext()).tags.map { it.tag })
        assertTrue(uses.short(RelationContext(canBeDeclared = false)).tags.isEmpty())
        assertTrue(declared.short(RelationContext()).tags.isEmpty())
        assertTrue(relationOf(listOf(SummedLink(RelationKind.BINDS))).short(RelationContext()).tags.isEmpty())
    }

    @Test
    fun `declared relations without uses or bindings have no tag`() {
        val declared = SummedLink(RelationKind.DEPENDS_ON)
        val facts = relationOf(listOf(declared))

        assertTrue(facts.isDeclared)
        assertEquals(0, facts.uses)
        assertEquals(0, facts.bindings)
        assertTrue(facts.short(RelationContext()).counts.isEmpty())
        assertTrue(facts.short(RelationContext()).tags.isEmpty())
        assertTrue(facts.short(RelationContext(canBeDeclared = false)).tags.isEmpty())
        assertTrue(relationOf(emptyList()).short(RelationContext()).tags.isEmpty())
        assertTrue(relationOf(listOf(declared, SummedLink(RelationKind.CALLS))).short(RelationContext()).tags.isEmpty())
        assertTrue(relationOf(listOf(declared, SummedLink(RelationKind.BINDS))).short(RelationContext()).tags.isEmpty())
    }

    @Test
    fun `tests tag follows provenance on declared relations without uses`() {
        val facts = relationOf(
            listOf(SummedLink(RelationKind.DEPENDS_ON, dependencyKind = ModuleDependencyKind.TEST)),
        )

        assertEquals(listOf("tests"), facts.short(RelationContext()).tags.map { it.tag })
        assertTrue(facts.short(RelationContext()).tags.all { it.title.isNotBlank() })
    }
}

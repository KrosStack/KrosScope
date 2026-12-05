package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExplorerRecordedOwnerTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `recorded owner supplies header trail and member nesting`() {
        val contract = fixture.symbol("Contract", "kotlin.interface", line = 1)
        val owner = fixture.symbol("Owner", "kotlin.class", line = 2)
        val function = fixture.symbol("run", line = 3, owner = contract).copy(container = owner.id)
        val map = fixture.map(contract, owner, function)
        val selected = checkNotNull(map.explorerSelection(fixture.fileId, function.id.value))

        assertEquals(SelectionOwner(fixture.fileId, owner.id.value, "Owner"), selected.owner)
        assertEquals(SelectionTrail(fixture.fileId, "Owner", owner.id.value), selected.trail.dropLast(1).last())
        assertEquals(Role.FUNCTION, selected.subject.role)
        assertEquals(listOf("Contract", "Owner", "run"), selected.members.orEmpty().map { it.name })
        assertEquals(listOf(0, 0, 1), selected.members.orEmpty().map { it.depth })
    }

    @Test
    fun `private facade function has no owner or owner trail`() {
        val facade = fixture.symbol("SubjectKt", "kotlin.interface", line = 1)
        val function = fixture.symbol("helper", line = 2, owner = facade).copy(
            container = null,
            visibility = Visibility.PRIVATE,
        )
        val selected = checkNotNull(fixture.map(facade, function).explorerSelection(fixture.fileId, function.id.value))

        assertNull(selected.owner)
        assertEquals(fixture.fileId, selected.trail.last().node)
        assertEquals(Role.FUNCTION, selected.subject.role)
        assertEquals(listOf(0, 0), selected.members.orEmpty().map { it.depth })
    }

    @Test
    fun `nested function uses its immediate recorded owner`() {
        val outer = fixture.symbol("Outer", "kotlin.class", line = 1)
        val inner = fixture.symbol("Inner", "kotlin.class", line = 2, owner = outer)
        val contract = fixture.symbol("Contract", "kotlin.interface", line = 4)
        val function = fixture.symbol("run", line = 3, owner = contract).copy(container = inner.id)
        val selected = checkNotNull(
            fixture.map(outer, inner, contract, function).explorerSelection(fixture.fileId, function.id.value),
        )

        assertEquals(SelectionOwner(fixture.fileId, inner.id.value, "Inner"), selected.owner)
        assertEquals(listOf("Outer", "Inner"), selected.trail.dropLast(1).takeLast(2).map { it.label })
        assertEquals(listOf("Outer", "Inner", "run", "Contract"), selected.members.orEmpty().map { it.name })
        assertEquals(listOf(0, 1, 2, 0), selected.members.orEmpty().map { it.depth })
    }

    @Test
    fun `overloads group by recorded owner instead of descriptor owner`() {
        val first = fixture.symbol("First", "kotlin.interface")
        val second = fixture.symbol("Second", "kotlin.interface")
        val owner = fixture.symbol("Owner", "kotlin.class")
        val text = fixture.symbol("run", owner = first).let { symbol ->
            symbol.copy(
                id = SymbolId(symbol.id.value.replace("run()", "run(kotlin.String)")),
                container = owner.id,
            )
        }
        val number = fixture.symbol("run", owner = second).let { symbol ->
            symbol.copy(
                id = SymbolId(symbol.id.value.replace("run()", "run(kotlin.Int)")),
                container = owner.id,
            )
        }
        val map = fixture.map(first, second, owner, text, number)
        val selected = checkNotNull(map.explorerSelection(fixture.fileId, text.id.value))

        assertEquals("run(String)", selected.subject.title)
        assertEquals(
            setOf("(String)", "(Int)"),
            selected.members.orEmpty().filter { it.name == "run" }.map { it.rest }.toSet(),
        )
    }

    @Test
    fun `unloaded owner keeps its shared name without emitting an unselectable destination`() {
        val owner = fixture.symbol("Owner", "kotlin.class")
        val function = fixture.symbol("run", owner = owner)
        val selected = checkNotNull(fixture.map(function).explorerSelection(fixture.fileId, function.id.value))

        assertEquals("Owner", declarationName(function).owner)
        assertNull(selected.owner)
        assertEquals(SelectionTrail(fixture.fileId, "Subject.kt"), selected.trail.dropLast(1).last())
    }
}

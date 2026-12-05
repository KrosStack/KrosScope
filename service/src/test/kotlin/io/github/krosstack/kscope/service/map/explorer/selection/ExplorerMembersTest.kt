package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ExplorerMembersTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `members nest under their declaration and siblings sort by line then id`() {
        val owner = fixture.symbol("Subject", "kotlin.class", line = 2)
        val later = fixture.symbol("later", line = 20, owner = owner)
        val earlier = fixture.symbol("earlier", line = 5, owner = owner)
        val sameLine = fixture.symbol("zebra", line = 5, owner = owner)
        val first = fixture.symbol("first", line = 1)
        val map = fixture.map(later, sameLine, earlier, owner, first)
        val members = checkNotNull(map.explorerSelection(fixture.fileId)).members

        assertEquals(listOf("first", "Subject", "earlier", "zebra", "later"), members.orEmpty().map { it.name })
        assertEquals(listOf(0, 0, 1, 1, 1), members.orEmpty().map { it.depth })
    }

    @Test
    fun `overloads show parameter types and selection uses the same suffix`() {
        val function = fixture.symbol("read").copy(signature = "fun read(value: String): Unit")
        val first = function.copy(id = SymbolId(function.id.value.replace("read()", "read(kotlin.String)")))
        val second = function.copy(id = SymbolId(function.id.value.replace("read()", "read(kotlin.Int)")))
        val map = fixture.map(first, second)
        val members = checkNotNull(map.explorerSelection(fixture.fileId)).members.orEmpty()

        assertEquals(setOf("(String)", "(Int)"), members.map { it.rest }.toSet())
        assertEquals("read(String)", checkNotNull(map.explorerSelection(fixture.fileId, first.id.value)).subject.title)
    }

    @Test
    fun `members use owner roles show constructors and leave out locals parameters and special names`() {
        val owner = fixture.symbol("Subject", "kotlin.class").copy(
            attributes = mapOf("annotations" to "dagger.hilt.android.lifecycle.HiltViewModel"),
        )
        val method = fixture.symbol("read", owner = owner).copy(
            id = SymbolId("sample.Subject.read"),
            signature = "fun read(value: String): Boolean",
        )
        val property = fixture.symbol("value", "kotlin.property", owner = owner).copy(signature = "val value: String")
        val constructor = fixture.symbol("<init>", "kotlin.constructor", owner = owner)
        val hidden = listOf(
            fixture.symbol("input", "kotlin.parameter", owner = method),
            fixture.symbol("local", owner = method),
            fixture.symbol("localType", "kotlin.class").copy(visibility = Visibility.LOCAL),
            fixture.symbol("<anonymous>"),
        )
        val map = fixture.map(listOf(owner, method, property, constructor) + hidden)
        val members = checkNotNull(map.explorerSelection(fixture.fileId)).members.orEmpty()

        assertEquals(4, members.size)
        assertEquals(Role.VIEW_MODEL, members.first { it.name == "read" }.role)
        assertEquals(Role.PROPERTY, members.first { it.name == "value" }.role)
        assertEquals(": String", members.first { it.name == "value" }.rest)
        assertEquals("(value: String)", members.first { it.name == "read" }.rest)
        assertFalse(members.any { it.name.startsWith('<') })
        assertEquals(1, members.count { it.name == "constructor" })
    }

    @Test
    fun `same named members of distinct nested owners do not become overloads`() {
        val first = fixture.symbol("First", "kotlin.class")
        val second = fixture.symbol("Second", "kotlin.class")
        val firstInner = fixture.symbol("Inner", "kotlin.class", owner = first)
        val secondInner = fixture.symbol("Inner", "kotlin.class", owner = second)
        val firstRead = fixture.symbol("read", owner = firstInner)
        val secondRead = fixture.symbol("read", owner = secondInner)
        val map = fixture.map(first, second, firstInner, secondInner, firstRead, secondRead)

        assertEquals("read", checkNotNull(map.explorerSelection(fixture.fileId, firstRead.id.value)).subject.title)
        assertEquals("read", checkNotNull(map.explorerSelection(fixture.fileId, secondRead.id.value)).subject.title)
    }
}

package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerProducerMembersTest {
    private val fixture = ExplorerFixture()
    private val producers = ProducerSymbols(fixture)

    @Test
    fun `members preserve schema document and nested message containment`() {
        val symbols = producers.proto + producers.openApi + producers.sql + producers.room
        val members = checkNotNull(fixture.map(symbols).explorerSelection(fixture.fileId)).members.orEmpty()
        val depths = symbols.associate { symbol ->
            val parent = symbols.firstOrNull { it.id == symbol.container }
            val depth = when {
                parent == null -> 0
                parent.container == null -> 1
                else -> 2
            }
            symbol.id.value to depth
        }

        assertEquals(depths, members.associate { it.symbol to it.depth })
        symbols.filter { it.container != null }.forEach { child ->
            val row = members.indexOfFirst { it.symbol == child.id.value }
            val parent = members.indexOfFirst { it.symbol == child.container?.value }
            assertTrue(parent in 0 until row, child.kind.id)
        }
    }

    @Test
    fun `declarations inside callable and property scopes remain excluded`() {
        val function = producers.kotlin.single { it.name == "native" }
        val property = producers.kotlin.single { it.name == "radius" }
        val local = fixture.symbol("local", owner = function)
        val initializer = fixture.symbol("Initializer", "kotlin.class", owner = property)
        val hidden = fixture.symbol("Hidden", "kotlin.class").copy(visibility = Visibility.LOCAL)
        val nested = fixture.symbol("Nested", "kotlin.class", owner = hidden)
        val parameter = fixture.symbol("input", "kotlin.parameter", owner = function)
        val typeParameter = fixture.symbol("T", "kotlin.type-parameter", owner = function)
        val symbols = producers.kotlin + listOf(local, initializer, hidden, nested, parameter, typeParameter)
        val members = checkNotNull(fixture.map(symbols).explorerSelection(fixture.fileId)).members.orEmpty()

        assertEquals(producers.kotlin.map { it.id.value }.toSet(), members.map { it.symbol }.toSet())
    }

    @Test
    fun `backticked identifiers hide quotes brackets colons and comments in signature fallback`() {
        val names = listOf("don't", "a:b", "a=b", "a(b", "a/*b", "a\"b")

        names.forEach { name ->
            val property = fixture.symbol(name, "kotlin.property").copy(signature = "val `$name`: String")
            val function = fixture.symbol(name).copy(
                id = SymbolId("legacy.$name"),
                signature = "fun `$name`(value: String = \"a)\")",
            )
            val propertyRow = checkNotNull(fixture.map(property).explorerSelection(fixture.fileId)).members.orEmpty()
            val functionRow = checkNotNull(fixture.map(function).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(": String", propertyRow.single().rest, name)
            assertEquals("(value: String = \"a)\")", functionRow.single().rest, name)
        }
    }

    @Test
    fun `Java field type removes the known dollar identifier at the end`() {
        val names = listOf("\$name", "name\$", "na\$me", "String", "\$String")

        names.forEach { name ->
            val field = producers.java.single { it.kind.id == "java.field" }.copy(
                name = name,
                signature = "private String $name",
            )
            val members = checkNotNull(fixture.map(field).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(": String", members.single().rest, name)
        }
    }

    @Test
    fun `all signature readers skip annotations and comments before the known member name`() {
        val function = fixture.symbol("don't").copy(
            id = SymbolId("legacy.function"),
            signature = "@Example(\")\") fun `don't`(value: String = \"a)\")",
        )
        val property = fixture.symbol("don't", "kotlin.property").copy(
            signature = "@Example(\"val fake: = (\") val `don't`: String = \"a: = ()\"",
        )
        val field = producers.java.single { it.kind.id == "java.field" }.copy(
            name = "\$name",
            signature = "private /* \$name ' ) */ String \$name",
        )

        listOf(function to "(value: String = \"a)\")", property to ": String", field to ": String")
            .forEach { (symbol, expected) ->
                val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
                assertEquals(expected, members.single().rest, symbol.kind.id)
            }
    }
}

package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerMemberSignaturesTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `callable rest uses stored parameter types before signature text`() {
        val symbol = fixture.symbol("read").copy(
            signature = "fun read(text: String = \")\")",
        )
        val typed = symbol.copy(id = SymbolId(symbol.id.value.replace("read()", "read(kotlin.String)")))
        val absentSignature = typed.copy(signature = null)

        listOf(typed, absentSignature).forEach { candidate ->
            val members = checkNotNull(fixture.map(candidate).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals("(String)", members.single().rest)
        }
        assertEquals(
            "()",
            checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty().single().rest,
        )
    }

    @Test
    fun `signature fallback ignores parentheses in literals and comments`() {
        val parameters = listOf(
            "(text: String = \")\")",
            "(text: String = \"\\\")\")",
            "(text: String = \"\"\")\"\"\")",
            "(character: Char = ')')",
            "(text: String /* ) /* ( */ ) */)",
            "(text: String // )\n)",
            "(callback: (String) -> Unit)",
        )

        parameters.forEach { expected ->
            val symbol = fixture.symbol("read").copy(id = SymbolId("legacy.read"), signature = "fun read$expected")
            val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(expected, members.single().rest)
        }
    }

    @Test
    fun `property types keep named function parameters and receiver brackets`() {
        val signatures = listOf(
            "val callback: (value: String) -> Unit" to ": (value: String) -> Unit",
            "val <T : Any> List<T>.callback: Map<String, (value: T) -> Unit>" to
                ": Map<String, (value: T) -> Unit>",
            "val callback: (value: String) -> Unit = { value -> println(value) }" to ": (value: String) -> Unit",
        )

        signatures.forEach { (signature, expected) ->
            val symbol = fixture.symbol("callback", "kotlin.property").copy(signature = signature)
            val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(expected, members.single().rest)
        }
    }

    @Test
    fun `Java field types omit modifiers and preserve generic spaces and arrays`() {
        val signatures = listOf(
            "private String name" to ": String",
            "public static final Map<String, List<Integer>> name" to ": Map<String, List<Integer>>",
            "protected String[] name" to ": String[]",
        )

        signatures.forEach { (signature, expected) ->
            val symbol = fixture.symbol("name", "java.field").copy(signature = signature)
            val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(expected, members.single().rest)
        }
    }
}

package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerAnnotatedSignaturesTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `Java field types skip annotations with arguments and modifiers`() {
        val signatures = listOf(
            "@Deprecated private String name" to ": String",
            "@Size(min = 1, max = 3) private String name" to ": String",
            "@SuppressWarnings({\"a\", \"b\"}) public static final Map<String, List<Integer>> name" to
                ": Map<String, List<Integer>>",
            "private @sample.Nullable String[] name" to ": String[]",
            "@Nested(value = @Size(min = 1), text = \"(name)\") private String name" to ": String",
        )

        signatures.forEach { (signature, expected) ->
            val symbol = fixture.symbol("name", "java.field").copy(signature = signature)
            val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(expected, members.single().rest, signature)
        }
    }

    @Test
    fun `Kotlin properties ignore annotation targets and arguments before their type`() {
        val signatures = listOf(
            "@get:JvmName(\"x\") val a: Int",
            "@get:Named(type = \"val fake: Wrong\") val a: Int",
        )

        signatures.forEach { signature ->
            val symbol = fixture.symbol("a", "kotlin.property").copy(signature = signature)
            val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(": Int", members.single().rest)
        }
    }

    @Test
    fun `function parameters skip same named annotations and preserve parameter annotations`() {
        val parameters = "(@Size(min = 1, max = 3) String text)"
        val signatures = listOf(
            "@read(value = \"read(\") public String read$parameters",
            "@get:read(\"x\") fun read$parameters",
        )

        signatures.forEach { signature ->
            val symbol = fixture.symbol("read").copy(id = SymbolId("legacy.read"), signature = signature)
            val members = checkNotNull(fixture.map(symbol).explorerSelection(fixture.fileId)).members.orEmpty()
            assertEquals(parameters, members.single().rest)
        }
    }
}

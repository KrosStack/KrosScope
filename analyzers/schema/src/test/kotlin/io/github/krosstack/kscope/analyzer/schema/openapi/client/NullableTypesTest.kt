package io.github.krosstack.kscope.analyzer.schema.openapi.client

import kotlin.test.Test
import kotlin.test.assertEquals

class NullableTypesTest {
    @Test
    fun `a required property that is nullable has a nullable type and no default`() {
        val files = filesOf(
            schemas(
                "Person:\n  required: [name, nick, alias]\n  properties:\n" +
                    "    name: {type: string, nullable: true}\n" +
                    "    nick: {type: [string, 'null']}\n" +
                    "    alias: {type: string}",
            ),
        )

        assertEquals(
            listOf("alias: kotlin.String", "name: kotlin.String?", "nick: kotlin.String?"),
            files.modelClasses().single().constructor.orEmpty().map { it.written() }.sorted(),
        )
    }
}

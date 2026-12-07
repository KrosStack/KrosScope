package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.lexing.TokenKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConfigScriptTokenizerTest {
    @Test
    fun `regex line terminators and unclosed constructs make the script incomplete`() {
        val endings = listOf("\n", "\r", "\r\n", "\u2028", "\u2029")
        val unclosed = listOf("'open", "\"open", "/* open", "`open", "`a${'$'}{1", "/open", "/[open/", "/a\\")

        (unclosed + endings.flatMap { listOf("/a${it}b/", "/[a${it}b]/", "/a\\${it}b/") }).forEach { text ->
            assertFalse(ConfigScriptTokenizer(text).read().complete, text)
        }
    }

    @Test
    fun `templates without interpolation keep their literal value`() {
        val script = ConfigScriptTokenizer("`out`").read()

        assertTrue(script.complete)
        assertEquals(TokenKind.IDENTIFIER, script.tokens.single().kind)
        assertEquals("out", ConfigLiterals.stringOf(script.tokens.single()))
    }
}

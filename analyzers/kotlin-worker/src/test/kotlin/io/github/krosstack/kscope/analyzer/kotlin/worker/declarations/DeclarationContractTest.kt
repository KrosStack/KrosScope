package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.analyze
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolFlag
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeclarationContractTest {
    private val sources = TemporarySources()

    @AfterTest
    fun cleanUp() = sources.close()

    private fun symbolsOf(text: String): List<Symbol> = analyze(sources.module("Subject.kt" to text)).symbols()

    private fun List<Symbol>.named(name: String) = single { it.qualifiedName == name }

    @Test
    fun `annotations of other packages named like the language ones set no flag`() {
        val symbols = symbolsOf(
            """
            package example

            annotation class Deprecated
            annotation class JvmStatic

            class Holder {
                @Deprecated fun old() {}
                @JvmStatic fun shared() {}
            }
            """.trimIndent(),
        )

        assertFalse(SymbolFlag.DEPRECATED in symbols.named("example.Holder.old").flags)
        assertFalse(SymbolFlag.STATIC in symbols.named("example.Holder.shared").flags)
    }

    @Test
    fun `the language annotations still set their flags`() {
        val symbols = symbolsOf(
            """
            package example

            class Holder {
                @Deprecated("no") fun old() {}
                companion object { @JvmStatic fun shared() {} }
            }
            """.trimIndent(),
        )

        assertTrue(SymbolFlag.DEPRECATED in symbols.named("example.Holder.old").flags)
        assertTrue(SymbolFlag.STATIC in symbols.named("example.Holder.Companion.shared").flags)
    }

    @Test
    fun `whitespace inside a default string literal is kept in the signature`() {
        val symbols = symbolsOf("package example\n\nfun label(value: String = \"two  spaces\") {}\n")

        assertTrue("\"two  spaces\"" in checkNotNull(symbols.named("example.label").signature))
    }

    @Test
    fun `a cut annotation argument is marked as cut`() {
        val long = "x".repeat(LONG_ARGUMENT)
        val symbols = symbolsOf(
            "package example\n\nannotation class Query(val value: String)\n\n@Query(\"$long\") class Dao\n",
        )

        val attributes = symbols.named("example.Dao").attributes
        assertEquals(CUT_LENGTH, attributes.getValue("annotation.Query.value").length)
        assertEquals("true", attributes["annotation.Query.value.truncated"])
    }

    @Test
    fun `nested string literals in a template keep their exact whitespace`() {
        val literal = "\"${'$'}{\"a  b\"}\""
        val symbols = symbolsOf("package example\nfun f(s: String = $literal) {}\n")

        assertEquals("fun f(s: String = $literal)", symbols.named("example.f").signature)
    }

    private companion object {
        const val LONG_ARGUMENT = 600
        const val CUT_LENGTH = 500
    }

    @Test
    fun `a very long default string does not fail the file`() {
        val long = "x".repeat(20_000)
        val symbols = symbolsOf(
            """
            package example

            fun first(text: String = "$long") {}
            fun second() {}
            """.trimIndent(),
        )

        assertTrue(symbols.any { it.qualifiedName == "example.first" })
        assertTrue(symbols.any { it.qualifiedName == "example.second" })
    }
}

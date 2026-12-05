package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.web.WebWorkspace
import io.github.krosstack.kscope.analyzer.schema.web.symbolsOfKind
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.spi.OutputRoot
import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigScriptTriviaTest {
    @Test
    fun `escaped CRLF continuations consume both line ending characters in every quote style`() {
        listOf('\'', '"', '`').forEach { quote ->
            val text = "const marker = ${quote}a\\\r\nb$quote;\nexport default {build:{outDir:'out'}};"
            val script = ConfigScriptTokenizer(text).read()

            assertEquals(true, script.complete, text)
            assertEquals(1, script.tokens.count { it.text == "export" })
            assertOutput("vite", text)
        }
    }

    @Test
    fun `byte order marks are trivia around constant declarations and exports`() {
        val text = "\uFEFFconst\uFEFFconfig = defineConfig({build:{outDir:'out'}});\uFEFFexport default config;\uFEFF"

        assertOutput("vite", text)
        assertBundlerOutputs(prefix = "\uFEFF")
    }

    @Test
    fun `hashbangs preserve outputs for every bundler with or without a byte order mark`() {
        listOf("", "\uFEFF").forEach { prefix ->
            listOf("\n", "\r", "\r\n", "\u2028", "\u2029").forEach { ending ->
                assertBundlerOutputs("$prefix#!/usr/bin/env node$ending")
            }
        }
    }

    @Test
    fun `Unicode line separators in either quote style preserve every bundler output`() {
        listOf('\u2028', '\u2029').forEach { separator ->
            listOf('\'', '"').forEach { quote ->
                assertBundlerOutputs(marker = "define:{marker:${quote}a${separator}b$quote},")
            }
        }
    }

    @Test
    fun `Unicode separators still terminate line comments and constant declarations`() {
        listOf('\u2028', '\u2029').forEach { separator ->
            val text = "const config = defineConfig({build:{outDir:'out'}})// ignored$separator" +
                "export default config;"

            assertOutput("vite", text)
        }
    }

    @Test
    fun `hashbangs cannot conceal mutations or appear after declarations`() {
        val declaration = "const config = defineConfig({build:{outDir:'out'}});"

        listOf("\n", "\r", "\r\n", "\u2028", "\u2029").forEach { ending ->
            assertComputed("#!/usr/bin/env node$ending$declaration config.build.outDir = 'new'; export default config;")
            assertComputed("$declaration #!/usr/bin/env node${ending}export default config;")
        }
    }

    @Test
    fun `a template holding a carriage return leaves an identifier export computed`() {
        listOf("\r", "\r\n").forEach { ending ->
            assertComputed("const config = {build:{outDir:`out${ending}web`}};\nexport default config;")
        }
    }

    @Test
    fun `carriage returns and newlines still make identifier export scripts unreadable`() {
        listOf('\r', '\n').forEach { separator ->
            listOf('\'', '"').forEach { quote ->
                val text = "const config = {build:{outDir:'out'}}; export default config; " +
                    "const marker = ${quote}a${separator}b$quote;"
                val workspace = WebWorkspace(withConfig("vite.config.ts", text))

                assertEquals(emptyList(), workspace.outputRoots())
                assertEquals(
                    null,
                    workspace.produce().symbolsOfKind("npm.package").single().attributes["bundle.output"],
                )
            }
        }
    }

    private fun assertBundlerOutputs(prefix: String = "", marker: String = "") {
        val vite = "${prefix}const config = defineConfig({${marker}build:{outDir:'out'}}); export default config;"

        assertOutput("vite", vite)
        assertOutput("vite", "${prefix}export default {${marker}build:{outDir:'out'}};")
        assertOutput("webpack", "${prefix}module.exports = {${marker}output:{path:'out'}};")
        assertOutput("rollup", "${prefix}export default {${marker}output:{dir:'out'}};")
        val rollup = "${prefix}const config = defineConfig({${marker}output:{dir:'out'}}); export default config;"
        assertOutput("rollup", rollup)
    }

    private fun assertOutput(bundler: String, text: String) {
        val workspace = WebWorkspace(withConfig("$bundler.config.ts", text))
        val facts = workspace.produce()

        assertEquals(listOf(OutputRoot(RepoPath("out"), bundler)), workspace.outputRoots(), text)
        assertEquals("out", facts.symbolsOfKind("npm.package").single().attributes["bundle.output"], text)
        assertEquals(emptyList(), facts.facts().filterIsInstance<Fact.OfDiagnostic>(), text)
    }
}

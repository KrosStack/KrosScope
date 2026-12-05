package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.web.WebWorkspace
import io.github.krosstack.kscope.analyzer.schema.web.symbolsOfKind
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class DirectConfigCompatibilityTest {
    @Test
    fun `a wrapper export cannot read a defineConfig call before the export`() {
        val text = "const unused = defineConfig({build:{outDir:'old'}}); export default wrap({});"

        assertComputed(text)
    }

    @Test
    fun `literal and keyword exports cannot read a defineConfig call before the export`() {
        listOf("null", "false", "true", "this", "typeof\nconfig", "void\n0", "new\nObject")
            .forEach { expression ->
                val text = "const unused = defineConfig({build:{outDir:'old'}}); export default $expression;"

                assertComputed(text)
            }
    }

    @Test
    fun `computed identifier expressions cannot read a defineConfig call before the export`() {
        listOf(
            "|| other", "&& other", "?? other", "+ other", "? other : {}", ", other", "(other)", "[key]", "\n|| other",
        )
            .forEach { tail ->
                val expression = "config $tail"
                val text = "const unused = defineConfig({build:{outDir:'old'}}); export default $expression;"

                assertComputed(text)
            }
    }

    @Test
    fun `factories returning a parameter cannot read a defineConfig call before the export`() {
        listOf("config => config", "(config) => config", "({config}) => config", "defineConfig(config => config)")
            .forEach { factory ->
                val text = "const config = defineConfig({build:{outDir:'old'}}); export default $factory;"

                assertComputed(text)
            }
    }

    @Test
    fun `computed export expressions have no stored directory or discovery root`() {
        listOf("defineConfig(config => config)", "config || {}").forEach { expression ->
            val text = "const config = defineConfig({build:{outDir:'old'}}); export default $expression;"
            val workspace = WebWorkspace(withConfig("vite.config.ts", text))
            val facts = workspace.produce()
            val diagnostics = facts.facts().filterIsInstance<Fact.OfDiagnostic>()

            assertComputed(text)
            assertEquals(emptyList(), workspace.outputRoots())
            assertEquals(null, facts.symbolsOfKind("npm.package").single().attributes["bundle.output"])
            assertEquals(listOf("web.computed-output"), diagnostics.map { it.value.code.value })
        }
    }

    @Test
    fun `identifier export text in a later regular expression preserves the direct output`() {
        val text = "export default {build:{outDir:'out'}}; const marker = /export default config;/;"

        assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `identifier export text in an earlier regular expression has no output as in the original reader`() {
        val text = "const marker = /export default config;/; export default {build:{outDir:'out'}};"

        assertEquals(null, outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `identifier export text in a block comment preserves the direct output`() {
        val direct = "export default {build:{outDir:'out'}};"
        val marker = "/* export default config; */"

        listOf("$marker $direct", "$direct $marker").forEach { text ->
            assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)), text)
        }
    }

    @Test
    fun `identifier export text in each quote kind preserves the direct output`() {
        val direct = "export default {build:{outDir:'out'}};"

        listOf('\'', '"', '`').forEach { quote ->
            val marker = "const marker = ${quote}export default config;$quote;"
            listOf("$marker $direct", "$direct $marker").forEach { text ->
                assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)), text)
            }
        }
    }

    @Test
    fun `an interpolated template preserves the direct output as in the original reader`() {
        val direct = "export default {build:{outDir:'out'}};"
        val marker = "const marker = `value-${'$'}{1} export default config;`;"

        listOf("$marker $direct", "$direct $marker").forEach { text ->
            assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)), text)
        }
    }
}

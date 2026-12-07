package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun vite(text: String) = outputOf(withConfig("vite.config.ts", text))

class ConfigPlacementTest {
    @Test
    fun `a defineConfig call inside the exported expression supplies its object`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "export default mergeConfig(base, defineConfig({build:{outDir:'x'}}));"

        assertEquals("vite x declared", vite(text))
    }

    @Test
    fun `grouping parentheses around the exported call keep its defineConfig object`() {
        val text = "export default (mergeConfig(base, defineConfig({build:{outDir:'x'}})));"

        assertEquals("vite x declared", vite(text))
    }

    @Test
    fun `a defineConfig call before a computed export does not supply its object`() {
        val text = "const c=defineConfig({build:{outDir:'old'}}); export default mergeConfig(c, {});"

        assertComputed(text)
    }

    @Test
    fun `a defineConfig call in the statement after an export without a semicolon does not supply its object`() {
        val text = "const config={build:{outDir:'old'}}; config.build.outDir='new'; export default config\n" +
            "const unused=defineConfig({build:{outDir:'wrong'}});"

        assertComputed(text)
    }

    @Test
    fun `a defineConfig call after the exported call does not supply its object`() {
        val text = "export default mergeConfig(base, {})\nconst unused=defineConfig({build:{outDir:'wrong'}});"

        assertComputed(text)
    }

    @Test
    fun `a defineConfig call without a visible export leaves the output computed`() {
        assertComputed("const c=defineConfig({build:{outDir:'old'}});")
    }

    @Test
    fun `a script without an export or defineConfig call has no config object`() {
        val tokens = ConfigScriptTokenizer("const unused={};").read().tokens

        assertEquals(ConfigObjectLookup.Missing, ConfigObjectLocator(tokens).lookup())
    }

    @Test
    fun `the exported config decides, not a helper call of defineConfig written before it`() {
        val text = """
            import { defineConfig } from "vite";
            const unused = defineConfig({ build: { outDir: "old" } });
            export default defineConfig({ build: { outDir: "new" } });
        """.trimIndent()

        assertEquals("vite new declared", vite(text))
    }

    @Test
    fun `a config exported by name is the call of defineConfig that makes it`() {
        val text = """
            import { defineConfig } from "vite";
            const config = defineConfig({ build: { outDir: "made" } });
            export default config;
        """.trimIndent()

        assertEquals("vite made declared", vite(text))
    }

    @Test
    fun `a computed property name that is a string literal names its property`() {
        assertEquals("vite public declared", vite(viteConfig("""['build']: { outDir: "public" }""")))
        assertEquals("vite public declared", vite(viteConfig("""build: { ["outDir"]: "public" }""")))
    }

    @Test
    fun `a computed property name that is an expression may name any property`() {
        assertNull(vite(viteConfig("""[section]: { outDir: "public" }""")))
    }
}

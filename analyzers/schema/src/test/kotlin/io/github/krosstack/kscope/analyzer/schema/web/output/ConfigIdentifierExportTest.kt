package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigIdentifierExportTest {
    @Test
    fun `the exported constant selects its own initializer instead of the first call`() {
        val text = """
            const unused = defineConfig({ build: { outDir: 'old' } })
            const config = defineConfig({ build: { outDir: 'new' } })
            export default config
        """.trimIndent()

        assertEquals("vite new declared", outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `constant objects and defineConfig objects keep their directory`() {
        listOf("{ build: { outDir: 'out' } }", "defineConfig({ build: { outDir: 'out' } })").forEach { value ->
            val text = "import { defineConfig } from 'vite'; const config = $value; export default config;"

            assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)), value)
        }
    }

    @Test
    fun `literal arrays numbers booleans and noninterpolated templates remain readable`() {
        val text = "const config = defineConfig({build: {outDir: `out`, sourcemap: true}, " +
            "values: [null, 1, 0.5, false, {text: '\${'}]}); export default config;"

        assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `an export before the constant declaration is unresolved`() {
        val text = "export default config; const config = defineConfig({build: {outDir: 'out'}});"

        assertComputed(text)
    }

    @Test
    fun `a literal constant keeps vite root and bundler defaults`() {
        val text = "const config = {root: 'frontend', build: {sourcemap: true}}; export default config;"

        assertEquals("vite frontend/dist default", outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `rollup also resolves an exported constant`() {
        val text = "const config = {output: {dir: 'lib'}}; export default config;"

        assertEquals("rollup lib declared", outputOf(withConfig("rollup.config.mjs", text)))
    }

    @Test
    fun `comments and quoted strings do not declare or mutate the exported name`() {
        val text = """
            import { defineConfig } from 'vite'
            // const config = defineConfig({build: {outDir: 'wrong'}})
            const config = defineConfig({
                define: {text: 'config.build.outDir = "wrong"; export default other'},
                build: {outDir: 'out'} /* config.build.outDir = 'wrong' */
            })
            export default config
        """.trimIndent()

        assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)))
    }
}

internal fun assertComputed(text: String) {
    assertEquals(ConfigSetting.Computed, ConfigTokens(text).topLevel("build"), text)
    assertEquals(null, outputOf(withConfig("vite.config.ts", text)), text)
}

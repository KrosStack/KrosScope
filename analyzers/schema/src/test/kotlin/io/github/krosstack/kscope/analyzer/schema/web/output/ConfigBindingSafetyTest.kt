package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigBindingSafetyTest {
    @Test
    fun `mutating a constant object leaves its exported output unknown`() {
        val text = "const cfg = {build: {outDir: 'old'}}; cfg.build.outDir = 'new'; export default cfg;"

        assertEquals(null, outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `an alias can mutate the exported object`() {
        val text = "const cfg = {build: {outDir: 'old'}}; const alias = cfg; " +
            "alias.build.outDir = 'new'; export default cfg;"

        assertEquals(null, outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `a call can mutate the exported object`() {
        val text = "const cfg = {build: {outDir: 'old'}}; change(cfg); export default cfg;"

        assertEquals(null, outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `factory parameters shadow top level constants`() {
        listOf("cfg => cfg", "(cfg) => cfg", "({cfg}) => cfg", "defineConfig(cfg => cfg)").forEach { factory ->
            val text = "const cfg = {build: {outDir: 'wrong'}}; export default $factory;"

            assertEquals(null, outputOf(withConfig("vite.config.ts", text)), factory)
        }
    }
}

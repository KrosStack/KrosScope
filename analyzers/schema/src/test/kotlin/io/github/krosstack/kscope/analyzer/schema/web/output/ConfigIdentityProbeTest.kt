package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigIdentityProbeTest {
    @Test
    fun `a ternary branch identifier is not an object property`() {
        val text = "const build = {}; export default { define: flag ? build : { outDir: 'fake' } };"

        assertEquals("vite dist default", outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `the fallback property scan also excludes ternary operands`() {
        val config = ConfigTokens("define: flag ? build : { outDir: 'fake' }")

        assertEquals(ConfigSetting.Absent, config.first("build"))
    }
}

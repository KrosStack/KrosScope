package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigNumericLiteralTest {
    @Test
    fun `a numeric literal of thousands of digits leaves the output computed without an error`() {
        val digits = "7".repeat(5_000)

        assertComputed("const config=defineConfig({build:{outDir:'out'},n:$digits}); export default config;")
    }

    @Test
    fun `JavaScript numeric literals in unrelated options preserve the exported directory`() {
        listOf(
            "1e3", "1.5E-3", ".5", "5.", "0xFF", "0o17", "0b11", "1_000", "10n",
            "0", "0n", "1E+3", "5.e2", "0Xf_Fn", "0O1_7n", "0B1_1n", "1_000.5_0e1_0",
        ).forEach { number ->
            assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", configWith(number))), number)
        }
    }

    @Test
    fun `malformed numeric literals and signed expressions make the script unreadable`() {
        listOf(
            "1e", "0x", "1__0", "1.2.3", "1e+", "0o8", "0b2", "1_", "0x_FF", "1_n", "1.0n", "1e3n",
            "01", "01n", "0_1", "1._0", "1e_3", "-1", "+1",
        ).forEach { number ->
            assertComputed(configWith(number))
        }
    }

    private fun configWith(number: String): String =
        "const config=defineConfig({build:{outDir:'out',chunkSizeWarningLimit:$number}}); export default config;"
}

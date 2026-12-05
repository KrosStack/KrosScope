package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigExportSelectionTest {
    @Test
    fun `a negated statement after a mutated identifier export leaves its output computed`() {
        val text = "const config=defineConfig({build:{outDir:'old'}}); " +
            "config.build.outDir='new'; export default config\n!0;"

        assertComputed(text)
    }

    @Test
    fun `division after an increment cannot conceal a mutation and identifier export`() {
        val text = "const config=defineConfig({build:{outDir:'old'}}); let n=0; " +
            "n++ / 2; config.build.outDir='new'; export default config / 2;"

        assertComputed(text)
    }

    @Test
    fun `five thousand nested interpolated templates leave identifier output computed without overflowing`() {
        val template = "`value-${'$'}{".repeat(5_000) + "0" + "}`".repeat(5_000)
        val text = "const config=defineConfig({build:{outDir:'old'}}); " +
            "const marker=$template; export default config;"

        assertComputed(text)
    }

    @Test
    fun `the first direct export retains its output before a later bare identifier export`() {
        val text = "export default {build:{outDir:'out'}}; export default config;"

        assertEquals("vite out declared", outputOf(withConfig("vite.config.ts", text)))
    }

    @Test
    fun `an export call cannot read a defineConfig call before the export`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "export default config(); export default config;"

        assertComputed(text)
    }

    @Test
    fun `an export concealed by Kotlin template interpretation cannot read an earlier defineConfig call`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "const marker=\"${'$'}{\"; export default {build:{outDir:'out'}}; export default config;"

        assertComputed(text)
    }

    @Test
    fun `an identifier export visible after a slash expression never selects the first defineConfig`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "const marker=1/2; export default config;"

        assertComputed(text)
    }

    @Test
    fun `an identifier export visible after an interpolated template never selects the first defineConfig`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "const marker=`value-${'$'}{1}`; export default config;"

        assertComputed(text)
    }

    @Test
    fun `an identifier export concealed by slash quotes never selects the first defineConfig`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "const marker=/['\"]/; export default config;"

        assertComputed(text)
    }

    @Test
    fun `an identifier export concealed by a quoted backtick in a template never selects the first defineConfig`() {
        val text = "const unused=defineConfig({build:{outDir:'old'}}); " +
            "const marker=`outer-${'$'}{'`'}`; export default config;"

        assertComputed(text)
    }
}

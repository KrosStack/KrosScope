package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.web.WebWorkspace
import io.github.krosstack.kscope.analyzer.schema.web.symbolsOfKind
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.spi.OutputRoot
import kotlin.test.Test
import kotlin.test.assertEquals

private const val IMPORT = "import {defineConfig} from 'vite';"
private const val UNUSED = "const unused=defineConfig({build:{outDir:'out'}});"
private const val CONFIG = "const config=defineConfig({build:{outDir:'old'}});"
private const val DIRECT = "export default {build:{outDir:'out'}};"
private const val REGEX = "const marker=/['\"]/;"

class ConfigScriptExportTest {
    @Test
    fun `an export concealed by slash quotes cannot use a defineConfig call before it`() {
        assertComputed("$IMPORT $UNUSED $REGEX $DIRECT /* export default ignored; */")
        assertComputed("$IMPORT $UNUSED /* export default ignored; */ $REGEX $DIRECT")
        assertOutput("$IMPORT $UNUSED $DIRECT $REGEX /* export default ignored; */")
        assertOutput("$IMPORT $UNUSED /* export default ignored; */ $DIRECT $REGEX")
    }

    @Test
    fun `comment trivia and final line comments cannot hide mutated identifier exports beside regexes`() {
        listOf("export /*comment*/ default config;", "export default config // final").forEach { export ->
            val mutation = "config.build.outDir='new';"

            assertComputed("$IMPORT $CONFIG $REGEX $mutation $export")
            assertComputed("$IMPORT $CONFIG $mutation $export\n$REGEX")
        }
    }

    @Test
    fun `identifier exports beside regular expressions cannot read an earlier defineConfig call`() {
        val markers = listOf(
            "/export default config;/",
            "/export default config;['\"/*//]/g",
            "/[/]/",
            "/a\\/b/gi",
        )

        markers.forEach { literal ->
            val marker = "const marker=$literal;"

            assertComputed("$IMPORT $CONFIG $marker export /* c */ default config;")
            assertComputed("$IMPORT $CONFIG export default config // final\n$marker")
        }
    }

    @Test
    fun `interpolated assignments cannot publish the old identifier output`() {
        val marker = "const marker=`value-${'$'}{config.build.outDir='new'}`;"

        assertComputed("$IMPORT $CONFIG $marker export /* c */ default config;")
        assertComputed("$IMPORT $CONFIG export default config // final\n$marker")
        assertOutput("$IMPORT $UNUSED $marker $DIRECT")
        assertOutput("$IMPORT $UNUSED $DIRECT $marker")
    }

    @Test
    fun `unsupported slash expressions use the original tokens without an earlier defineConfig fallback`() {
        val misjudged = "if (ready) /['\"]/;"
        val unclosed = "const marker=/unclosed;"

        listOf(misjudged, unclosed).forEach { marker ->
            assertEquals(false, ConfigScriptTokenizer(marker).read().complete, marker)
            assertComputed("$IMPORT $CONFIG $marker export default config;")
            assertComputed("$IMPORT $CONFIG export default config; $marker")
            assertOutput("$IMPORT $UNUSED $DIRECT $marker")
        }
        assertComputed("$IMPORT $UNUSED $misjudged $DIRECT")
        assertOutput("$IMPORT $UNUSED $unclosed $DIRECT")
    }

    @Test
    fun `rollup identifier exports share the lexical safety and direct compatibility rules`() {
        val config = "const config=defineConfig({output:{dir:'old'}});"
        val marker = "const marker=`value-${'$'}{config.output.dir='new'}`;"
        val text = "import {defineConfig} from 'rollup'; $config $REGEX $marker export /* c */ default config;"

        assertEquals(ConfigSetting.Computed, ConfigTokens(text).topLevel("output"))
        assertEquals(null, outputOf(withConfig("rollup.config.ts", text)))
        val unused = "const unused=defineConfig({output:{dir:'out'}});"
        val direct = "$unused $REGEX export default {output:{dir:'out'}}; /* export default ignored; */"

        assertEquals(ConfigSetting.Computed, ConfigTokens(direct).topLevel("output"))
        assertEquals(null, outputOf(withConfig("rollup.config.ts", direct)))
    }

    @Test
    fun `webpack assignments share the lexical safety and direct compatibility rules`() {
        val config = "const config=defineConfig({output:{path:'old'}});"
        val export = "module.exports=config;"
        val mutation = "config.output.path='new';"

        listOf("$REGEX $mutation $export", "$mutation $export $REGEX").forEach { body ->
            val text = "$config $body"

            assertEquals(ConfigSetting.Computed, ConfigTokens(text).topLevel("output"), text)
            assertEquals(null, outputOf(withConfig("webpack.config.ts", text)), text)
        }
        val unused = "const unused=defineConfig({output:{path:'out'}});"
        val direct = "module.exports={output:{path:'out'}};"

        val concealed = "$unused $REGEX $direct /* export default ignored; */"

        assertEquals(ConfigSetting.Computed, ConfigTokens(concealed).topLevel("output"))
        assertEquals(null, outputOf(withConfig("webpack.config.ts", concealed)))
        assertEquals("webpack out declared", outputOf(withConfig("webpack.config.ts", "$unused $direct $REGEX")))
    }

    private fun assertOutput(text: String) {
        val workspace = WebWorkspace(mapOf("package.json" to PLAIN_MANIFEST, "vite.config.ts" to text))
        val facts = workspace.produce()

        assertEquals(listOf(OutputRoot(RepoPath("out"), "vite")), workspace.outputRoots(), text)
        assertEquals("out", facts.symbolsOfKind("npm.package").single().attributes["bundle.output"], text)
        assertEquals(emptyList(), facts.facts().filterIsInstance<Fact.OfDiagnostic>(), text)
    }

    private fun assertComputed(text: String) {
        val workspace = WebWorkspace(mapOf("package.json" to PLAIN_MANIFEST, "vite.config.ts" to text))
        val facts = workspace.produce()
        val diagnostics = facts.facts().filterIsInstance<Fact.OfDiagnostic>()

        assertEquals(ConfigSetting.Computed, ConfigTokens(text).topLevel("build"), text)
        assertEquals(emptyList(), workspace.outputRoots(), text)
        assertEquals(null, facts.symbolsOfKind("npm.package").single().attributes["bundle.output"], text)
        assertEquals(listOf("web.computed-output"), diagnostics.map { it.value.code.value }, text)
    }
}

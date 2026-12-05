package io.github.krosstack.kscope.analyzer.schema.web.output

import kotlin.test.Test
import kotlin.test.assertEquals

private const val DECLARATION = "const config = defineConfig({build: {outDir: 'old'}});"

class ConfigIdentifierSafetyTest {
    @Test
    fun `writes and escapes before or after the export make its object computed`() {
        val changes = listOf(
            "config.build.outDir = 'new';",
            "config['build']['outDir'] = 'new';",
            "delete config.build.outDir;",
            "config.build.outDir += 'new';",
            "config = other;",
            "Object.assign(config.build, {outDir: 'new'});",
            "const alias = config; alias.build.outDir = 'new';",
            "change(config);",
        )

        changes.forEach { change ->
            assertComputed("$DECLARATION $change export default config;")
            assertComputed("$DECLARATION export default config; $change")
        }
    }

    @Test
    fun `nested scopes make identifier exports computed`() {
        assertComputed("$DECLARATION function f(config) {} export default config;")
        assertComputed("$DECLARATION { const config = {}; } export default config;")
    }

    @Test
    fun `an initializer continued by an operator is computed`() {
        listOf("|| other", "&& other", "?? other", "+ other", "? other : {}", ", other", "(other)", "[key]")
            .forEach { tail ->
                assertComputed("const config = defineConfig({build: {outDir: 'old'}}) $tail; export default config;")
            }
        assertComputed("const config = defineConfig({build: {outDir: 'old'}})\n|| other; export default config;")
    }

    @Test
    fun `template expressions cannot hide writes even inside otherwise unused values`() {
        val template = "`value-${'$'}{config.build.outDir = 'new'}`"

        assertComputed("$DECLARATION const text = $template; export default config;")
        assertComputed("$DECLARATION const other = {text: $template}; export default config;")
        assertComputed("$DECLARATION export default config; const other = {text: $template};")
    }

    @Test
    fun `unreadable lexical forms still make identifier exports computed`() {
        listOf(
            "const marker = /['\"]/;",
            "const marker = /a\\/b/;",
            "const marker = `outer-${'$'}{`inner-${'$'}{1}`}`;",
            "<!-- marker\n--> marker",
        ).forEach { oddity ->
            assertComputed("$oddity\n$DECLARATION export default config;")
            assertComputed("$DECLARATION export default config;\n$oddity")
        }
    }

    @Test
    fun `JavaScript strings and comments cannot conceal executable statements from the grammar`() {
        val text = "const config = defineConfig({build: {outDir: 'old'}}); " +
            "const other = {text: \"${'$'}{\"}; config.build.outDir = 'new'; export default config;"

        assertComputed(text)
        assertComputed("$DECLARATION /* outer /* inner */ config.build.outDir = 'new'; export default config;")
    }

    @Test
    fun `an earlier exports assignment retains the original reading`() {
        val commonJs = "helper.exports = {build: {outDir: 'wrong'}}; $DECLARATION export default config;"

        assertEquals("vite wrong declared", outputOf(withConfig("vite.config.ts", commonJs)))
    }

    @Test
    fun `duplicate missing mutable and computed declarations are not resolved`() {
        assertComputed("$DECLARATION const config = {}; export default config;")
        assertComputed("$DECLARATION export default missing;")
        assertComputed("let config = defineConfig({build: {outDir: 'old'}}); export default config;")
        assertComputed("const config = makeConfig(); export default config;")
        assertComputed("$DECLARATION export default config; export default config;")
    }

    @Test
    fun `unclosed literals malformed objects and missing statement boundaries are computed`() {
        assertComputed("$DECLARATION export default config; /* unclosed")
        assertComputed("const config = defineConfig({build: {outDir: 'old}}); export default config;")
        assertComputed("const config = defineConfig({build: {outDir: 'old'}]); export default config;")
        assertComputed("const config = defineConfig({build: {outDir: 'old'}})export default config;")
        assertComputed("const default = defineConfig({build: {outDir: 'old'}}); export default default;")
    }

    @Test
    fun `calls accessors spreads and computed keys in initializers are outside the literal grammar`() {
        assertComputed("const config = {build: {outDir: 'old'}, plugin: change()}; export default config;")
        assertComputed("const config = {build: {outDir: 'old'}, get x() {return 1}}; export default config;")
        assertComputed("const config = {build: {outDir: 'old'}, ...other}; export default config;")
        assertComputed("const config = {build: {outDir: 'old'}, [change()]: 1}; export default config;")
        assertComputed("const config = {__proto__: {build: {outDir: 'old'}}}; export default config;")
    }
}

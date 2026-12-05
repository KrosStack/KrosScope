package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.web.WebWorkspace
import io.github.krosstack.kscope.analyzer.schema.web.symbolsOfKind
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.spi.OutputRoot
import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigIdentifierFactsTest {
    @Test
    fun `discovery and package facts use the exported initializer`() {
        val text = "const unused = defineConfig({build: {outDir: 'old'}}); " +
            "const config = defineConfig({build: {outDir: 'new'}}); export default config;"
        val workspace = WebWorkspace(withConfig("vite.config.ts", text))
        val facts = workspace.produce()

        assertEquals(listOf(OutputRoot(RepoPath("new"), "vite")), workspace.outputRoots())
        assertEquals("new", facts.symbolsOfKind("npm.package").single().attributes["bundle.output"])
        assertEquals(emptyList(), facts.facts().filterIsInstance<Fact.OfDiagnostic>())
    }

    @Test
    fun `computed exports have no discovery root or stored directory and leave a diagnostic`() {
        val declaration = "const config = defineConfig({build: {outDir: 'old'}});"
        listOf(
            "$declaration config.build.outDir = 'new'; export default config;",
            "$declaration const text = `x-${'$'}{config.build.outDir = 'new'}`; export default config;",
        ).forEach { text ->
            val workspace = WebWorkspace(withConfig("vite.config.ts", text))
            val facts = workspace.produce()
            val note = facts.facts().filterIsInstance<Fact.OfDiagnostic>().single().value

            assertEquals(emptyList(), workspace.outputRoots(), text)
            assertEquals(null, facts.symbolsOfKind("npm.package").single().attributes["bundle.output"], text)
            assertEquals("web.computed-output", note.code.value)
            assertEquals("vite.config.ts", note.location?.artifact?.path?.value)
            assertEquals(DiagnosticSeverity.INFO, note.severity)
        }
    }
}

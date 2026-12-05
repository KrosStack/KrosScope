package io.github.krosstack.kscope.analyzer.schema.web

import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.analyzer.schema.web.map.SourceMapReader
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class SourceMapVersionProbeTest {
    @Test
    fun `unsupported source map versions emit an invalid map note instead of exact links`() {
        val map = """{"version":2,"file":"index.js","sources":["../../src/main.ts"]}"""
        val files = tasktideWeb + ("dist/assets/index.js.map" to map)
        val facts = WebWorkspace(files, listOf("dist")).produce().facts()

        assertEquals(emptyList(), facts.relationships())
        assertEquals(
            listOf("web.invalid-source-map"),
            facts.filterIsInstance<Fact.OfDiagnostic>().map { it.value.code.value },
        )
    }

    @Test
    fun `a source map version is a number rather than a string`() {
        assertEquals(null, SourceMapReader.read("""{"version":"3","sources":["a.ts"]}"""))
    }
}

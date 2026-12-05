package io.github.krosstack.kscope.analyzer.schema.web

import io.github.krosstack.kscope.analyzer.schema.Render
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

private const val MAP_PATH = "dist/assets/index.js.map"

private fun linked(map: String): List<String> {
    val workspace = WebWorkspace(tasktideWeb + (MAP_PATH to map), listOf("dist"))
    return workspace.produce().facts().relationships()
        .map { Render.node((it.resolution as Resolution.Resolved).target) }
}

class SourceMapIntegrityTest {
    @Test
    fun `a map that begins with the security prefix is a source map and links its sources`() {
        val targets = linked(")]}'\n" + TASKTIDE_MAP)

        assertEquals(2, targets.size)
    }

    @Test
    fun `a map whose file cannot be resolved does not link the bundle next to it`() {
        listOf("/external.js", "https://cdn.example/index.js", "../../../../index.js").forEach { file ->
            assertEquals(emptyList(), linked(mapJson(listOf("../../src/main.ts"), file = file)), file)
        }
    }

    @Test
    fun `a map cut inside a source does not link the file that the cut name happens to match`() {
        val cut = """{"version":3,"file":"index.js","sources":["../../src/tasks.ts","../../src/main.ts"""

        assertEquals(1, linked(cut).size)
    }
}

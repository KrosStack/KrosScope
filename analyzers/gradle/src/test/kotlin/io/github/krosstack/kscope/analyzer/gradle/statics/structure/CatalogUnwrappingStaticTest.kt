package io.github.krosstack.kscope.analyzer.gradle.statics.structure

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class CatalogUnwrappingStaticTest {
    private fun provided(expression: String): BuildModelResult.Provided = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':app'\n")
        tree.write(
            "gradle/libs.versions.toml",
            "[libraries]\njunit = \"junit:junit:4.13.2\"\n[bundles]\ntesting = [\"junit\"]\n",
        )
        val dependency = ScriptCall(
            "testImplementation",
            null,
            listOf(ScriptArgument(null, null, expression)),
            emptyList(),
            emptyMap(),
            TextRange(3, 5, 3, 80),
        )
        tree.writeKotlinScript(
            "app/build.gradle.kts",
            block("plugins", literalCall("id", "java-library")),
            block("dependencies", dependency),
        )
        tree.provided()
    }

    private fun assertResolved(expression: String, section: String, accessor: String) {
        val result = provided(expression)
        val edges = result.edgesOf(":app")
        val facts = CatalogFacts(result)

        assertEquals(
            listOf(Resolution.Resolved(NodeRef.OfExternal("maven:junit:junit"), Certainty.HEURISTIC)),
            edges.map { it.resolution },
        )
        assertEquals("4.13.2", edges.single().attributes["version"])
        assertEquals("testImplementation", edges.single().attributes["configuration"])
        assertEquals(
            listOf(facts.symbol(section, accessor).id to 3),
            facts.targetsOf("app/build.gradle.kts"),
        )
        assertEquals(emptyList(), result.problems("gradle.static.dependency-not-analysed"))
    }

    @Test
    fun `a library lookup unwrapped through its optional and provider emits an edge and reference`() {
        assertResolved("catalog.findLibrary(\"junit\").get().get()", "library", "junit")
    }

    @Test
    fun `a library lookup on a named catalog emits its edge and reference`() {
        assertResolved("catalogs.named(\"libs\").findLibrary(\"junit\").get()", "library", "junit")
    }

    @Test
    fun `a bundle lookup unwrapped through its optional and provider emits its edges and reference`() {
        assertResolved("catalog.findBundle(\"testing\").get().get()", "bundle", "testing")
    }
}

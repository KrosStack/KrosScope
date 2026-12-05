package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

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

class CollectionTreeFilterStaticTest {
    private fun provided(expression: String): BuildModelResult.Provided = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':app'\n")
        val dependency = ScriptCall(
            "implementation",
            null,
            listOf(ScriptArgument(null, null, expression)),
            emptyList(),
            emptyMap(),
            TextRange(3, 5, 3, 100),
        )
        tree.writeKotlinScript(
            "app/build.gradle.kts",
            block("plugins", literalCall("id", "java-library")),
            block("dependencies", dependency),
        )
        tree.provided()
    }

    private fun assertResolved(include: String, exclude: String, expected: Pair<String?, String?>) {
        val expression = """fileTree(mapOf("dir" to "libs", "include" to $include, "exclude" to $exclude))"""
        val result = provided(expression)
        val edges = result.edgesOf(":app")

        assertEquals(
            listOf(Resolution.Resolved(NodeRef.OfExternal("file:app/libs/"), Certainty.EXACT)),
            edges.map { it.resolution },
        )
        assertEquals("libs", edges.single().attributes["path"])
        assertEquals(expected.first, edges.single().attributes["tree.include"])
        assertEquals(expected.second, edges.single().attributes["tree.exclude"])
        assertEquals(emptyList(), result.problems("gradle.static.dependency-not-analysed"))
    }

    @Test
    fun `mutable lists keep literal file tree filters`() {
        assertResolved("""mutableListOf("*.jar")""", """mutableListOf("old/**")""", "*.jar" to "old/**")
    }

    @Test
    fun `array lists keep literal file tree filters`() {
        assertResolved("""arrayListOf("*.jar")""", """arrayListOf("old/**")""", "*.jar" to "old/**")
    }

    @Test
    fun `linked sets keep literal file tree filters`() {
        assertResolved("""linkedSetOf("*.jar")""", """linkedSetOf("old/**")""", "*.jar" to "old/**")
    }

    @Test
    fun `the remaining element collection factories keep literal file tree filters`() {
        val factories = listOf(
            "listOf",
            "setOf",
            "mutableSetOf",
            "hashSetOf",
            "sortedSetOf",
            "arrayOf",
            "listOfNotNull",
            "setOfNotNull",
        )

        for (factory in factories) {
            assertResolved("""$factory("*.jar")""", """$factory("old/**")""", "*.jar" to "old/**")
        }
    }

    @Test
    fun `empty collection factories keep the file tree without filters`() {
        for (factory in listOf("emptyList", "emptySet")) {
            assertResolved("$factory()", "$factory()", null to null)
        }
    }
}

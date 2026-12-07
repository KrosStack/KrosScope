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

class MapFileTreeStaticTest {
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

    private fun assertResolved(expression: String) {
        val result = provided(expression)
        val edges = result.edgesOf(":app")

        assertEquals(
            listOf(Resolution.Resolved(NodeRef.OfExternal("file:app/libs/"), Certainty.EXACT)),
            edges.map { it.resolution },
        )
        assertEquals("libs", edges.single().attributes["path"])
        assertEquals("*.jar", edges.single().attributes["tree.include"])
        assertEquals(emptyList(), result.problems("gradle.static.dependency-not-analysed"))
    }

    @Test
    fun `a linked map keeps its literal directory and file filters`() {
        assertResolved("""fileTree(linkedMapOf("dir" to "libs", "include" to listOf("*.jar")))""")
    }

    @Test
    fun `a mutable map keeps its literal directory and file filters`() {
        assertResolved("""fileTree(mutableMapOf("dir" to "libs", "include" to listOf("*.jar")))""")
    }

    @Test
    fun `a map with explicit type arguments keeps its literal directory and file filters`() {
        assertResolved("""fileTree(mapOf<String, Any>("dir" to "libs", "include" to listOf("*.jar")))""")
    }
}

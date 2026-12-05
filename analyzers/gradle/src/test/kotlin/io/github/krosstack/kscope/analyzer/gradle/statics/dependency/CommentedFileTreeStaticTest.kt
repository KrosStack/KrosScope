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

class CommentedFileTreeStaticTest {
    private fun provided(expression: String): BuildModelResult.Provided = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':app'\n")
        val dependency = ScriptCall(
            "implementation",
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

    private fun assertResolved(expression: String, include: String? = null) {
        val result = provided(expression)
        val edges = result.edgesOf(":app")

        assertEquals(
            listOf(Resolution.Resolved(NodeRef.OfExternal("file:app/libs/"), Certainty.EXACT)),
            edges.map { it.resolution },
        )
        assertEquals("libs", edges.single().attributes["path"])
        assertEquals(include, edges.single().attributes["tree.include"])
        assertEquals(emptyList(), result.problems("gradle.static.dependency-not-analysed"))
    }

    @Test
    fun `a comment before a literal tree directory keeps its dependency edge`() {
        assertResolved("fileTree(/* bundled */ \"libs\")")
    }

    @Test
    fun `comments around a literal tree directory preserve its trailing comma and filters`() {
        assertResolved("fileTree(/* bundled */ \"libs\" /* directory */, /* end */) { include(\"*.jar\") }", "*.jar")
    }

    @Test
    fun `line comments around a literal tree directory keep its dependency edge`() {
        assertResolved("fileTree(// bundled\n\"libs\" // directory\n)")
    }

    @Test
    fun `a comment after a Groovy named directory keeps its dependency edge`() {
        assertResolved("fileTree(dir: 'libs' /* bundled */)")
    }
}

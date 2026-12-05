package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

class GroovyCommentedFileTreeStaticTest {
    private fun assertResolved(expression: String, include: String? = null) {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':app'\n")
            tree.write(
                "app/build.gradle",
                "plugins { id 'java-library' }\ndependencies { implementation($expression) }\n",
            )
            val result = tree.provided()
            val edges = result.edgesOf(":app")

            assertEquals(
                listOf(Resolution.Resolved(NodeRef.OfExternal("file:app/libs/"), Certainty.EXACT)),
                edges.map { it.resolution },
            )
            assertEquals("libs", edges.single().attributes["path"])
            assertEquals(include, edges.single().attributes["tree.include"])
            assertEquals(emptyList(), result.problems("gradle.static.dependency-not-analysed"))
        }
    }

    @Test
    fun `an opening delimiter in a Groovy argument comment keeps its tree dependency`() {
        assertResolved("fileTree(/* vendored libs/* */ 'libs')")
    }
}

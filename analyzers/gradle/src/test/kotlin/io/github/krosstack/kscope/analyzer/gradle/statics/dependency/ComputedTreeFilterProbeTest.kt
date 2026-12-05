package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

class ComputedTreeFilterProbeTest {
    private fun assertUnread(expression: String) {
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write(
                "app/build.gradle",
                "plugins { id 'java-library' }\ndef patternsFor(flavor) { ['*.jar'] }\n" +
                    "dependencies { implementation $expression }\n",
            )

            val provided = tree.provided()

            assertEquals(
                Resolution.Unresolved(expression, ReasonCode("gradle.static.dependency-not-analysed")),
                provided.edgesOf(":app").single().resolution,
            )
            assertEquals(
                listOf("The dependency notation '$expression' cannot be resolved statically."),
                provided.problems("gradle.static.dependency-not-analysed").map { it.message },
            )
        }
    }

    @Test
    fun `a function producing include patterns is left unread and reported`() {
        assertUnread("fileTree(dir: 'libs', include: patternsFor('release'))")
    }

    @Test
    fun `a function producing exclude patterns is left unread and reported`() {
        assertUnread("fileTree(dir: 'libs', exclude: patternsFor('release'))")
    }
}

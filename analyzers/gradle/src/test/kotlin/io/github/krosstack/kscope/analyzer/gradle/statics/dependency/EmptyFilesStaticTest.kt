package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import kotlin.test.Test
import kotlin.test.assertEquals

class EmptyFilesStaticTest {
    @Test
    fun `an empty files collection emits no dependency or diagnostic`() {
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write("app/build.gradle", "dependencies { implementation(files()) }")

            val provided = tree.provided()

            assertEquals(emptyList(), provided.edgesOf(":app"))
            assertEquals(emptyList(), provided.problems("gradle.static.dependency-not-analysed"))
        }
    }
}

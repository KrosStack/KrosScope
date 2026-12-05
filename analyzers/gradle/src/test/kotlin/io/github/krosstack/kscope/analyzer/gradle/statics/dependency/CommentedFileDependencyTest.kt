package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class CommentedFileDependencyTest {
    @Test
    fun `a kotlin outline with commented file arguments emits both dependencies`() {
        StaticWorkspace("dependencies-kotlin").use { tree ->
            val expression = """files("libs/a.jar", /* vendored */ "libs/b.jar")"""
            val call = ScriptCall(
                "implementation",
                null,
                listOf(ScriptArgument(null, null, expression)),
                emptyList(),
                emptyMap(),
                TextRange(2, 5, 2, 80),
            )
            tree.writeKotlinScript(
                "app/build.gradle.kts",
                block("plugins", literalCall("id", "java-library")),
                block("dependencies", call),
            )

            val edges = tree.provided().edgesOf(":app")

            assertEquals(
                listOf("file:app/libs/a.jar", "file:app/libs/b.jar"),
                edges.map { ((it.resolution as Resolution.Resolved).target as NodeRef.OfExternal).coordinate }.sorted(),
            )
        }
    }

    @Test
    fun `a groovy build with commented file arguments emits both dependencies`() {
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write(
                "app/build.gradle",
                "plugins { id 'java-library' }\n" +
                    "dependencies { implementation files('libs/a.jar', /* vendored */ 'libs/b.jar') }",
            )

            val edges = tree.provided().edgesOf(":app")

            assertEquals(
                listOf("file:app/libs/a.jar", "file:app/libs/b.jar"),
                edges.map { ((it.resolution as Resolution.Resolved).target as NodeRef.OfExternal).coordinate }.sorted(),
            )
        }
    }
}

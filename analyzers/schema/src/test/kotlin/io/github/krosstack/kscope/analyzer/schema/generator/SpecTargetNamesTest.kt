package io.github.krosstack.kscope.analyzer.schema.generator

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun proto(name: String) =
    "syntax = \"proto3\";\npackage p.$name;\nmessage ${name.uppercase()} { string x = 1; }\n"

private val script = """
    wire {
        sourcePath {
            srcDir("${'$'}rootDir/../spec/proto")
        }
        kotlin {}
    }
""".trimIndent()

class SpecTargetNamesTest {
    @Test
    fun `spec files whose paths differ only where a slash and an underscore meet get stubs of their own`() {
        val workspace = GeneratorWorkspace(
            listOf(
                RepositorySpec(
                    "app",
                    mapOf("build.gradle.kts" to "", "client/build.gradle.kts" to script),
                    listOf(ModuleSpec(":"), ModuleSpec(":client", attributes = wireKotlin)),
                ),
                RepositorySpec(
                    "spec",
                    mapOf("proto/a_b.proto" to proto("one"), "proto/a/b.proto" to proto("two")),
                    listOf(ModuleSpec(":", roots = listOf(""))),
                ),
            ),
        )

        workspace.use {
            val sources = it.synthesize().sources.filter { source -> source.generator == "wire" }

            assertEquals(2, sources.size)
            assertEquals(2, sources.map { source -> source.virtualPath }.distinct().size)
            assertTrue(sources.any { source -> "class ONE" in source.text })
            assertTrue(sources.any { source -> "class TWO" in source.text })
        }
    }
}

package io.github.krosstack.kscope.analyzer.schema.generator.specs

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.generator.GeneratorWorkspace
import io.github.krosstack.kscope.analyzer.schema.generator.RepositorySpec
import io.github.krosstack.kscope.analyzer.schema.generator.wireKotlin
import io.github.krosstack.kscope.analyzer.schema.relationships
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SCRIPT =
    "wire {\n    sourcePath {\n        srcDir(\"\$rootDir/../spec/proto\")\n    }\n    kotlin {}\n}\n"

private fun workspace(proto: String) = GeneratorWorkspace(
    listOf(
        RepositorySpec(
            "app",
            mapOf("build.gradle.kts" to "", "client/build.gradle.kts" to SCRIPT),
            listOf(ModuleSpec(":"), ModuleSpec(":client", attributes = wireKotlin)),
        ),
        RepositorySpec("spec", mapOf("proto/broken.proto" to proto), listOf(ModuleSpec(":", roots = listOf("")))),
    ),
)

class SpecParsingTest {
    @Test
    fun `a spec file that does not parse is not a resolved dependency of the input that reaches it`() =
        workspace("syntax = \"proto3\";\nmessage {\n").use {
            val relationships = it.synthesize().facts.relationships()

            assertEquals(1, relationships.size)
            assertTrue(relationships.none { relationship -> relationship.resolution is Resolution.Resolved })
        }
}

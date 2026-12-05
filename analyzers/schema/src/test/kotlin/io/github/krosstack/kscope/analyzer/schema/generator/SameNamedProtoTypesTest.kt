package io.github.krosstack.kscope.analyzer.schema.generator

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.Render
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.SymbolId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val script = """
    wire {
        sourcePath {
            srcDir("${'$'}rootDir/../first/proto")
            srcDir("${'$'}rootDir/../second/proto")
        }
        kotlin {}
    }
""".trimIndent()

private fun proto(javaPackage: String) = """
    syntax = "proto3";
    package p;
    option java_package = "$javaPackage";
    message Message {
      Message parent = 1;
    }
""".trimIndent()

class SameNamedProtoTypesTest {
    @Test
    fun `source paths across module roots share their compilation inputs`() {
        val modules = listOf(
            ModuleSpec(":client", attributes = wireKotlin),
            ModuleSpec(":messages", roots = listOf("messages")),
            ModuleSpec(":shared", roots = listOf("shared")),
            ModuleSpec(":unrelated", roots = listOf("unrelated")),
        )

        GeneratorWorkspace(listOf(RepositorySpec("app", importedFiles(), modules))).use { workspace ->
            val field = workspace.synthesize().facts.symbols().single { it.qualifiedName == "app.Message.shared" }

            assertEquals("public val shared: shared.kotlin.Shared?", field.signature)
            assertEquals(
                ":shared@main:proto/p/Shared#",
                Render.id(SymbolId(field.attributes.getValue("generated.type-source"))),
            )
        }
    }

    private fun importedFiles(): Map<String, String> {
        val script = """
            wire {
                sourcePath {
                    srcDir("${'$'}rootDir/messages")
                    srcDir("${'$'}rootDir/shared")
                }
                kotlin {}
            }
        """.trimIndent()
        return mapOf(
            "client/build.gradle.kts" to script,
            "messages/app.proto" to """
                syntax = "proto3";
                package app;
                import "shared.proto";
                message Message { p.Shared shared = 1; }
            """.trimIndent(),
            "shared/shared.proto" to """
                syntax = "proto3";
                package p;
                option java_package = "shared.kotlin";
                message Shared {}
            """.trimIndent(),
            "unrelated/shared.proto" to """
                syntax = "proto3";
                package p;
                option java_package = "wrong.kotlin";
                message Shared {}
            """.trimIndent(),
        )
    }

    @Test
    fun `a field is typed with the declaration of its own repository when another one declares the same name`() {
        val workspace = GeneratorWorkspace(
            listOf(
                RepositorySpec(
                    "app",
                    mapOf("build.gradle.kts" to "", "client/build.gradle.kts" to script),
                    listOf(ModuleSpec(":"), ModuleSpec(":client", attributes = wireKotlin)),
                ),
                RepositorySpec(
                    "first",
                    mapOf("proto/m.proto" to proto("one")),
                    listOf(ModuleSpec(":", roots = listOf(""))),
                ),
                RepositorySpec(
                    "second",
                    mapOf("proto/m.proto" to proto("two")),
                    listOf(ModuleSpec(":", roots = listOf(""))),
                ),
            ),
        )

        workspace.use {
            val sources = it.synthesize().sources.filter { source -> source.generator == "wire" }

            val texts = sources.map { source -> source.text }

            assertEquals(2, texts.size)
            assertTrue(texts.any { text -> "package one" in text && "parent: one.Message?" in text })
            assertTrue(texts.any { text -> "package two" in text && "parent: two.Message?" in text })
        }
    }
}

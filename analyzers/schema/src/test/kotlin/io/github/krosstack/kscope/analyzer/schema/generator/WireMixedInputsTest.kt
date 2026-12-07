package io.github.krosstack.kscope.analyzer.schema.generator

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.Render
import io.github.krosstack.kscope.analyzer.schema.proto.WireKotlinSynthesizer
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.AnalysisUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class WireMixedInputsTest {
    @Test
    fun `workspace synthesis keeps generated sources in their module source sets`() {
        GeneratorWorkspace(listOf(repository())).use { workspace ->
            val wire = WireKotlinSynthesizer()
            val batches = mutableListOf<FactBatch>()
            val sources = wire.synthesize(workspace.request(wire.descriptor.consumes)) { batches += it }

            assertEquals(OwnershipKind.WORKSPACE, wire.descriptor.granularity)
            assertEquals(setOf("proto.source", "gradle.build-script"), wire.descriptor.consumes.map { it.id }.toSet())
            assertEquals("app//:client@main", sources.sourcesByOwner.values.flatten().single().sourceSet.value)
            assertEquals(
                "public val shared: shared.kotlin.Shared?",
                batches.flatMap { it.facts }.symbols().single { it.qualifiedName == "app.Message.shared" }.signature,
            )
        }
    }

    @Test
    fun `module owned sources resolve imports from explicit sibling source paths`() {
        GeneratorWorkspace(listOf(repository())).use { workspace ->
            val module = workspace.module("app", ":client")
            val unit = AnalysisUnit(
                OwnershipUnit(OwnershipKind.MODULE, module.id.value),
                listOf(workspace.artifact("app", "client/src/main/proto/app.proto")),
                null,
                module,
            )
            val wire = WireKotlinSynthesizer()
            val request = workspace.request(wire.descriptor.consumes).copy(units = listOf(unit))
            val batches = mutableListOf<FactBatch>()
            wire.synthesize(request) { batches += it }
            val facts = batches.flatMap { it.facts } + workspace.synthesize().facts
            val field = facts.symbols().single { it.qualifiedName == "app.Message.shared" }

            assertEquals("public val shared: shared.kotlin.Shared?", field.signature)
            assertEquals(
                ":shared@main:proto/p/Shared#",
                Render.id(SymbolId(field.attributes.getValue("generated.type-source"))),
            )
        }
    }

    private fun repository(): RepositorySpec = RepositorySpec(
        "app",
        mapOf(
            "client/build.gradle.kts" to """
                wire {
                    sourcePath {
                        srcDir("src/main/proto")
                        srcDir("../shared/src/main/proto")
                    }
                    kotlin {}
                }
            """.trimIndent(),
            "client/src/main/proto/app.proto" to """
                syntax = "proto3";
                package app;
                import "shared.proto";
                message Message { p.Shared shared = 1; }
            """.trimIndent(),
            "shared/src/main/proto/shared.proto" to shared("shared.kotlin"),
            "unrelated/src/main/proto/shared.proto" to shared("wrong.kotlin"),
        ),
        listOf(ModuleSpec(":client", attributes = wireKotlin), ModuleSpec(":shared"), ModuleSpec(":unrelated")),
    )

    private fun shared(javaPackage: String): String = """
        syntax = "proto3";
        package p;
        option java_package = "$javaPackage";
        message Shared {}
    """.trimIndent()
}

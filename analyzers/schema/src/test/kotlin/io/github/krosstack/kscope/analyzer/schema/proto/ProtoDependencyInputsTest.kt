package io.github.krosstack.kscope.analyzer.schema.proto

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.Render
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.AnalysisUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class ProtoDependencyInputsTest {
    @Test
    fun `an imported dependency type keeps its Kotlin package and source identity`() {
        val field = field(listOf(":app" to ":shared"))
        val source = field.attributes["generated.type-source"]?.let { Render.id(SymbolId(it)) }

        assertEquals("public val shared: shared.kotlin.Shared?", field.signature)
        assertEquals(":shared@main:proto/p/Shared#", source)
    }

    @Test
    fun `transitive dependency inputs remain visible`() {
        val field = field(listOf(":app" to ":bridge", ":bridge" to ":shared"))

        assertEquals("public val shared: shared.kotlin.Shared?", field.signature)
    }

    @Test
    fun `an unrelated module does not supply an imported type`() {
        val field = field(emptyList())

        assertEquals("public val shared: p.Shared?", field.signature)
        assertEquals(null, field.attributes["generated.type-source"])
    }

    @Test
    fun `uncertain dependencies do not prove an imported type`() {
        listOf(Certainty.HEURISTIC, Certainty.PROBABLE).forEach { certainty ->
            val field = field(listOf(":app" to ":shared"), certainty)

            assertEquals("public val shared: p.Shared?", field.signature)
            assertEquals(null, field.attributes["generated.type-source"])
        }
    }

    @Test
    fun `ambiguous dependency types have no proven source`() {
        val field = field(listOf(":app" to ":shared", ":app" to ":unrelated"))

        assertEquals("public val shared: p.Shared?", field.signature)
        assertEquals(null, field.attributes["generated.type-source"])
    }

    private fun field(dependencies: List<Pair<String, String>>, certainty: Certainty = Certainty.EXACT): Symbol {
        val workspace = workspace()
        val modules = workspace.model.modules.associateBy { it.path }
        val edges = dependencies.map { (from, to) ->
            Relationship(
                from = NodeRef.OfModule(modules.getValue(from).id),
                kind = RelationKind.DEPENDS_ON,
                subKind = null,
                resolution = Resolution.Resolved(NodeRef.OfModule(modules.getValue(to).id), certainty),
                evidenceClass = EvidenceClass.BUILD_MODEL,
                site = null,
                scope = Scope(),
                attributes = mapOf("configuration" to "api"),
            )
        }
        val module = modules.getValue(":app")
        val unit = AnalysisUnit(
            OwnershipUnit(OwnershipKind.MODULE, module.id.value),
            listOf(workspace.artifact("app/src/main/proto/app.proto")),
            null,
            module,
        )
        val request = workspace.request(listOf(unit)).copy(model = workspace.model.copy(dependencies = edges))
        val batches = mutableListOf<FactBatch>()
        WireKotlinSynthesizer().synthesize(request) { batches += it }
        return batches.facts().symbols().single { it.name == "shared" }
    }

    private fun workspace(): TestWorkspace = TestWorkspace(
        mapOf(
            "app/src/main/proto/app.proto" to """
                syntax = "proto3";
                package app;
                import "shared.proto";
                message Message { p.Shared shared = 1; }
            """.trimIndent(),
            "shared/src/main/proto/shared.proto" to shared("shared.kotlin"),
            "unrelated/src/main/proto/shared.proto" to shared("wrong.kotlin"),
        ),
        listOf(":app", ":bridge", ":shared", ":unrelated").map {
            ModuleSpec(it, attributes = mapOf("wire.kotlin" to "true"))
        },
    )

    private fun shared(javaPackage: String): String = """
        syntax = "proto3";
        package p;
        option java_package = "$javaPackage";
        message Shared {}
    """.trimIndent()
}

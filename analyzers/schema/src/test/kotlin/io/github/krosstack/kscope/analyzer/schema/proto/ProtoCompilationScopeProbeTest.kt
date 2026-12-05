package io.github.krosstack.kscope.analyzer.schema.proto

import io.github.krosstack.kscope.analyzer.schema.ModuleSpec
import io.github.krosstack.kscope.analyzer.schema.Render
import io.github.krosstack.kscope.analyzer.schema.TestWorkspace
import io.github.krosstack.kscope.analyzer.schema.facts
import io.github.krosstack.kscope.analyzer.schema.symbols
import io.github.krosstack.kscope.model.SymbolId
import kotlin.test.Test
import kotlin.test.assertEquals

class ProtoCompilationScopeProbeTest {
    @Test
    fun `self references use the declaration in their own module`() {
        val workspace = TestWorkspace(
            mapOf("a/src/main/proto/m.proto" to proto("one"), "b/src/main/proto/m.proto" to proto("two")),
            listOf(":a", ":b").map { ModuleSpec(it, attributes = mapOf("wire.kotlin" to "true")) },
        )
        val parents = workspace.synthesize(WireKotlinSynthesizer()).first.facts().symbols()
            .filter { it.name == "parent" }

        assertEquals(
            listOf("public val parent: one.Message?", "public val parent: two.Message?"),
            parents.map { it.signature },
        )
        assertEquals(
            listOf(":a@main:proto/p/Message#", ":b@main:proto/p/Message#"),
            parents.map { Render.id(SymbolId(it.attributes.getValue("generated.type-source"))) },
        )
    }

    private fun proto(javaPackage: String): String = """
        syntax = "proto3";
        package p;
        option java_package = "$javaPackage";
        message Message { Message parent = 1; }
    """.trimIndent()
}

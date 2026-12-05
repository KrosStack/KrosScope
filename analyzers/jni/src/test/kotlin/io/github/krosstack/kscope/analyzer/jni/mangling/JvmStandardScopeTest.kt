package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.analyzer.jni.CHECKSUM_PATH
import io.github.krosstack.kscope.analyzer.jni.Declarations
import io.github.krosstack.kscope.analyzer.jni.ExternalSpec
import io.github.krosstack.kscope.analyzer.jni.JniGraph
import io.github.krosstack.kscope.analyzer.jni.JniLinker
import io.github.krosstack.kscope.analyzer.jni.JniScenario
import io.github.krosstack.kscope.analyzer.jni.Linked
import io.github.krosstack.kscope.analyzer.jni.NativeWorkspace
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceLocation
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmStandardScopeTest {
    private val external = JniScenario.external(
        ExternalSpec(
            packageName = "p",
            types = listOf("C"),
            method = "f",
            signature = "public native void f(String value)",
            kind = "java.method",
            parameters = "String",
            jvmParameters = null,
            path = "bridge/src/main/java/p/C.java",
        ),
    )
    private val local = Declarations.type("p", listOf("String"), "java.class")
    private val unrelated = Declarations.type("unrelated", listOf("String"), "java.class")

    @Test
    fun `a resolved package local String supplies its own descriptor`() {
        val native = "Java_p_C_f__Lp_String_2"
        val linked = JniScenario.link(
            listOf(local, unrelated, external.copy(attributes = mapOf("jvm.parameter-descriptors" to "(Lp/String;)"))),
            mapOf(CHECKSUM_PATH to "void $native(void) {}"),
        )
        assertEquals(native, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> $native EXACT"), linked.bindings())
    }

    @Test
    fun `an unrelated import alone does not establish a method parameter type`() {
        val native = "Java_p_C_f__Ljava_lang_String_2"
        val linked = link(native, importOf(unrelated))
        assertEquals(null, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> unresolved jni.definition-not-found"), linked.bindings())
    }

    @Test
    fun `a local import alone does not establish a method parameter type`() {
        val native = "Java_p_C_f__Ljava_lang_String_2"
        val linked = link(native, importOf(local))
        assertEquals(null, linked.symbols.single().attributes["jni.long-name"])
        assertEquals(listOf("Java_p_C_f -> unresolved jni.definition-not-found"), linked.bindings())
    }

    private fun importOf(target: Symbol): Relationship = Relationship(
        from = NodeRef.OfArtifact(checkNotNull(external.declaration).artifact),
        kind = RelationKind.IMPORTS,
        subKind = null,
        resolution = Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT),
        evidenceClass = EvidenceClass.COMPILER,
        site = SourceLocation(checkNotNull(external.declaration).artifact, TextRange(2, 8, 2, 24)),
        scope = external.scope,
    )

    private fun link(native: String, imported: Relationship): Linked {
        val workspace = NativeWorkspace(mapOf(CHECKSUM_PATH to "void $native(void) {}"))
        val facts = listOf(local, unrelated, external).map { Fact.OfSymbol(it) } +
            Fact.OfRelationship(imported) + workspace.produce().flatMap { it.facts }
        val graph = JniGraph(facts, workspace.artifacts)
        val output = mutableListOf<Fact>()
        JniLinker().link(graph) { output += it.facts }
        return Linked(graph, output)
    }
}

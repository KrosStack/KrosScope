package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.JniScenario.external
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import kotlin.test.Test
import kotlin.test.assertEquals

class JniCrossModuleTest {
    private val nativeModule = ModuleId("repo//:native")

    private fun movedToNativeModule(symbol: Symbol): Symbol {
        val path = symbol.declaration?.artifact?.path?.value.orEmpty()
        val role = symbol.attributes.getValue(ROLE_ATTRIBUTE)
        val descriptor = SymbolDescriptor().meta(path).meta(role).term(symbol.name)
        return symbol.copy(id = SymbolIdentity.workspace(nativeModule, "main", descriptor).toSymbolId())
    }

    @Test
    fun `a local long definition wins over a short definition in another module`() {
        val spec = crc32.copy(
            method = "mix",
            signature = "external fun mix(a: Int)",
            parameters = "Int",
            jvmParameters = "(I)",
        )
        val short = shortName("mix")
        val long = "${short}__I"
        val workspace = NativeWorkspace(mapOf(CHECKSUM_PATH to "void $short(void) {}\nvoid $long(void) {}"))
        val natives = workspace.symbols().map { if (it.name == short) movedToNativeModule(it) else it }
        val local = natives.single { it.name == long }
        val graph = JniGraph((listOf(external(spec)) + natives).map { Fact.OfSymbol(it) }, workspace.artifacts)
        val out = mutableListOf<Fact>()

        JniLinker().link(graph) { out += it.facts }

        val binding = Linked(graph, out).relationships.single { it.kind == RelationKind.BINDS }
        assertEquals(Resolution.Resolved(NodeRef.OfSymbol(local.id), Certainty.EXACT), binding.resolution)
    }

    @Test
    fun `a prototype in the jvm module does not hide the definition in another module`() {
        val prototype = "JNIEXPORT jint JNICALL ${shortName("crc32")}(JNIEnv *, jobject, jbyteArray);\n"
        val workspace = NativeWorkspace(
            mapOf("bridge/src/main/cpp/checksum.h" to prototype, CHECKSUM_PATH to CHECKSUM_C),
        )
        val natives = workspace.symbols().map {
            if (it.attributes[ROLE_ATTRIBUTE] == "definition") movedToNativeModule(it) else it
        }
        val facts = (listOf(external(crc32)) + natives).map { Fact.OfSymbol(it) }
        val graph = JniGraph(facts, workspace.artifacts)
        val out = mutableListOf<Fact>()
        JniLinker().link(graph) { out += it.facts }
        assertEquals(
            listOf("${shortName("crc32")} -> ${shortName("crc32")} EXACT"),
            Linked(graph, out).bindings(),
        )
    }
}

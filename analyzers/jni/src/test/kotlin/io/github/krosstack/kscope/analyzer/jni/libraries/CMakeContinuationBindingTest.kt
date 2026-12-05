package io.github.krosstack.kscope.analyzer.jni.libraries

import io.github.krosstack.kscope.analyzer.jni.JniGraph
import io.github.krosstack.kscope.analyzer.jni.Linked
import io.github.krosstack.kscope.analyzer.jni.NativeWorkspace
import io.github.krosstack.kscope.analyzer.jni.loads.LoadCallProducer
import io.github.krosstack.kscope.model.Fact
import kotlin.test.Test
import kotlin.test.assertEquals

class CMakeContinuationBindingTest {
    @Test
    fun `an unquoted escaped newline cannot manufacture a matching library target`() {
        listOf("\n", "\r\n").forEach { newline ->
            val workspace = NativeWorkspace(
                mapOf(
                    "bridge/CMakeLists.txt" to "add_library(check\\${newline}sum SHARED checksum.c)",
                    "bridge/src/main/java/p/C.java" to "class C { void f() { System.loadLibrary(\"checksum\"); } }",
                ),
            )
            val facts = (workspace.produce(LoadCallProducer()) + workspace.produce(LibraryTargetProducer()))
                .flatMap { it.facts }
            val graph = JniGraph(facts, workspace.artifacts)
            val output = mutableListOf<Fact>()
            LibraryLinker().link(graph) { output += it.facts }
            assertEquals(
                listOf("checksum -> unresolved artifact.producer-not-in-workspace"),
                Linked(graph, output).bindings(),
            )
        }
    }
}

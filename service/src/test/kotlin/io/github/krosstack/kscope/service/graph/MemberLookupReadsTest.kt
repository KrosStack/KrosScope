package io.github.krosstack.kscope.service.graph

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.service.lookup.NodeResolver
import io.github.krosstack.kscope.spi.graph.GraphReader
import kotlin.test.Test
import kotlin.test.assertEquals

class MemberLookupReadsTest {
    @Test
    fun `resolving a member does not reread every declaration with its simple name`() {
        SampleWorkspace("tests").use { sample ->
            sample.write("core/src/main/kotlin/sample/reads/Runners.kt", runners())
            KrosScope.open(sample.root).use { scope ->
                scope.scan()
                val source = scope.graph()
                var symbolReads = 0
                val graph = object : GraphReader by source {
                    override fun symbol(id: SymbolId) = source.symbol(id).also { symbolReads++ }
                }

                val result = NodeResolver(scope, PointLookups(graph)).resolve("Greeter.run")

                assertEquals(
                    listOf("sample.reads.Greeter.run"),
                    result.candidates.map { source.symbol(SymbolId(it))?.qualifiedName },
                )
                assertEquals(1, symbolReads)
            }
        }
    }

    private fun runners(): String = "package sample.reads\nclass Greeter { fun run() = Unit }\n" +
        (1 until RUN_DECLARATIONS).joinToString("\n", postfix = "\n") { "class Runner$it { fun run() = Unit }" }

    private companion object {
        const val RUN_DECLARATIONS = 1_000
    }
}

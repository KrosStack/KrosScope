package io.github.krosstack.kscope.service.lookup

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.graph.PointLookups
import io.github.krosstack.kscope.service.nodeResolver
import io.github.krosstack.kscope.service.resolveNode
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NodeResolverReadsTest {
    private class CountingReader(private val inner: GraphReader) : GraphReader by inner {
        var reads = 0
            private set

        override fun artifact(ref: ArtifactRef) = inner.artifact(ref).also { reads++ }

        override fun symbol(id: SymbolId): Symbol? = inner.symbol(id).also { reads++ }

        override fun symbols(query: SymbolQuery): List<Symbol> = inner.symbols(query).also { reads++ }
    }

    private fun <T> inWorkspaceOfTwins(count: Int, block: (KrosScope) -> T): T {
        val root = Files.createTempDirectory("kscope-reads")
        try {
            Files.writeString(root.resolve("settings.gradle.kts"), "include(\":lib\")\n")
            Files.writeString(root.resolve("lib").also(Files::createDirectories).resolve("build.gradle.kts"), "")
            val sources = Files.createDirectories(root.resolve("lib/src/main/kotlin"))
            Files.writeString(sources.resolve(FILE.substringAfterLast('/')), twins(count))
            return KrosScope.open(root).use { service ->
                service.scan()
                block(service)
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun twins(count: Int): String = (1..count).joinToString("\n", postfix = "\n") { "class Twin$it" }

    private fun readsToResolve(service: KrosScope, lines: IntRange): Int {
        val counting = CountingReader(service.graph())
        val resolver = NodeResolver(service, PointLookups(counting))
        for (line in lines) assertEquals(1, resolver.resolve("$FILE:$line").candidates.size)
        return counting.reads
    }

    @Test
    fun `a file already read as a location keeps its path without reading the artifact again`() {
        MemberWorkspace.within { scope ->
            Files.writeString(scope.workspaceRoot.resolve("Owner.kt"), "package sample\nclass Peer\n")
            scope.scan()
            val counting = CountingReader(scope.graph())
            val resolver = NodeResolver(scope, PointLookups(counting))
            assertEquals(listOf("Owner.kt:1"), resolver.resolve("Owner.kt:1").candidates)
            val before = counting.reads

            assertEquals(listOf("Owner.kt"), resolver.resolve("Owner.kt").candidates)
            assertEquals(3, counting.reads - before)
        }
    }

    @Test
    fun `the candidates of one file are resolved by the reads of the first one`() {
        inWorkspaceOfTwins(30) { service ->
            val first = readsToResolve(service, 1..1)
            assertEquals(first, readsToResolve(service, 1..30))
        }
    }

    @Test
    fun `the reads grow with the file and not with the square of the candidates in it`() {
        val reads = listOf(15, 30).map { count -> inWorkspaceOfTwins(count) { readsToResolve(it, 1..count) } }
        assertTrue(reads[1] <= 2 * reads[0], "15 candidates read ${reads[0]}, 30 read ${reads[1]}")
        assertTrue(reads[1] <= BOUND, "30 candidates read ${reads[1]}")
    }

    @Test
    fun `a shared resolver gives the answers that the resolution of each query alone gives`() {
        inWorkspaceOfTwins(5) { service ->
            val resolver = service.nodeResolver()
            for (line in 1..5) {
                assertEquals(service.resolveNode("$FILE:$line"), resolver.resolve("$FILE:$line"))
            }
        }
    }

    private companion object {
        const val FILE = "lib/src/main/kotlin/Twins.kt"
        const val BOUND = 100
    }
}

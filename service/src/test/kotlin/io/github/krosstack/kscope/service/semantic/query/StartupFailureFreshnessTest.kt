package io.github.krosstack.kscope.service.semantic.query

import io.github.krosstack.kscope.service.semantic.LazyWorkerProvider
import io.github.krosstack.kscope.service.semantic.WorkerEmbeddingProvider.QueryResult
import io.github.krosstack.kscope.service.semantic.WorkerEmbeddingProvider.Refusal
import io.github.krosstack.kscope.service.semantic.process.WorkerStartupFailure
import io.github.krosstack.kscope.spi.embedding.ModelIdentity
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class StartupFailureFreshnessTest {
    private val identity = ModelIdentity("a", "1", 2, "int8", 1)

    @Test
    fun `a start that fails for another reason is not reported as a startup failure`() {
        val failures = ArrayDeque<IOException>(
            listOf(WorkerStartupFailure("runtime refused", IOException("cause")), IOException("pipe closed")),
        )
        val provider = LazyWorkerProvider(identity, "worker") { _, _ -> throw failures.removeFirst() }

        assertFailsWith<IOException> { provider.embedQuery("a") }
        assertEquals("runtime refused", provider.startupFailure)
        assertFailsWith<IOException> { provider.embedQuery("a") }
        assertNull(provider.startupFailure)
    }

    @Test
    fun `a start refused for memory is not reported as a startup failure`() {
        var first = true
        val provider = LazyWorkerProvider(identity, "worker") { _, _ ->
            if (first) {
                first = false
                throw WorkerStartupFailure("runtime refused", IOException("cause"))
            }
            LazyWorkerProvider.Start.Refused(QueryResult.Refused(Refusal.MEMORY_BUSY, "busy"))
        }

        assertFailsWith<IOException> { provider.embedQuery("a") }
        assertEquals("runtime refused", provider.startupFailure)
        assertFailsWith<IOException> { provider.embedQuery("a") }
        assertNull(provider.startupFailure)
    }
}

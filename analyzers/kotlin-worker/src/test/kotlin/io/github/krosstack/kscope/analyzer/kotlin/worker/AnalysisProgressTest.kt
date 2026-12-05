package io.github.krosstack.kscope.analyzer.kotlin.worker

import io.github.krosstack.kscope.spi.worker.BatchParts
import io.github.krosstack.kscope.spi.worker.WorkerAnalysisPhase
import io.github.krosstack.kscope.spi.worker.WorkerProtocol
import io.github.krosstack.kscope.spi.worker.WorkerRequest
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import java.io.StringWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class AnalysisProgressTest {
    private val module = SampleWorkspace.singleModule("lang", "relations/lang/main")

    @Test
    fun `analysis emits file progress in both passes before the source set batch`() {
        val responses = answer(WorkerRequest.Analyze("a-1", listOf(module)))

        assertProgress(responses, "a-1", WorkerAnalysisPhase.entries.toList())
    }

    @Test
    fun `syntax analysis emits declaration progress before the source set batch`() {
        val responses = answer(WorkerRequest.Declare("d-1", listOf(module)))

        assertProgress(responses, "d-1", listOf(WorkerAnalysisPhase.DECLARATIONS))
    }

    private fun answer(request: WorkerRequest): List<WorkerResponse> {
        var now = 0L
        val out = StringWriter()
        val service = WorkerService(
            ResponseWriter(out),
            nanoTime = { now.also { now += 5.seconds.inWholeNanoseconds } },
        )
        when (request) {
            is WorkerRequest.Analyze -> service.analyze(request)
            is WorkerRequest.Declare -> service.declare(request)
            else -> error("Expected an analysis request")
        }
        return out.toString().lineSequence().filter { it.isNotBlank() }.map(WorkerProtocol::decodeResponse).toList()
    }

    private fun assertProgress(responses: List<WorkerResponse>, requestId: String, phases: List<WorkerAnalysisPhase>) {
        val source = module.sourceSets.single()
        val progress = responses.filterIsInstance<WorkerResponse.Progress>()
        assertTrue(source.files.isNotEmpty())
        assertEquals(
            phases.flatMap { phase ->
                (1..source.files.size).map { done ->
                    WorkerResponse.Progress(requestId, source.sourceSet, phase, done, source.files.size)
                }
            },
            progress,
        )
        assertEquals(progress, responses.takeWhile { it is WorkerResponse.Progress })
        val assembler = BatchParts.Assembler()
        val batches = responses.filterIsInstance<WorkerResponse.Batch>().mapNotNull(assembler::accept)
        assertEquals(listOf(source.sourceSet.value), batches.map { it.owner.key })
        assertEquals(WorkerResponse.Completed(requestId), responses.last())
    }
}

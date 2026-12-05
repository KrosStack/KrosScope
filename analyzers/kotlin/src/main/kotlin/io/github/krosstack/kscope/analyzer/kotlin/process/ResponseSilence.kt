package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.worker.WorkerAnalysisPhase
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds

private data class ProgressScope(val sourceSet: SourceSetId, val phase: WorkerAnalysisPhase)

internal class ResponseSilence(
    private val requestId: String,
    private val timeout: Duration,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    private var lastAnswer = nanoTime()
    private val counts = mutableMapOf<ProgressScope, Int>()

    fun remaining(): Duration = timeout - (nanoTime() - lastAnswer).nanoseconds

    fun observe(response: WorkerResponse) {
        if (response is WorkerResponse.Progress) {
            if (response.requestId != requestId || response.filesDone !in 1..response.filesTotal) return
            val scope = ProgressScope(response.sourceSet, response.phase)
            if (response.filesDone <= counts.getOrDefault(scope, 0)) return
            counts[scope] = response.filesDone
        }
        lastAnswer = nanoTime()
    }
}

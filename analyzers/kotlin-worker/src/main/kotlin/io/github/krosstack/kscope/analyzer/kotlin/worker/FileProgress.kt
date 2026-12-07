package io.github.krosstack.kscope.analyzer.kotlin.worker

import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.worker.WorkerAnalysisPhase
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

internal class FileProgress(
    private val requestId: String,
    private val writer: ResponseWriter,
    private val nanoTime: () -> Long = System::nanoTime,
    private val interval: Duration = 5.seconds,
) {
    private var lastSent = nanoTime()

    fun files(sourceSet: SourceSetId, phase: WorkerAnalysisPhase, total: Int): () -> Unit {
        var done = 0
        return {
            done++
            val now = nanoTime()
            if ((now - lastSent).nanoseconds >= interval) {
                writer.send(WorkerResponse.Progress(requestId, sourceSet, phase, done, total))
                lastSent = nanoTime()
            }
        }
    }
}

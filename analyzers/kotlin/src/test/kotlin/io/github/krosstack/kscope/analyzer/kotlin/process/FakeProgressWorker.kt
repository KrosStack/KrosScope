package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.worker.WorkerAnalysisPhase
import io.github.krosstack.kscope.spi.worker.WorkerProtocol
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal object FakeProgressWorker {
    fun beforeBatches(mode: String, requestId: String) {
        val scheduler = Executors.newSingleThreadScheduledExecutor()
        try {
            val pending = (1..MESSAGES).map { count ->
                scheduler.schedule({ send(mode, requestId, count) }, count * INTERVAL_MILLIS, TimeUnit.MILLISECONDS)
            }
            pending.last().get()
        } finally {
            scheduler.shutdownNow()
        }
    }

    private fun send(mode: String, requestId: String, count: Int) {
        if (mode == "progress-silent") return
        val response = WorkerResponse.Progress(
            requestId = if (mode == "progress-foreign") "$requestId-other" else requestId,
            sourceSet = SourceSetId("repo//:m@a"),
            phase = WorkerAnalysisPhase.RELATIONSHIPS,
            filesDone = if (mode == "progress-repeated") 1 else count,
            filesTotal = MESSAGES,
        )
        println(WorkerProtocol.encode(response))
        System.out.flush()
    }

    private const val MESSAGES = 24
    private const val INTERVAL_MILLIS = 250L
}

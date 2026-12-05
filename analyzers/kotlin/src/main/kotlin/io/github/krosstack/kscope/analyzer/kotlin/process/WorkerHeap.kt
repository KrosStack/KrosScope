package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.analyzer.kotlin.WorkerEnvironment
import io.github.krosstack.kscope.analyzer.kotlin.WorkerSettings

internal class WorkerHeap(private val explicit: String? = null) {
    fun forSourceBytes(sourceBytes: Long): String =
        explicit ?: if (sourceBytes >= LARGE_SHARD_BYTES) LARGE_HEAP else SMALL_HEAP

    companion object {
        const val SMALL_HEAP = "2g"
        const val LARGE_HEAP = "4g"
        const val LARGE_SHARD_BYTES = 16L * 1024 * 1024

        fun resolve(environment: (String) -> String?, settings: WorkerSettings = WorkerSettings.NONE): WorkerHeap =
            WorkerHeap(WorkerEnvironment.heapOption(environment) ?: settings.heapMebibytes?.let { "${it}m" })
    }
}

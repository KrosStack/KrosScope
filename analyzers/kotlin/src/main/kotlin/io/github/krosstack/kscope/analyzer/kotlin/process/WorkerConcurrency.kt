package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.analyzer.kotlin.WorkerEnvironment
import io.github.krosstack.kscope.analyzer.kotlin.WorkerSettings
import java.lang.management.ManagementFactory

/**
 * The initial worker limit and memory budget for planning. `KSCOPE_WORKERS` bypasses memory and processor limits.
 * Otherwise the initial limit uses the explicit heap or the small default; the planner then checks the actual heaps.
 */
internal class WorkerConcurrency(
    val workers: Int,
    val heap: WorkerHeap = WorkerHeap(),
    private val memoryBudget: Long? = null,
) {
    init {
        require(workers >= 1) { "At least one worker is needed" }
    }

    fun fits(heaps: List<String>): Boolean {
        val budget = memoryBudget ?: return true
        val left = heaps.fold(budget) { remaining, heap ->
            val bytes = HeapSize.bytesOf(heap)
            val fitsHere = remaining >= NATIVE_OVERHEAD && bytes <= remaining - NATIVE_OVERHEAD
            if (fitsHere) remaining - bytes - NATIVE_OVERHEAD else -1L
        }
        return left >= 0
    }

    companion object {
        const val VARIABLE = WorkerEnvironment.WORKERS_VARIABLE
        const val DEFAULT_MAXIMUM = 8
        const val MAXIMUM = 64
        const val NATIVE_OVERHEAD = 1L shl 30
        const val CLIENT_RESERVE = 3L shl 30

        private const val PROCESSORS_PER_WORKER = 2
        private const val UNKNOWN_MEMORY = 8L shl 30

        fun fromEnvironment(settings: WorkerSettings = WorkerSettings.NONE): WorkerConcurrency = resolve(
            environment = System::getenv,
            processors = Runtime.getRuntime().availableProcessors(),
            availableMemory = ::availableMemoryBytes,
            settings = settings,
        )

        fun resolve(
            environment: (String) -> String?,
            processors: Int,
            availableMemory: () -> Long,
            settings: WorkerSettings = WorkerSettings.NONE,
        ): WorkerConcurrency {
            val requested = WorkerEnvironment.workers(environment)
            val heap = WorkerHeap.resolve(environment, settings)
            if (requested != null) return WorkerConcurrency(requested, heap)
            val budget = (availableMemory() - CLIENT_RESERVE).coerceAtLeast(0L)
            return WorkerConcurrency(derived(processors, budget, settings, heap), heap, budget)
        }

        private fun derived(processors: Int, budget: Long, settings: WorkerSettings, heap: WorkerHeap): Int {
            val bytes = HeapSize.bytesOf(heap.forSourceBytes(0))
            val byMemory = if (bytes > budget - NATIVE_OVERHEAD) {
                1
            } else {
                (budget / (bytes + NATIVE_OVERHEAD)).coerceIn(1L, MAXIMUM.toLong()).toInt()
            }
            val configured = settings.workers
            return if (configured != null) {
                minOf(configured, byMemory)
            } else {
                minOf(maxOf(1, processors / PROCESSORS_PER_WORKER), byMemory, DEFAULT_MAXIMUM)
            }
        }

        private fun availableMemoryBytes(): Long =
            (ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean)
                ?.freeMemorySize ?: UNKNOWN_MEMORY
    }
}

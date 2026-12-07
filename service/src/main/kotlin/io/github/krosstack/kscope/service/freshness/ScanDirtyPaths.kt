package io.github.krosstack.kscope.service.freshness

import io.github.krosstack.kscope.service.KrosScope
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class ScanDirtyPaths(
    private val executable: String = "git",
    private val bound: Int = DEFAULT_BOUND,
    private val limitMillis: Long = DEFAULT_LIMIT_MILLIS,
) {
    fun of(checkouts: List<Checkout>): Map<String, DirtyPaths> {
        val tracked = checkouts.filter { it.head != null }
        if (tracked.isEmpty()) return emptyMap()
        val started = StartedProcesses()
        val pool = Executors.newFixedThreadPool(tracked.size.coerceAtMost(MAX_THREADS)) { task ->
            Thread(task, "kscope-scan-status").apply { isDaemon = true }
        }
        try {
            val git = GitChanges(executable, started)
            val tasks = tracked.map { checkout ->
                Callable { git.status(checkout.root)?.let { checkout.id to recorded(it) } }
            }
            return pool.invokeAll(tasks, limitMillis, TimeUnit.MILLISECONDS)
                .filterNot { it.isCancelled }.mapNotNull { it.get() }.toMap()
        } finally {
            started.stop()
            pool.shutdownNow()
        }
    }

    private fun recorded(status: GitStatus): DirtyPaths =
        if (status.paths.size > bound) DirtyPaths(exceeded = true) else DirtyPaths(paths = status.paths.sorted())

    companion object {
        const val DEFAULT_BOUND = 10_000
        const val MAX_THREADS = 8
        const val DEFAULT_LIMIT_MILLIS = 10_000L
    }
}

internal fun KrosScope.dirtyPathsAtScan(): Map<String, DirtyPaths> =
    if (isIndexed()) ScanDirtyPaths(limitMillis = freshnessLimitMillis).of(checkouts(null)) else emptyMap()

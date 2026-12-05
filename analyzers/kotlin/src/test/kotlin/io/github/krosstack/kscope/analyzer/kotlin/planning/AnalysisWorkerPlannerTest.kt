package io.github.krosstack.kscope.analyzer.kotlin.planning

import io.github.krosstack.kscope.analyzer.kotlin.WorkerSettings
import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerConcurrency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnalysisWorkerPlannerTest {
    private val gigabyte = 1L shl 30
    private val mebibyte = 1L shl 20
    private val independent = model {
        for (path in listOf(":app", ":lib", ":other")) {
            module(path) { sourceSet("main") }
            external(path, "org.example:library:1")
        }
    }.planAll()
    private val weight = weights(
        moduleName(":app", "main") to 16 * mebibyte,
        moduleName(":lib", "main") to 4 * mebibyte,
        moduleName(":other", "main") to 4 * mebibyte,
    )

    @Test
    fun `enough memory keeps the previous worker count`() {
        val concurrency = WorkerConcurrency.resolve({ null }, processors = 6, { 64 * gigabyte })

        val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weight)

        assertEquals(3, shards.size)
        assertEquals(listOf("4g", "2g", "2g"), shards.map { it.heap })
    }

    @Test
    fun `an explicit heap applies to both large and small planned shards`() {
        val cases = listOf(emptyMap<String, String>() to "512m", mapOf("KSCOPE_WORKER_HEAP" to "6g") to "6g")
        for ((environment, expected) in cases) {
            val concurrency = WorkerConcurrency.resolve(
                environment::get,
                processors = 6,
                { 64 * gigabyte },
                WorkerSettings(heapMebibytes = 512),
            )

            val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weight)

            assertEquals(listOf(expected, expected, expected), shards.map { it.heap })
        }
    }

    @Test
    fun `the plan retries with two workers when three planned heaps do not fit`() {
        val concurrency = WorkerConcurrency.resolve({ null }, processors = 16, { 12 * gigabyte })
        assertEquals(3, concurrency.workers)

        val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weight)

        assertEquals(2, shards.size)
        assertEquals(listOf("4g", "2g"), shards.map { it.heap })
        assertTrue(concurrency.fits(shards.map { it.heap }))
    }

    @Test
    fun `a lone large request keeps four gigabytes when memory is short`() {
        val concurrency = WorkerConcurrency.resolve({ null }, processors = 16, { 4 * gigabyte })

        val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weight)

        assertEquals(1, shards.size)
        assertEquals("4g", shards.single().heap)
        assertFalse(concurrency.fits(shards.map { it.heap }))
    }

    @Test
    fun `the environment count is not capped by memory or processors`() {
        val environment = mapOf("KSCOPE_WORKERS" to "3")
        val concurrency = WorkerConcurrency.resolve(environment::get, processors = 1, { error("memory was queried") })

        val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weight)

        assertEquals(3, shards.size)
        assertEquals(listOf("4g", "2g", "2g"), shards.map { it.heap })
    }

    @Test
    fun `the configured count is a ceiling for the planned heaps`() {
        val concurrency = WorkerConcurrency.resolve(
            { null },
            processors = 1,
            { 12 * gigabyte },
            WorkerSettings(workers = 3),
        )

        val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weight)

        assertEquals(2, shards.size)
        assertEquals(listOf("4g", "2g"), shards.map { it.heap })
    }

    @Test
    fun `request context counts towards the heap even without emitting facts`() {
        val plan = model {
            module(":app") { sourceSet("main") }
            module(":lib") { sourceSet("main") }
            dependency(from = ":app", to = ":lib")
        }.plan(listOf(sourceSetId(":app", "main")))
        val weightOf = weights(
            moduleName(":app", "main") to 2 * mebibyte,
            moduleName(":lib", "main") to 14 * mebibyte,
        )

        val shard = AnalysisWorkerPlanner(WorkerConcurrency(8)).plan(plan, weightOf).single()

        assertEquals("4g", shard.heap)
        assertEquals(1, emitting(shard.modules).size)
    }

    @Test
    fun `merging small shards recalculates their heap before accepting a plan`() {
        val concurrency = WorkerConcurrency.resolve({ null }, processors = 16, { 10 * gigabyte })
        assertEquals(2, concurrency.workers)
        val weightOf = everyModule(9 * mebibyte)

        val shards = AnalysisWorkerPlanner(concurrency).plan(independent, weightOf)

        assertEquals(1, shards.size)
        assertEquals("4g", shards.single().heap)
        assertTrue(concurrency.fits(shards.map { it.heap }))
    }
}

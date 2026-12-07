package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.analyzer.kotlin.WorkerSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class WorkerHeapTest {
    @Test
    fun `source at or above sixteen mebibytes gets four gigabytes`() {
        val heap = WorkerHeap.resolve({ null })

        assertEquals("2g", heap.forSourceBytes(0))
        assertEquals("2g", heap.forSourceBytes(16L * 1024 * 1024 - 1))
        assertEquals("4g", heap.forSourceBytes(16L * 1024 * 1024))
        assertEquals("4g", heap.forSourceBytes(32L * 1024 * 1024))
    }

    @Test
    fun `an environment heap applies to every shard ahead of settings`() {
        val environment = mapOf("KSCOPE_WORKER_HEAP" to "6g")
        val heap = WorkerHeap.resolve(environment::get, WorkerSettings(heapMebibytes = 512))

        assertEquals("6g", heap.forSourceBytes(1))
        assertEquals("6g", heap.forSourceBytes(32L * 1024 * 1024))
    }

    @Test
    fun `a settings heap applies to every shard when the environment heap is unusable`() {
        for (value in listOf(null, " ", "invalid", "0")) {
            val environment = mapOf("KSCOPE_WORKER_HEAP" to value)
            val heap = WorkerHeap.resolve(environment::get, WorkerSettings(heapMebibytes = 512))

            assertEquals("512m", heap.forSourceBytes(1))
            assertEquals("512m", heap.forSourceBytes(32L * 1024 * 1024))
        }
    }

    @Test
    fun `the launcher passes each shard heap to the located command without starting a jvm`() {
        val properties = mapOf(WorkerLocator.CLASSPATH_PROPERTY to "worker.jar")
        val locator = WorkerLocator(properties::get, { null }) { null }
        val commands = mutableListOf<List<String>>()
        val launcher = WorkerLauncher({ heap ->
            commands += assertIs<WorkerCommand.Runnable>(locator.command(heap = heap)).arguments
            WorkerCommand.Missing("captured")
        })

        assertIs<WorkerStart.Unavailable>(launcher.start("4g") {})
        assertIs<WorkerStart.Unavailable>(launcher.start("2g") {})

        assertEquals(listOf("-Xmx4g"), commands.first().filter { it.startsWith("-Xmx") })
        assertEquals(listOf("-Xmx2g"), commands.last().filter { it.startsWith("-Xmx") })
    }
}

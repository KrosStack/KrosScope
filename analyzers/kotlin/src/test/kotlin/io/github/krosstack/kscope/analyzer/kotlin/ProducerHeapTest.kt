package io.github.krosstack.kscope.analyzer.kotlin

import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerCommand
import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerConcurrency
import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerLauncher
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.ProduceRequest
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ProducerHeapTest {
    private val fixture = ProducerFixture()
    private val gigabyte = 1L shl 30
    private val mebibyte = 1L shl 20
    private val heaps = Collections.synchronizedList(mutableListOf<String?>())
    private val output = mutableListOf<String>()
    private val launcher = WorkerLauncher({ heap ->
        heaps += heap
        WorkerCommand.Missing("not installed")
    })

    @AfterTest
    fun cleanUp() {
        fixture.close()
    }

    private fun request(requested: List<SourceSetId>, sizes: Map<SourceSetId, Long>): ProduceRequest {
        val request = fixture.requestFor(requested)
        return request.copy(
            units = request.units.map { unit ->
                val artifacts = unit.artifacts.map { it.copy(sizeBytes = sizes.getValue(requireNotNull(it.sourceSet))) }
                AnalysisUnit(unit.owner, artifacts, unit.sourceSet, unit.module)
            },
            artifacts = request.artifacts.map { it.copy(sizeBytes = sizes.getValue(requireNotNull(it.sourceSet))) },
        )
    }

    private fun producer(concurrency: WorkerConcurrency): KotlinAnalyzerProducer =
        KotlinAnalyzerProducer(launcher, concurrency, output::add)

    @Test
    fun `context source does not raise the heap of a shard`() {
        val request = request(
            listOf(fixture.app),
            mapOf(fixture.app to 2 * mebibyte, fixture.lib to 14 * mebibyte, fixture.other to 32 * mebibyte),
        )

        fixture.run(producer(WorkerConcurrency(8)), request)

        assertEquals(listOf("2g"), heaps)
        assertEquals(emptyList(), output)
    }

    @Test
    fun `a shard whose analysed source reaches the threshold gets the large heap`() {
        val request = request(
            listOf(fixture.app),
            mapOf(fixture.app to 16 * mebibyte, fixture.lib to mebibyte, fixture.other to mebibyte),
        )

        fixture.run(producer(WorkerConcurrency(8)), request)

        assertEquals(listOf("4g"), heaps)
        assertEquals(emptyList(), output)
    }

    @Test
    fun `a short memory budget preserves the large heap of a single worker`() {
        val concurrency = WorkerConcurrency.resolve({ null }, processors = 16, { 4 * gigabyte })
        val request = request(
            listOf(fixture.app),
            mapOf(fixture.app to 16 * mebibyte, fixture.lib to 1L, fixture.other to 1L),
        )

        fixture.run(producer(concurrency), request)

        assertEquals(listOf("4g"), heaps)
        assertEquals(emptyList(), output)
    }

    @Test
    fun `a large shard can reduce the count and the producer launches the mixed heaps`() {
        val concurrency = WorkerConcurrency.resolve({ null }, processors = 16, { 12 * gigabyte })
        val request = request(
            listOf(fixture.app, fixture.lib, fixture.other),
            mapOf(fixture.app to 20 * mebibyte, fixture.lib to 8 * mebibyte, fixture.other to 2 * mebibyte),
        )

        val batches = fixture.run(producer(concurrency), request)

        assertEquals(listOf("2g", "4g"), heaps.sortedBy { it })
        assertEquals(3, batches.size)
        assertEquals(emptyList(), output)
    }

    @Test
    fun `source outside a small single shard request does not raise its heap`() {
        val request = request(
            listOf(fixture.app),
            mapOf(fixture.app to mebibyte, fixture.lib to mebibyte, fixture.other to 32 * mebibyte),
        )

        fixture.run(producer(WorkerConcurrency(8)), request)

        assertEquals(listOf("2g"), heaps)
        assertEquals(emptyList(), output)
    }

    @Test
    fun `an environment count bypasses the memory warning and launches every shard`() {
        val environment = mapOf("KSCOPE_WORKERS" to "3")
        val concurrency = WorkerConcurrency.resolve(environment::get, processors = 1, { gigabyte })
        val request = request(
            listOf(fixture.app, fixture.lib, fixture.other),
            mapOf(fixture.app to 16 * mebibyte, fixture.lib to 4 * mebibyte, fixture.other to 4 * mebibyte),
        )

        fixture.run(producer(concurrency), request)

        assertEquals(listOf("2g", "2g", "4g"), heaps.sortedBy { it })
        assertEquals(emptyList(), output)
    }
}

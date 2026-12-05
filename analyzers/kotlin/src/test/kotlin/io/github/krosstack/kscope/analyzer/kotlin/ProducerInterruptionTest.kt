package io.github.krosstack.kscope.analyzer.kotlin

import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerCommand
import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerConcurrency
import io.github.krosstack.kscope.analyzer.kotlin.process.WorkerLauncher
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.ProduceRequest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ProducerInterruptionTest {
    private val fixture = ProducerFixture()

    @AfterTest
    fun cleanUp() {
        fixture.close()
    }

    private fun inflated(artifact: Artifact) = artifact.copy(sizeBytes = SHARE_BYTES)

    private fun heavyRequest(requested: List<SourceSetId>): ProduceRequest {
        val units = requested.map { id ->
            val unit = fixture.unitOf(id)
            AnalysisUnit(unit.owner, unit.artifacts.map(::inflated), unit.sourceSet, unit.module)
        }
        val request = fixture.requestFor(requested)
        return request.copy(units = units, artifacts = request.artifacts.map(::inflated))
    }

    @Test
    fun `an interrupted scan leaves only after the analysis of every shard has ended`() {
        val request = heavyRequest(listOf(fixture.app, fixture.lib, fixture.other))
        val started = CountDownLatch(SHARDS)
        val finish = CountDownLatch(1)
        val ended = AtomicInteger()
        val scanThread = Thread.currentThread()
        val interrupter = thread(isDaemon = true) {
            started.await()
            scanThread.interrupt()
        }
        val slowLauncher = WorkerLauncher({
            started.countDown()
            try {
                finish.await()
            } catch (_: InterruptedException) {
                ended.incrementAndGet()
            }
            WorkerCommand.Missing("slow")
        })
        val analysing = KotlinAnalyzerProducer(slowLauncher, WorkerConcurrency(SHARDS)) {}

        try {
            assertFailsWith<InterruptedException> { fixture.run(analysing, request) }
            assertEquals(SHARDS, ended.get())
        } finally {
            finish.countDown()
            repeat(SHARDS) { started.countDown() }
            joinAndClear(interrupter)
        }
    }

    private fun joinAndClear(interrupter: Thread) {
        while (interrupter.isAlive) {
            try {
                interrupter.join()
            } catch (_: InterruptedException) {
                continue
            }
        }
        Thread.interrupted()
    }

    private companion object {
        const val SHARDS = 3
        const val SHARE_BYTES = 3L * 1024 * 1024
    }
}

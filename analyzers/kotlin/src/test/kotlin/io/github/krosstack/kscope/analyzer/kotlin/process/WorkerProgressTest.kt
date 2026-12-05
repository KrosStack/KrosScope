package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.analyzer.kotlin.process.ModuleSamples.module
import org.junit.jupiter.api.Timeout
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class WorkerProgressTest {
    private val worker = FakeWorkerHarness()
    private val timeouts = WorkerTimeouts(handshake = 1.minutes, response = 1.seconds, shutdown = 10.seconds)
    private val slowTimeouts = WorkerTimeouts(handshake = 1.minutes, response = 3.seconds, shutdown = 10.seconds)

    @AfterTest
    fun cleanUp() {
        worker.close()
    }

    @Test
    fun `advancing progress keeps a slow worker alive and adds no batches`() {
        val process = worker.started("progress-advancing", slowTimeouts)

        val (outcome, batches) = worker.analyse(process, module("one", "a"))

        assertEquals(WorkerOutcome.Completed, outcome)
        assertEquals(1, batches.size)
    }

    @Test
    fun `a new request starts with fresh progress counts`() {
        val process = worker.started("progress-advancing", slowTimeouts)

        repeat(2) {
            val (outcome, batches) = worker.analyse(process, module("one", "a"))
            assertEquals(WorkerOutcome.Completed, outcome)
            assertEquals(1, batches.size)
        }
    }

    @Test
    fun `repeated progress counts time out with the existing message`() {
        assertTimesOut("progress-repeated")
    }

    @Test
    fun `progress for another request times out with the existing message`() {
        assertTimesOut("progress-foreign")
    }

    @Test
    fun `a silent worker times out with the existing message`() {
        assertTimesOut("progress-silent")
    }

    private fun assertTimesOut(mode: String) {
        val process = worker.started(mode, timeouts)

        val (outcome, batches) = worker.analyse(process, module("one", "a"))

        assertEquals("The worker did not answer within 1s", assertIs<WorkerOutcome.Failed>(outcome).message)
        assertEquals(emptyList(), batches)
    }
}

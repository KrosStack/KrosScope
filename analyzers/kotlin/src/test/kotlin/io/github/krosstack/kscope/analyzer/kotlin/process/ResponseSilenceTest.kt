package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.worker.WorkerAnalysisPhase
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class ResponseSilenceTest {
    private var now = 0L
    private val silence = ResponseSilence("a-1", 10.seconds, { now })
    private val progress = WorkerResponse.Progress(
        "a-1",
        SourceSetId("r//:app@main"),
        WorkerAnalysisPhase.DECLARATIONS,
        1,
        10,
    )

    @Test
    fun `only an advancing count of the running request resets the deadline`() {
        now = 6.seconds.inWholeNanoseconds
        silence.observe(progress)
        now = 9.seconds.inWholeNanoseconds
        silence.observe(progress)
        silence.observe(progress.copy(filesDone = 0))
        silence.observe(progress.copy(requestId = "a-2", filesDone = 2))
        assertEquals(7.seconds, silence.remaining())

        silence.observe(progress.copy(filesDone = 2))
        assertEquals(10.seconds, silence.remaining())
    }

    @Test
    fun `each source set and phase has its own increasing count`() {
        silence.observe(progress.copy(filesDone = 10))
        now = 6.seconds.inWholeNanoseconds
        silence.observe(progress.copy(phase = WorkerAnalysisPhase.RELATIONSHIPS))
        assertEquals(10.seconds, silence.remaining())
        now = 9.seconds.inWholeNanoseconds
        silence.observe(progress.copy(sourceSet = SourceSetId("r//:lib@main")))
        assertEquals(10.seconds, silence.remaining())
    }

    @Test
    fun `regressing positive counts do not lower the progress already seen`() {
        silence.observe(progress.copy(filesDone = 5))
        now = 6.seconds.inWholeNanoseconds
        silence.observe(progress.copy(filesDone = 3))
        silence.observe(progress.copy(filesDone = 4))
        assertEquals(4.seconds, silence.remaining())

        silence.observe(progress.copy(filesDone = 6))
        assertEquals(10.seconds, silence.remaining())
    }

    @Test
    fun `zero negative and out of range counts do not reset the deadline`() {
        now = 6.seconds.inWholeNanoseconds
        silence.observe(progress.copy(filesDone = 0))
        silence.observe(progress.copy(filesDone = -1))
        silence.observe(progress.copy(filesDone = 11))
        assertEquals(4.seconds, silence.remaining())
    }

    @Test
    fun `other responses keep resetting the deadline`() {
        now = 6.seconds.inWholeNanoseconds
        silence.observe(WorkerResponse.Completed("another-request"))

        assertEquals(10.seconds, silence.remaining())
    }
}

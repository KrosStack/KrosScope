package io.github.krosstack.kscope.analyzer.kotlin.worker

import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.worker.WorkerAnalysisPhase
import io.github.krosstack.kscope.spi.worker.WorkerProtocol
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import java.io.StringWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class FileProgressTest {
    private val out = StringWriter()
    private var now = 0L
    private val progress = FileProgress("a-1", ResponseWriter(out), { now })
    private val sourceSet = SourceSetId("r//:app@main")

    @Test
    fun `completed files send nothing before the interval and one message at the interval`() {
        val fileDone = progress.files(sourceSet, WorkerAnalysisPhase.RELATIONSHIPS, 3)
        now = 4.seconds.inWholeNanoseconds
        fileDone()
        assertEquals("", out.toString())

        now = 5.seconds.inWholeNanoseconds
        fileDone()
        fileDone()

        assertEquals(
            listOf(WorkerResponse.Progress("a-1", sourceSet, WorkerAnalysisPhase.RELATIONSHIPS, 2, 3)),
            responses(),
        )
    }

    @Test
    fun `the throttle spans source sets and phases and reports their own counts`() {
        val declarations = progress.files(sourceSet, WorkerAnalysisPhase.DECLARATIONS, 2)
        now = 5.seconds.inWholeNanoseconds
        declarations()
        val relationships = progress.files(sourceSet, WorkerAnalysisPhase.RELATIONSHIPS, 2)
        relationships()
        now = 10.seconds.inWholeNanoseconds
        relationships()
        val other = SourceSetId("r//:lib@main")
        val otherFile = progress.files(other, WorkerAnalysisPhase.DECLARATIONS, 1)
        now = 15.seconds.inWholeNanoseconds
        otherFile()

        assertEquals(
            listOf(
                WorkerResponse.Progress("a-1", sourceSet, WorkerAnalysisPhase.DECLARATIONS, 1, 2),
                WorkerResponse.Progress("a-1", sourceSet, WorkerAnalysisPhase.RELATIONSHIPS, 2, 2),
                WorkerResponse.Progress("a-1", other, WorkerAnalysisPhase.DECLARATIONS, 1, 1),
            ),
            responses(),
        )
    }

    @Test
    fun `elapsed time alone emits nothing until a file is done`() {
        val onFileDone = progress.files(sourceSet, WorkerAnalysisPhase.RELATIONSHIPS, 1)
        now = 20.seconds.inWholeNanoseconds

        assertEquals(emptyList(), responses())

        onFileDone()

        assertEquals(
            listOf(WorkerResponse.Progress("a-1", sourceSet, WorkerAnalysisPhase.RELATIONSHIPS, 1, 1)),
            responses(),
        )
    }

    private fun responses(): List<WorkerResponse> =
        out.toString().lineSequence().filter { it.isNotBlank() }.map(WorkerProtocol::decodeResponse).toList()
}

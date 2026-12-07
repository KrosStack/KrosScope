package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessFailure
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer

internal class StreamCapture(private val stream: InputStream) {
    private val content = ByteArrayOutputStream()
    private val failures = ProcessFailures()
    private val thread = Thread {
        failures.attempt(ProcessPhase.COLLECT_OUTPUT) { stream.use { it.copyTo(content) } }
    }.apply {
        isDaemon = true
        start()
    }

    fun finish(): String {
        try {
            failures.cleanup(ProcessPhase.COLLECT_OUTPUT) { thread.join(JOIN_MILLIS) }
            if (thread.isAlive) {
                failures.cleanup(ProcessPhase.COLLECT_OUTPUT, stream::close)
                failures.cleanup(ProcessPhase.COLLECT_OUTPUT) { thread.join(JOIN_MILLIS) }
                if (thread.isAlive) {
                    failures.record(ProcessPhase.COLLECT_OUTPUT, IOException("Capture collector did not stop"))
                }
            }
            return failures.attempt(ProcessPhase.COLLECT_OUTPUT) {
                Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content.toByteArray())).toString()
            } ?: content.toString(Charsets.UTF_8)
        } finally {
            failures.restoreInterrupt()
        }
    }

    fun failures(): List<ProcessFailure> = failures.snapshot()

    private companion object {
        const val JOIN_MILLIS = 15_000L
    }
}

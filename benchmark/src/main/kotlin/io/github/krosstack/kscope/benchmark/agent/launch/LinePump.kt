package io.github.krosstack.kscope.benchmark.agent.launch

import io.github.krosstack.kscope.benchmark.agent.launch.lifecycle.ProcessFailures
import io.github.krosstack.kscope.benchmark.agent.telemetry.TimedLine
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

internal class LinePump(private val stream: InputStream, target: Path, private val startedAt: Long) {
    private val lines = mutableListOf<TimedLine>()
    private val failures = ProcessFailures()
    private val thread = Thread { pump(stream, target) }.apply {
        isDaemon = true
        start()
    }

    private fun pump(stream: InputStream, target: Path) {
        var writer = failures.attempt(ProcessPhase.COLLECT_OUTPUT) { Files.newBufferedWriter(target) }
        try {
            failures.attempt(ProcessPhase.COLLECT_OUTPUT) {
                stream.bufferedReader(Charsets.UTF_8).useLines { sequence ->
                    sequence.forEach { text ->
                        record(text)
                        writer = write(text, writer)
                    }
                }
            }
        } finally {
            failures.cleanup(ProcessPhase.COLLECT_OUTPUT) { writer?.close() }
        }
    }

    private fun record(text: String) {
        val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
        synchronized(lines) { lines += TimedLine(lines.size, elapsed, text) }
    }

    private fun write(text: String, writer: BufferedWriter?): BufferedWriter? {
        if (writer == null) return null
        val written = failures.attempt(ProcessPhase.COLLECT_OUTPUT) {
            writer.write(text)
            writer.newLine()
        }
        return if (written != null) {
            writer
        } else {
            failures.cleanup(ProcessPhase.COLLECT_OUTPUT, writer::close)
            null
        }
    }

    fun finish(): List<TimedLine> {
        try {
            failures.cleanup(ProcessPhase.COLLECT_OUTPUT) { thread.join(JOIN_MILLIS) }
            if (thread.isAlive) {
                failures.cleanup(ProcessPhase.COLLECT_OUTPUT, stream::close)
                failures.cleanup(ProcessPhase.COLLECT_OUTPUT) { thread.join(JOIN_MILLIS) }
                if (thread.isAlive) {
                    failures.record(ProcessPhase.COLLECT_OUTPUT, IOException("Output collector did not stop"))
                }
            }
            return synchronized(lines) { lines.toList() }
        } finally {
            failures.restoreInterrupt()
        }
    }

    fun failures(): List<ProcessFailure> = failures.snapshot()

    private companion object {
        const val JOIN_MILLIS = 15_000L
    }
}

package io.github.krosstack.kscope.benchmark.agent.launch.containment

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.util.concurrent.TimeUnit
import java.util.stream.Stream

internal class OutputClosingProcess(private var alive: Boolean = false, private val onTermination: () -> Unit = {}) :
    Process() {
    private val stdout = SequenceInputStream(
        ByteArrayInputStream("output".toByteArray()),
        InputStream.nullInputStream(),
    )
    private val stderr = SequenceInputStream(
        ByteArrayInputStream("errors".toByteArray()),
        InputStream.nullInputStream(),
    )
    private val stdin = ByteArrayOutputStream()
    private val handle = object : ProcessHandle by ProcessHandle.current() {
        override fun children(): Stream<ProcessHandle> = Stream.empty()

        override fun descendants(): Stream<ProcessHandle> = Stream.empty()

        override fun isAlive(): Boolean = alive

        override fun destroy(): Boolean = stop()

        override fun destroyForcibly(): Boolean = stop()
    }

    override fun getOutputStream(): ByteArrayOutputStream = stdin

    override fun getInputStream(): InputStream = stdout

    override fun getErrorStream(): InputStream = stderr

    override fun isAlive(): Boolean = alive

    override fun waitFor(): Int = exitValue()

    override fun waitFor(timeout: Long, unit: TimeUnit): Boolean = !alive

    override fun exitValue(): Int {
        check(!alive)
        return 0
    }

    override fun toHandle(): ProcessHandle = handle

    override fun destroy() {
        stdout.close()
        stderr.close()
        stop()
    }

    private fun stop(): Boolean {
        alive = false
        onTermination()
        return true
    }
}

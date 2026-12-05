package io.github.krosstack.kscope.service.semantic.process

import io.github.krosstack.kscope.service.semantic.WorkerProcess
import io.github.krosstack.kscope.spi.embedding.EmbeddingProtocol
import io.github.krosstack.kscope.spi.embedding.EmbeddingRequest
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import java.util.stream.Stream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

class WorkerTerminationTest {
    @Test
    fun `close waits for the destroyed worker to release its files`() {
        val child = AwaitedProcess()

        WorkerProcess(listOf("worker"), launch = { child }).use { it.close() }

        assertEquals(listOf("destroy", "wait"), child.events)
        assertEquals(false, child.isAlive)
    }

    @Test
    fun `a malformed handshake waits for the destroyed worker before returning its failure`() {
        val child = AwaitedProcess()

        WorkerProcess(listOf("worker"), launch = { child }).use { worker ->
            assertFailsWith<IOException> {
                worker.exchange(EmbeddingRequest.Handshake(EmbeddingProtocol.VERSION), 10.seconds)
            }
            assertEquals(listOf("destroy", "wait"), child.events)
            assertEquals(false, child.isAlive)
        }
    }

    @Test
    fun `an interrupted close waits for exit and preserves the interrupt`() {
        val child = AwaitedProcess()
        val worker = WorkerProcess(listOf("worker"), launch = { child })
        Thread.currentThread().interrupt()
        try {
            worker.close()

            assertEquals(listOf("destroy", "wait"), child.events)
            assertEquals(false, child.isAlive)
            assertEquals(true, Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
            worker.close()
        }
    }

    private class AwaitedProcess : Process() {
        val events = mutableListOf<String>()
        private var alive = true

        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()

        override fun getInputStream(): InputStream = ByteArrayInputStream("malformed\n".toByteArray())

        override fun getErrorStream(): InputStream = InputStream.nullInputStream()

        override fun waitFor(): Int {
            events += "wait"
            alive = false
            return 0
        }

        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean {
            waitFor()
            return true
        }

        override fun exitValue(): Int = if (alive) throw IllegalThreadStateException("Still running") else 0

        override fun destroy() {
            events += "destroy"
        }

        override fun destroyForcibly(): Process {
            destroy()
            return this
        }

        override fun isAlive(): Boolean = alive

        override fun descendants(): Stream<ProcessHandle> = Stream.empty()
    }
}

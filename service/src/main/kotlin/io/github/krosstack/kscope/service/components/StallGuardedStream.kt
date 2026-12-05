package io.github.krosstack.kscope.service.components

import java.io.IOException
import java.io.InputStream
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal class StallGuardedStream(private val source: InputStream, private val stall: Duration) : InputStream() {
    private val stalled = AtomicBoolean(false)

    override fun read(): Int = guarded { source.read() }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        guarded { source.read(buffer, offset, length) }

    override fun close() = source.close()

    private fun <T> guarded(read: () -> T): T {
        val watch = WATCHDOG.schedule(
            {
                stalled.set(true)
                source.close()
            },
            stall.toMillis(),
            TimeUnit.MILLISECONDS,
        )
        try {
            return read()
        } catch (failure: IOException) {
            throw if (stalled.get()) IOException("Download stalled", failure) else failure
        } finally {
            watch.cancel(false)
        }
    }

    private companion object {
        val WATCHDOG: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "component-download-watchdog").apply { isDaemon = true }
        }
    }
}

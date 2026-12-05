package io.github.krosstack.kscope.cli.service.page

import java.io.InputStream
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

internal class RequestHeadInput(private val client: Socket, private val clock: () -> Long = System::nanoTime) :
    InputStream() {
    private val input = client.getInputStream()
    private val started = clock()

    override fun read(): Int {
        val remaining = TIMEOUT_NANOS - (clock() - started)
        if (remaining <= 0) throw SocketTimeoutException("Request head timed out")
        client.soTimeout = TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1).toInt()
        val next = input.read()
        if (clock() - started >= TIMEOUT_NANOS) throw SocketTimeoutException("Request head timed out")
        return next
    }

    private companion object {
        const val TIMEOUT_NANOS = 5_000_000_000L
    }
}

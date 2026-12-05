package io.github.krosstack.kscope.service.components

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URI
import java.time.Duration
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertFailsWith

class HttpDownloadDeadlineTest {
    @Test
    fun `a mirror that never sends headers fails the download`() = withServer(sendHeaders = false) { uri ->
        assertTimeoutPreemptively(LIMIT) {
            assertFailsWith<IOException> { HttpDownload(STALL)(uri) }
        }
    }

    @Test
    fun `a mirror that stops sending the body fails the read`() = withServer(sendHeaders = true) { uri ->
        assertTimeoutPreemptively(LIMIT) {
            HttpDownload(STALL)(uri).use { input ->
                assertFailsWith<IOException> { input.readAllBytes() }
            }
        }
    }

    private fun withServer(sendHeaders: Boolean, action: (URI) -> Unit) {
        val release = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            if (sendHeaders) {
                exchange.sendResponseHeaders(200, BODY_BYTES)
                exchange.responseBody.write(ByteArray(PARTIAL_BYTES))
                exchange.responseBody.flush()
            }
            release.await()
            exchange.close()
        }
        server.start()
        try {
            action(URI("http://127.0.0.1:${server.address.port}/component"))
        } finally {
            release.countDown()
            server.stop(0)
        }
    }

    private companion object {
        val STALL: Duration = Duration.ofMillis(300)
        val LIMIT: Duration = Duration.ofSeconds(10)
        const val BODY_BYTES = 1_000_000L
        const val PARTIAL_BYTES = 1_000
    }
}

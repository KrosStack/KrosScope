package io.github.krosstack.kscope.cli.service.page

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

internal class StatusPageServer private constructor(
    private val socket: ServerSocket,
    token: String,
    render: () -> String,
) : AutoCloseable {
    private val router = StatusPageRouter(token, socket.localPort, render)
    private val handlers = ThreadPoolExecutor(
        HANDLERS,
        HANDLERS,
        0,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(WAITING),
        { task -> Thread(task, "kscope-service-page").apply { isDaemon = true } },
    )
    private val connections = ConcurrentHashMap.newKeySet<Socket>()
    private val acceptor = Thread(::accept, "kscope-service-page-accept").apply { isDaemon = true }
    val url = "http://127.0.0.1:${socket.localPort}/$token/"
    val boundAddress: InetAddress get() = socket.inetAddress

    fun start() = acceptor.start()

    override fun close() {
        socket.close()
        if (acceptor.isAlive) acceptor.join()
        handlers.shutdownNow()
        connections.forEach(::closeQuietly)
        handlers.awaitTermination(GRACE_SECONDS, TimeUnit.SECONDS)
    }

    private fun accept() {
        try {
            while (true) hand(socket.accept())
        } catch (_: IOException) {
            return
        }
    }

    private fun hand(connection: Socket) {
        connections += connection
        try {
            handlers.execute { answer(connection) }
        } catch (_: RejectedExecutionException) {
            release(connection)
        }
    }

    private fun release(connection: Socket) {
        connections -= connection
        closeQuietly(connection)
    }

    private fun closeQuietly(connection: Socket) {
        try {
            connection.close()
        } catch (_: IOException) {
            return
        }
    }

    private fun answer(connection: Socket) {
        connection.use { client ->
            try {
                val request = StatusPageRequest.read(client)
                client.getOutputStream().apply {
                    write(router.answer(request).toBytes())
                    flush()
                }
            } catch (_: IOException) {
                return
            } finally {
                connections -= client
            }
        }
    }

    companion object {
        private const val HANDLERS = 4
        private const val WAITING = 8
        private const val GRACE_SECONDS = 5L

        fun open(token: String, render: () -> String): StatusPageServer {
            val listener = ServerSocket()
            try {
                listener.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), WAITING)
                return StatusPageServer(listener, token, render)
            } catch (failure: IOException) {
                listener.close()
                throw failure
            }
        }
    }
}

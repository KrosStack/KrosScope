package io.github.krosstack.kscope.service.components

import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

internal class HttpDownload(private val stall: Duration = DEFAULT_STALL) : (URI) -> InputStream {
    override fun invoke(uri: URI): InputStream {
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(stall).build()
        val request = HttpRequest.newBuilder(uri).timeout(stall).build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        if (response.statusCode() !in SUCCESS) {
            response.body().close()
            throw IOException("HTTP ${response.statusCode()}")
        }
        return StallGuardedStream(response.body(), stall)
    }

    private companion object {
        val DEFAULT_STALL: Duration = Duration.ofSeconds(60)
        val SUCCESS = 200..299
    }
}

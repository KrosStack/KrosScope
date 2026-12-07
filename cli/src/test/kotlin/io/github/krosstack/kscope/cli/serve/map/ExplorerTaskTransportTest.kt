package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.service.page.StatusPageRequest
import io.github.krosstack.kscope.service.map.explorer.task.MAX_TASK_CHARACTERS
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerTaskTransportTest {
    @Test
    fun `the encoded task accepted by the page fits the request head through the character limit`() {
        val api = ExplorerPageSupport.resource("api.js")
        val address = ExplorerPageSupport.resource("address.js")
        assertTrue(api.contains("queryString(params)"))
        assertTrue(address.contains("encodeURIComponent(value)"))
        val tasks = listOf("\u4e2d".repeat(1_000) + " word", "\u4e2d".repeat(MAX_TASK_CHARACTERS - 2) + " x")
        for (task in tasks) {
            val query = "q=${URLEncoder.encode(task, Charsets.UTF_8)}&all=1"
            for (route in listOf("search", "tasks")) {
                val target = "/secret/api/$route?$query"
                val head = "GET $target HTTP/1.1\r\nHost: 127.0.0.1:4242\r\n\r\n"

                val request = StatusPageRequest.read(head.byteInputStream(Charsets.ISO_8859_1))

                assertEquals(StatusPageRequest("GET", target, "127.0.0.1:4242"), request)
                assertEquals(task, MapQuery.parse(query)?.get("q"))
            }
        }
    }
}

package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inScannedWorkspace
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.map.MapAddress
import io.github.krosstack.kscope.cli.serve.map.nodeId
import io.github.krosstack.kscope.cli.serve.withTestServer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServeExplorerMapTest {
    private val settings = ServeSettings(mapEnabled = true)

    @Test
    fun `each explorer route answers JSON with the snapshot version`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                assertEquals(200, address.get("api/tree").status)
                val map = address.get("api/tree")
                val file = URLEncoder.encode(map.nodeId("Lib.kt"), Charsets.UTF_8)
                val paths = listOf("api/tree", "api/select?node=$file", "api/search?q=Lib", "api/key")

                paths.forEach { path ->
                    val answer = address.get(path)
                    assertEquals(200, answer.status, path)
                    assertEquals(map.headers["x-map-version"], answer.headers["x-map-version"], path)
                    assertEquals("application/json; charset=utf-8", answer.headers["content-type"])
                    assertTrue(answer.json().isNotEmpty(), path)
                }
                assertTrue(address.get("api/tree").json().getValue("root").jsonObject.containsKey("id"))
                assertEquals(9, address.get("api/key").json().getValue("roles").jsonArray.size)
            }
        }
    }

    @Test
    fun `missing and unknown selections get the explorer refusal`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val file = URLEncoder.encode(address.get("api/tree").nodeId("Lib.kt"), Charsets.UTF_8)

                listOf("api/select", "api/select?node=unknown", "api/select?node=$file&symbol=unknown").forEach {
                    val answer = address.get(it)
                    assertEquals(404, answer.status)
                    assertEquals("{\"error\":\"The map has no such node.\"}", answer.body)
                }
                assertEquals(200, address.get("api/search").status)
                assertEquals("{}", address.get("api/search").body)
            }
        }
    }

    @Test
    fun `all explorer routes stay behind the token loopback host and GET guards`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))

                listOf("tree", "select?node=w%3A", "search?q=Lib", "key").forEach { route ->
                    assertEquals(403, address.get("api/$route", host = "example.invalid:${address.port}").status)
                    assertEquals(405, address.get("api/$route", method = "POST").status)
                    val request = "GET /wrong/api/$route HTTP/1.1\r\nHost: 127.0.0.1:${address.port}\r\n\r\n"
                    assertEquals(404, address.raw(request).status)
                }
            }
        }
    }

    @Test
    fun `tree key and empty search are available without an index`() {
        inWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val tree = address.get("api/tree")
                val key = address.get("api/key")

                assertEquals(200, tree.status)
                assertEquals(200, key.status)
                assertEquals(tree.headers["x-map-version"], key.headers["x-map-version"])
                assertEquals("{}", address.get("api/search?q=%20%20").body)
                assertEquals(404, address.get("api/select?node=unknown").status)
            }
        }
    }
}

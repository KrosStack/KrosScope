package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inScannedWorkspace
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.map.MapAddress
import io.github.krosstack.kscope.cli.serve.map.members
import io.github.krosstack.kscope.cli.serve.map.nodeId
import io.github.krosstack.kscope.cli.serve.withTestServer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServeUsesHierarchyTest {
    private val settings = ServeSettings(mapEnabled = true)

    @Test
    fun `uses and hierarchy answer JSON with the current snapshot version`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val overview = address.get("api/tree")
                val node = overview.nodeId("Lib.kt")
                val file = encode(node)
                val symbol = address.members(node)
                    .first { it.jsonObject.getValue("name").jsonPrimitive.content == "Lib" }
                    .jsonObject.getValue("symbol").jsonPrimitive.content
                val routes = listOf("api/uses?node=$file", "api/uses?node=$file&symbol=${encode(symbol)}")

                (routes + "api/hierarchy?symbol=${encode(symbol)}").forEach { path ->
                    val answer = address.get(path)
                    assertEquals(200, answer.status, path)
                    assertEquals(overview.headers["x-map-version"], answer.headers["x-map-version"], path)
                    assertEquals("application/json; charset=utf-8", answer.headers["content-type"])
                }
                val side = address.get(routes.first()).json().getValue("uses").jsonObject
                assertTrue(side.keys.containsAll(listOf("heading", "groups", "tests", "empty")))
                assertEquals("Uses", side.getValue("heading").jsonPrimitive.content)
                assertEquals("nothing", side.getValue("empty").jsonPrimitive.content)
                val hierarchy = address.get("api/hierarchy?symbol=${encode(symbol)}").json()
                val fields = setOf("above", "here", "below", "overrides", "overriding")
                assertEquals(fields, hierarchy.keys)
            }
        }
    }

    @Test
    fun `missing and unknown ids get the existing JSON refusal`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val routes = listOf(
                    "uses",
                    "uses?node=unknown",
                    "uses?node=w%3A&symbol=unknown",
                    "hierarchy",
                    "hierarchy?symbol=unknown",
                )

                routes.forEach { route ->
                    val answer = address.get("api/$route")
                    assertEquals(404, answer.status)
                    assertEquals("{\"error\":\"The map has no such node.\"}", answer.body)
                }
            }
        }
    }

    @Test
    fun `both routes retain token loopback host and method guards`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))

                listOf("uses?node=w%3A", "hierarchy?symbol=unknown").forEach { route ->
                    assertEquals(403, address.get("api/$route", host = "example.invalid:${address.port}").status)
                    assertEquals(403, address.get("api/$route", host = "127.0.0.2:${address.port}").status)
                    assertEquals(405, address.get("api/$route", method = "POST").status)
                    val request = "GET /wrong/api/$route HTTP/1.1\r\nHost: 127.0.0.1:${address.port}\r\n\r\n"
                    assertEquals(404, address.raw(request).status)
                }
            }
        }
    }

    @Test
    fun `an empty snapshot answers uses and refuses absent hierarchy symbols`() {
        inWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))

                assertEquals(200, address.get("api/uses?node=w%3A").status)
                assertEquals(404, address.get("api/hierarchy?symbol=unknown").status)
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)
}

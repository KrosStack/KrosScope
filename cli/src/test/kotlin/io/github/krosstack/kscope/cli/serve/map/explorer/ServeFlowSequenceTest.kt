package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.map.MapAddress
import io.github.krosstack.kscope.cli.serve.map.nodeId
import io.github.krosstack.kscope.cli.serve.withTestServer
import io.github.krosstack.kscope.cli.writeFile
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServeFlowSequenceTest {
    private val settings = ServeSettings(mapEnabled = true)

    @Test
    fun `flow and sequence answer JSON with the snapshot version and only state one adds state`() {
        withFlowMap { address, selection ->
            val overview = address.get("api/tree")
            val flow = address.get("api/flow?$selection")
            val sequence = address.get("api/sequence?$selection")

            listOf(flow, sequence).forEach { answer ->
                assertEquals(200, answer.status)
                assertEquals(overview.headers["x-map-version"], answer.headers["x-map-version"])
                assertEquals("application/json; charset=utf-8", answer.headers["content-type"])
            }
            assertEquals(setOf("kind", "title", "bands", "boxes", "arrows", "chips"), flow.json().keys)
            val chip = flow.json().getValue("chips").jsonArray.single().jsonObject
            assertEquals("+2 state", chip.getValue("label").jsonPrimitive.content)
            assertEquals(setOf("title", "participants", "steps"), sequence.json().keys)
            val state = address.get("api/flow?$selection&state=1")
            assertEquals(200, state.status)
            assertEquals(
                2,
                state.json().getValue("boxes").jsonArray.count {
                    it.jsonObject["isState"]?.jsonPrimitive?.content == "true"
                },
            )
            listOf("0", "true").forEach { value ->
                assertEquals(flow.body, address.get("api/flow?$selection&state=$value").body)
            }
            assertEquals(flow.body, address.get("api/flow?$selection&boxes=1&starters=0&depth=0").body)
        }
    }

    @Test
    fun `wrong missing and mismatched ids retain the existing JSON refusal and types have no sequence`() {
        withFlowMap { address, selection ->
            val otherFile = encode(address.get("api/tree").nodeId("README.md"))
            val file = selection.substringBefore('&')
            val type = address.get("api/select?$file").json().getValue("members").jsonArray
                .first { it.jsonObject.getValue("name").jsonPrimitive.content == "Model" }
                .jsonObject.getValue("symbol").jsonPrimitive.content
            val routes = listOf(
                "flow",
                "sequence",
                "flow?node=unknown",
                "sequence?node=unknown",
                "flow?$file",
                "sequence?$file",
                "flow?$file&symbol=unknown",
                "sequence?$file&symbol=unknown",
                "flow?node=unknown&${selection.substringAfter('&')}",
                "sequence?node=unknown&${selection.substringAfter('&')}",
                "flow?node=$otherFile&${selection.substringAfter('&')}",
                "sequence?node=$otherFile&${selection.substringAfter('&')}",
                "sequence?$file&symbol=${encode(type)}",
            )

            assertEquals(200, address.get("api/flow?$file&symbol=${encode(type)}").status)
            routes.forEach { route ->
                val answer = address.get("api/$route")
                assertEquals(404, answer.status, route)
                assertEquals("{\"error\":\"The map has no such node.\"}", answer.body, route)
            }
        }
    }

    @Test
    fun `flow and sequence retain token loopback host and method guards`() {
        withFlowMap { address, selection ->
            listOf("flow", "sequence").forEach { route ->
                val path = "api/$route?$selection"
                assertEquals(403, address.get(path, host = "example.invalid:${address.port}").status)
                assertEquals(403, address.get(path, host = "127.0.0.2:${address.port}").status)
                assertEquals(405, address.get(path, method = "POST").status)
                val request = "GET /wrong/$path HTTP/1.1\r\nHost: 127.0.0.1:${address.port}\r\n\r\n"
                assertEquals(404, address.raw(request).status)
            }
        }
    }

    @Test
    fun `empty snapshots have neither picture`() {
        inWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))

                assertEquals(404, address.get("api/flow?node=w%3A&symbol=unknown").status)
                assertEquals(404, address.get("api/sequence?node=w%3A&symbol=unknown").status)
            }
        }
    }

    private fun withFlowMap(block: (MapAddress, String) -> Unit) {
        inWorkspace { root ->
            writeFile(
                root,
                "lib/src/main/kotlin/Lib.kt",
                """
                    class Store { fun write() {} fun read() = 1 }
                    class Model(val store: Store) { fun save() { store.write() } }
                    class Screen(val model: Model, val store: Store) {
                        val state = store.read()
                        fun render() { model.save(); println(state) }
                    }
                """.trimIndent() + "\n",
            )
            val scan = runKscope("scan", "--workspace", root.toString())
            check(scan.statusCode == 0) { scan.output }
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val file = encode(address.get("api/tree").nodeId("Lib.kt"))
                val member = address.get("api/select?node=$file").json().getValue("members").jsonArray
                    .first { it.jsonObject.getValue("name").jsonPrimitive.content == "save" }.jsonObject
                val symbol = member.getValue("symbol").jsonPrimitive.content
                assertTrue(symbol.isNotEmpty())
                block(address, "node=$file&symbol=${encode(symbol)}")
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)
}

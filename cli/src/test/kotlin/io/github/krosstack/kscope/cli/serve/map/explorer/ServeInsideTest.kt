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

class ServeInsideTest {
    private val settings = ServeSettings(mapEnabled = true)

    @Test
    fun `inside never hides the thirteenth connected box`() {
        withLimitedMap { address, _ ->
            val route = "api/inside?node=w%3A"
            val first = address.get(route)
            val all = address.get("$route&all=1")

            assertEquals(200, first.status)
            assertEquals(200, all.status)
            assertEquals(13, first.json().getValue("boxes").jsonArray.size)
            assertEquals(13, all.json().getValue("boxes").jsonArray.size)
            assertEquals(false, "chips" in first.json())
            listOf("0", "true").forEach { value ->
                val answer = address.get("$route&all=$value")
                assertEquals(200, answer.status)
                assertEquals(first.body, answer.body)
            }
        }
    }

    @Test
    fun `inside pair shows six of eight rows and only all equals one removes more`() {
        withLimitedMap { address, route ->
            val first = address.get(route)
            val all = address.get("$route&all=1")

            assertEquals(200, first.status)
            assertEquals(200, all.status)
            assertEquals(6, first.json().getValue("rows").jsonArray.size)
            assertEquals("+2 more", first.json().getValue("more").jsonPrimitive.content)
            assertEquals(8, all.json().getValue("rows").jsonArray.size)
            assertEquals(false, "more" in all.json())
            listOf("0", "true").forEach { value ->
                val answer = address.get("$route&all=$value")
                assertEquals(200, answer.status)
                assertEquals(first.body, answer.body)
            }
        }
    }

    @Test
    fun `inside and pair answer JSON with the current snapshot version and all accepts one`() {
        withConnectedMap { address, pair ->
            val overview = address.get("api/tree")
            val routes = listOf("api/inside?node=w%3A", pair)

            routes.forEach { route ->
                val answer = address.get(route)
                assertEquals(200, answer.status, route)
                assertEquals(overview.headers["x-map-version"], answer.headers["x-map-version"], route)
                assertEquals("application/json; charset=utf-8", answer.headers["content-type"])
                assertEquals(answer.body, address.get("$route&all=1").body)
                assertEquals(answer.body, address.get("$route&all=0").body)
            }
            val inside = address.get(routes.first()).json()
            val keys = setOf("node", "mode", "declarable", "boxes", "others", "arrows", "othersTitle")
            assertEquals(keys, inside.keys)
            assertEquals("also here", inside.getValue("othersTitle").jsonPrimitive.content)
            assertEquals(2, inside.getValue("boxes").jsonArray.size)
            val rows = address.get(pair).json()
            assertEquals(setOf("from", "to", "rows"), rows.keys)
            assertEquals(1, rows.getValue("rows").jsonArray.size)
        }
    }

    @Test
    fun `missing holders non boxes and empty pairs get the existing JSON refusal`() {
        withConnectedMap { address, pair ->
            val from = pair.substringAfter("&from=").substringBefore('&')
            val to = pair.substringAfter("&to=")
            val routes = listOf(
                "api/inside",
                "api/inside?node=unknown",
                "api/inside/pair",
                "api/inside/pair?node=w%3A",
                "api/inside/pair?node=unknown&from=$from&to=$to",
                "api/inside/pair?node=w%3A&from=unknown&to=$to",
                "api/inside/pair?node=w%3A&from=$from&to=unknown",
                "api/inside/pair?node=w%3A&from=$from",
                "api/inside/pair?node=w%3A&to=$to",
                "api/inside/pair?node=w%3A&from=$to&to=$from",
                "api/inside/pair?node=w%3A&from=$from&to=${encode(address.get("api/tree").nodeId("Lib.kt"))}",
                "api/inside/pair?node=w%3A&from=w%3A&to=w%3A",
            )

            routes.forEach { route ->
                val answer = address.get(route)
                assertEquals(404, answer.status, route)
                assertEquals("{\"error\":\"The map has no such node.\"}", answer.body, route)
            }
        }
    }

    @Test
    fun `both inside routes retain token loopback host and method guards`() {
        withConnectedMap { address, pair ->
            listOf("api/inside?node=w%3A", pair).forEach { route ->
                assertEquals(403, address.get(route, host = "example.invalid:${address.port}").status)
                assertEquals(403, address.get(route, host = "127.0.0.2:${address.port}").status)
                assertEquals(405, address.get(route, method = "POST").status)
                val request = "GET /wrong/$route HTTP/1.1\r\nHost: 127.0.0.1:${address.port}\r\n\r\n"
                assertEquals(404, address.raw(request).status)
            }
        }
    }

    @Test
    fun `a valid leaf and the empty workspace have an empty picture and no pair`() {
        inWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))

                assertEquals(200, address.get("api/inside?node=w%3A").status)
                assertEquals(
                    "{\"node\":\"w:\",\"mode\":\"file\",\"declarable\":false}",
                    address.get("api/inside?node=w%3A").body,
                )
                assertEquals(404, address.get("api/inside/pair?node=w%3A&from=a&to=b").status)
            }
        }
        withConnectedMap { address, _ ->
            val file = encode(address.get("api/tree").nodeId("Lib.kt"))
            assertEquals(200, address.get("api/inside?node=$file").status)
            assertEquals(setOf("node", "mode", "declarable"), address.get("api/inside?node=$file").json().keys)
        }
    }

    private fun withConnectedMap(block: (MapAddress, String) -> Unit) {
        inWorkspace { root ->
            writeFile(root, "settings.gradle.kts", "include(\":lib\", \":client\")\n")
            writeFile(root, "client/build.gradle.kts", "dependencies { implementation(project(\":lib\")) }\n")
            writeFile(root, "client/src/main/kotlin/Client.kt", "class Client\n")
            val scan = runKscope("scan", "--workspace", root.toString())
            check(scan.statusCode == 0) { scan.output }
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val overview = address.get("api/tree")
                val from = encode(overview.nodeId("client"))
                val to = encode(overview.nodeId("lib"))
                block(address, "api/inside/pair?node=w%3A&from=$from&to=$to")
            }
        }
    }

    private fun withLimitedMap(block: (MapAddress, String) -> Unit) {
        inWorkspace { root ->
            val clients = (0..7).map { ":client:row$it" }
            val consumers = clients + (0..10).map { ":extra$it" }
            val includes = (listOf(":lib") + consumers).joinToString(", ") { "\"$it\"" }
            val script = "plugins { id(\"java\") }\ndependencies { implementation(project(\":lib\")) }\n"
            writeFile(root, "settings.gradle.kts", "include($includes)\n")
            consumers.forEach { path ->
                val directory = path.drop(1).replace(':', '/')
                writeFile(root, "$directory/build.gradle.kts", script)
            }
            val scan = runKscope("scan", "--workspace", root.toString())
            check(scan.statusCode == 0) { scan.output }
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val children = address.get("api/tree").json().getValue("root").jsonObject
                    .getValue("children").jsonArray
                val group = children.single { it.jsonObject.getValue("label").jsonPrimitive.content == "client" }
                val from = encode(group.jsonObject.getValue("id").jsonPrimitive.content)
                val to = encode(address.get("api/tree").nodeId("lib"))
                block(address, "api/inside/pair?node=w%3A&from=$from&to=$to")
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)
}

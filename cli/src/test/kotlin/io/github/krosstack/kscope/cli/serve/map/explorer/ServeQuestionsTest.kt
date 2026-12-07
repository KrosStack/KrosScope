package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inScannedWorkspace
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

class ServeQuestionsTest {
    private val settings = ServeSettings(mapEnabled = true)

    @Test
    fun `affects accepts a declaration file and module and uses the selection title and snapshot version`() {
        withQuestionMap { address ->
            val overview = address.get("api/tree")
            val file = encode(overview.nodeId("Lib.kt"))
            val member = address.get("api/select?node=$file").json().getValue("members").jsonArray
                .first { it.jsonObject.getValue("name").jsonPrimitive.content == "greet" }
            val symbol = encode(member.jsonObject.getValue("symbol").jsonPrimitive.content)
            val module = encode(overview.nodeId("lib"))
            listOf("node=$file&symbol=$symbol", "node=$file", "node=$module").forEach { selection ->
                val answer = address.get("api/affects?$selection")
                val selected = address.get("api/select?$selection").json()
                assertEquals(200, answer.status, selection)
                assertEquals(overview.headers["x-map-version"], answer.headers["x-map-version"])
                assertEquals("application/json; charset=utf-8", answer.headers["content-type"])
                assertEquals(selected.getValue("subject").jsonObject.getValue("title"), answer.json()["subject"])
                listOf("0", "true").forEach { all ->
                    assertEquals(answer.body, address.get("api/affects?$selection&all=$all").body)
                }
            }
        }
    }

    @Test
    fun `affects refuses missing unknown unsupported and mismatched identities with the explorer refusal`() {
        withQuestionMap { address ->
            val overview = address.get("api/tree")
            val file = encode(overview.nodeId("Lib.kt"))
            val other = encode(overview.nodeId("Client.kt"))
            val member = address.get("api/select?node=$file").json().getValue("members").jsonArray.first()
            val symbol = encode(member.jsonObject.getValue("symbol").jsonPrimitive.content)
            val routes = listOf(
                "api/affects",
                "api/affects?node=unknown",
                "api/affects?node=w%3A",
                "api/affects?node=$file&symbol=unknown",
                "api/affects?node=$other&symbol=$symbol",
                "api/affects?node=unknown&symbol=$symbol",
                "api/affects?symbol=$symbol",
            )
            routes.forEach { route ->
                val answer = address.get(route)
                assertEquals(404, answer.status, route)
                assertEquals("{\"error\":\"The map has no such node.\"}", answer.body, route)
            }
        }
    }

    @Test
    fun `task answers are versioned JSON and every handed out file and declaration selects`() {
        withQuestionMap { address ->
            val answer = address.get("api/tasks?q=Lib%20greet&all=1")
            assertEquals(200, answer.status)
            assertEquals("application/json; charset=utf-8", answer.headers["content-type"])
            assertEquals(address.get("api/tree").headers["x-map-version"], answer.headers["x-map-version"])
            assertEquals("Lib greet", answer.json().getValue("query").jsonPrimitive.content)
            val groups = answer.json().getValue("groups").jsonArray
            assertTrue(groups.isNotEmpty())
            groups.flatMap { it.jsonObject.getValue("rows").jsonArray }.forEach { item ->
                val row = item.jsonObject
                val node = encode(row.getValue("node").jsonPrimitive.content)
                assertEquals(200, address.get("api/select?node=$node").status)
                row["declarations"]?.jsonArray.orEmpty().forEach { declaration ->
                    val symbol = encode(declaration.jsonObject.getValue("symbol").jsonPrimitive.content)
                    assertEquals(200, address.get("api/select?node=$node&symbol=$symbol").status)
                }
            }
        }
    }

    @Test
    fun `tasks reject blank and overlong text and accept the boundary`() {
        withQuestionMap { address ->
            val blank = "{\"error\":\"Name a task with text.\"}"
            val overlong = "{\"error\":\"A task is at most 2000 characters.\"}"
            val cases = listOf("" to blank, "?q=" to blank, "?q=%20%09" to blank, "?q=${"x".repeat(2_001)}" to overlong)
            cases.forEach { (query, body) ->
                val answer = address.get("api/tasks$query")
                assertEquals(400, answer.status, query)
                assertEquals(body, answer.body, query)
            }
            assertEquals(200, address.get("api/tasks?q=${"x".repeat(2_000)}").status)
            assertEquals(
                "{\"query\":\"xyzzyunmatched xyzzyunmatched\",\"finding\":" +
                    "\"No file of the project matches these words.\"}",
                address.get("api/tasks?q=xyzzyunmatched%20xyzzyunmatched").body,
            )
        }
    }

    @Test
    fun `affects and tasks retain token loopback host and method guards`() {
        withQuestionMap { address ->
            val file = encode(address.get("api/tree").nodeId("Lib.kt"))
            listOf("api/affects?node=$file", "api/tasks?q=Lib%20greet").forEach { route ->
                assertEquals(403, address.get(route, host = "example.invalid:${address.port}").status)
                assertEquals(403, address.get(route, host = "127.0.0.2:${address.port}").status)
                assertEquals(405, address.get(route, method = "POST").status)
                val request = "GET /wrong/$route HTTP/1.1\r\nHost: 127.0.0.1:${address.port}\r\n\r\n"
                assertEquals(404, address.raw(request).status)
            }
        }
    }

    @Test
    fun `search supplies the task action only for several words and keeps blank and single word fields`() {
        inScannedWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val action = address.get("api/search?q=follow%20topic").json().getValue("task").jsonObject
                assertEquals(setOf("label", "q"), action.keys)
                assertEquals("Find the files for this task", action.getValue("label").jsonPrimitive.content)
                assertEquals("follow topic", action.getValue("q").jsonPrimitive.content)
                assertEquals(false, "task" in address.get("api/search?q=Lib").json())
                assertEquals("{}", address.get("api/search?q=%20").body)
            }
        }
    }

    @Test
    fun `an unindexed workspace refuses affects and reports the task conflict`() {
        inWorkspace { root ->
            withTestServer(root, settings) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                assertEquals(404, address.get("api/affects?node=w%3A").status)
                assertEquals(409, address.get("api/tasks?q=follow%20topic").status)
                assertEquals(
                    "{\"error\":\"The workspace has no index. Run `kscope scan` first.\"}",
                    address.get("api/tasks?q=follow%20topic").body,
                )
            }
        }
    }

    @Test
    fun `tasks show six ranked files and only all one removes the remaining count`() {
        withLimitedTaskMap { address ->
            val route = "api/tasks?q=Candidate"
            val first = address.get(route)
            val all = address.get("$route&all=1")
            val head = first.json()
            val group = head.getValue("groups").jsonArray.single().jsonObject
            val whole = all.json()
            val entire = whole.getValue("groups").jsonArray.single().jsonObject

            assertEquals(200, first.status)
            assertEquals(200, all.status)
            assertEquals(6, group.getValue("rows").jsonArray.size)
            assertEquals("+6 more", head.getValue("more").jsonPrimitive.content)
            assertEquals(12, entire.getValue("rows").jsonArray.size)
            assertEquals(false, "more" in whole)
            listOf("0", "true").forEach { value ->
                assertEquals(first.body, address.get("$route&all=$value").body)
            }
        }
    }

    private fun withQuestionMap(block: (MapAddress) -> Unit) {
        inWorkspace { root ->
            writeFile(root, "settings.gradle.kts", "include(\":lib\", \":client\")\n")
            writeFile(root, "lib/src/main/kotlin/Lib.kt", "class Lib { fun greet() = \"hello\" }\n")
            writeFile(root, "client/build.gradle.kts", "dependencies { implementation(project(\":lib\")) }\n")
            writeFile(root, "client/src/main/kotlin/Client.kt", "class Client { fun use() = Lib().greet() }\n")
            val scan = runKscope("scan", "--workspace", root.toString())
            check(scan.statusCode == 0) { scan.output }
            withTestServer(root, settings) { server -> block(MapAddress(checkNotNull(server.mapUrl))) }
        }
    }

    private fun withLimitedTaskMap(block: (MapAddress) -> Unit) {
        inWorkspace { root ->
            for (number in 1..12) {
                writeFile(root, "lib/src/main/kotlin/Candidate$number.kt", "class Candidate$number\n")
            }
            val scan = runKscope("scan", "--workspace", root.toString())
            check(scan.statusCode == 0) { scan.output }
            withTestServer(root, settings) { server -> block(MapAddress(checkNotNull(server.mapUrl))) }
        }
    }

    private fun encode(text: String): String = URLEncoder.encode(text, Charsets.UTF_8)
}

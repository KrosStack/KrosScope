package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.map.MapAddress
import io.github.krosstack.kscope.cli.serve.withTestServer
import io.github.krosstack.kscope.cli.writeFile
import io.github.krosstack.kscope.service.KrosScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals

class ServeExplorerSelectionLinksTest {
    @Test
    fun `member owner and owner trail entry select the owning type through the route`() {
        inWorkspace { root ->
            writeFile(root, "lib/src/main/kotlin/Lib.kt", "class Owner {\n    fun run() = Unit\n}\n")
            KrosScope.open(root).use { it.scan() }
            withTestServer(root, ServeSettings(mapEnabled = true)) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val search = address.get("api/search?q=run")
                assertEquals(200, search.status)
                val hit = search.json().getValue("groups").jsonArray.single().jsonObject
                    .getValue("hits").jsonArray.single().jsonObject
                val member = address.get(selectionPath(hit))
                assertEquals(200, member.status)
                assertEquals(
                    "run",
                    member.json().getValue("subject").jsonObject.getValue("title").jsonPrimitive.content,
                )
                val owner = member.json().getValue("owner").jsonObject
                val trail = member.json().getValue("trail").jsonArray.dropLast(1).last().jsonObject
                val finalTrail = member.json().getValue("trail").jsonArray.last().jsonObject

                assertEquals(member.body, address.get(selectionPath(finalTrail)).body)

                listOf(owner, trail).forEach { entry ->
                    val selected = address.get(selectionPath(entry))
                    assertEquals(200, selected.status)
                    assertEquals(member.headers["x-map-version"], selected.headers["x-map-version"])
                    val subject = selected.json().getValue("subject").jsonObject
                    assertEquals("Owner", subject.getValue("title").jsonPrimitive.content)
                    assertEquals("class", subject.getValue("role").jsonPrimitive.content)
                    assertEquals(owner.getValue("symbol"), entry.getValue("symbol"))
                }
            }
        }
    }

    private fun selectionPath(entry: JsonObject): String {
        val node = URLEncoder.encode(entry.getValue("node").jsonPrimitive.content, Charsets.UTF_8)
        val symbol = URLEncoder.encode(entry.getValue("symbol").jsonPrimitive.content, Charsets.UTF_8)
        return "api/select?node=$node&symbol=$symbol"
    }
}

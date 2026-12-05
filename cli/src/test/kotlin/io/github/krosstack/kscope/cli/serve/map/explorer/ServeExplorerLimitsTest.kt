package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.map.MapAddress
import io.github.krosstack.kscope.cli.serve.withTestServer
import io.github.krosstack.kscope.cli.writeFile
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ServeExplorerLimitsTest {
    @Test
    fun `uses folds each group and only all one shows every row`() {
        withFamily { address, node, symbol ->
            val route = "api/uses?node=$node&symbol=$symbol"
            val first = address.get(route)
            val side = first.json().getValue("usedBy").jsonObject
            val group = side.getValue("groups").jsonArray.single().jsonObject
            val all = address.get("$route&all=1")
            val entire = all.json().getValue("usedBy").jsonObject.getValue("groups").jsonArray.single().jsonObject

            assertEquals(200, first.status)
            assertEquals(200, all.status)
            assertEquals(first.headers["x-map-version"], all.headers["x-map-version"])
            assertEquals(6, group.getValue("rows").jsonArray.size)
            assertEquals("+5 more", group.getValue("more").jsonPrimitive.content)
            assertEquals(11, entire.getValue("rows").jsonArray.size)
            assertFalse("more" in entire)
            listOf("0", "true").forEach { value ->
                assertEquals(first.body, address.get("$route&all=$value").body)
            }
        }
    }

    @Test
    fun `hierarchy folds at nine and only all one shows every family box`() {
        withFamily { address, _, symbol ->
            val route = "api/hierarchy?symbol=$symbol"
            val first = address.get(route)
            val level = first.json().getValue("below").jsonObject
            val all = address.get("$route&all=1")
            val entire = all.json().getValue("below").jsonObject

            assertEquals(200, first.status)
            assertEquals(200, all.status)
            assertEquals(first.headers["x-map-version"], all.headers["x-map-version"])
            assertEquals(9, level.getValue("boxes").jsonArray.size)
            assertEquals("+2 more", level.getValue("more").jsonPrimitive.content)
            assertEquals(11, entire.getValue("boxes").jsonArray.size)
            assertFalse("more" in entire)
            listOf("0", "true").forEach { value ->
                assertEquals(first.body, address.get("$route&all=$value").body)
            }
        }
    }

    @Test
    fun `search all one returns every retained hit without more`() {
        withFamily { address, _, _ ->
            val route = "api/search?q=Child"
            val first = address.get(route)
            val group = first.json().getValue("groups").jsonArray.single().jsonObject
            val all = address.get("$route&all=1")
            val entire = all.json().getValue("groups").jsonArray.single().jsonObject

            assertEquals(200, first.status)
            assertEquals(200, all.status)
            assertEquals(6, group.getValue("hits").jsonArray.size)
            assertEquals("+5 more", group.getValue("more").jsonPrimitive.content)
            assertEquals(11, entire.getValue("hits").jsonArray.size)
            assertFalse("more" in entire)
            assertFalse("cut" in entire)
            listOf("0", "true").forEach { value ->
                assertEquals(first.body, address.get("$route&all=$value").body)
            }
        }
    }

    private fun withFamily(block: (MapAddress, String, String) -> Unit) {
        inWorkspace { root ->
            writeFile(root, "settings.gradle.kts", "include(\":lib\")\n")
            val children = (0..10).joinToString("\n") { "class Child$it : Subject" }
            writeFile(root, "lib/src/main/kotlin/Family.kt", "interface Subject\n$children\n")
            val scan = runKscope("scan", "--workspace", root.toString())
            check(scan.statusCode == 0) { scan.output }
            withTestServer(root, ServeSettings(mapEnabled = true)) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val hit = address.get("api/search?q=Subject").json().getValue("groups").jsonArray.single().jsonObject
                    .getValue("hits").jsonArray.single().jsonObject
                val node = encode(hit.getValue("node").jsonPrimitive.content)
                val symbol = encode(hit.getValue("symbol").jsonPrimitive.content)
                block(address, node, symbol)
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8)
}

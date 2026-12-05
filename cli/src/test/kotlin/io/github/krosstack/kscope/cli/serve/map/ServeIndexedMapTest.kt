package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.inScannedWorkspace
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.withTestServer
import io.github.krosstack.kscope.cli.writeFile
import io.github.krosstack.kscope.service.KrosScope
import kotlinx.serialization.json.jsonArray
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServeIndexedMapTest {
    private val withMap = ServeSettings(mapEnabled = true)

    private fun encode(text: String) = URLEncoder.encode(text, Charsets.UTF_8)

    @Test
    fun `the map of an indexed workspace lists its files and answers questions about them`() {
        inScannedWorkspace { root ->
            withTestServer(root, withMap) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))

                val map = address.get("api/tree")
                val file = map.nodeId("Lib.kt")
                val node = address.get("api/select?node=${encode(file)}")
                val impact = address.get("api/affects?node=${encode(file)}")
                val task = address.get("api/tasks?q=Lib")

                assertEquals(200, map.status)
                listOf(map, node, impact, task).forEach { assertEquals("1", it.headers["x-map-version"]) }
                assertEquals(200, node.status)
                assertTrue(node.json().getValue("members").jsonArray.isNotEmpty(), node.body)
                assertEquals(200, impact.status)
                assertEquals("Lib.kt", impact.json().text("subject"))
                assertEquals(200, task.status)
                assertTrue(task.json().getValue("groups").jsonArray.isNotEmpty(), task.body)
            }
        }
    }

    @Test
    fun `an index that another process rebuilds is announced to a viewer with a new version`() {
        inScannedWorkspace { root ->
            withTestServer(root, withMap) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                address.events().use { stream ->
                    val first = stream.untilIndexed().version

                    writeFile(root, "lib/src/main/kotlin/Extra.kt", "class Extra\n")
                    KrosScope.open(root).use { it.scan() }

                    generateSequence { stream.nextState() }.first { it.version > first }
                    assertTrue(address.get("api/tree").labels().contains("Extra.kt"))
                }
            }
        }
    }
}

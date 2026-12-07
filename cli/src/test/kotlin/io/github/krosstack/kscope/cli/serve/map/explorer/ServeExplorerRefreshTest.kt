package io.github.krosstack.kscope.cli.serve.map.explorer

import io.github.krosstack.kscope.cli.inScannedWorkspace
import io.github.krosstack.kscope.cli.serve.ServeSettings
import io.github.krosstack.kscope.cli.serve.map.MapAddress
import io.github.krosstack.kscope.cli.serve.withTestServer
import io.github.krosstack.kscope.cli.writeFile
import io.github.krosstack.kscope.service.KrosScope
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ServeExplorerRefreshTest {
    @Test
    fun `tree refreshes after another scan without an event subscriber`() {
        inScannedWorkspace { root ->
            withTestServer(root, ServeSettings(mapEnabled = true)) { server ->
                val address = MapAddress(checkNotNull(server.mapUrl))
                val before = address.get("api/tree")
                assertEquals(200, before.status)
                assertFalse(before.body.contains("Extra.kt"))
                val version = assertNotNull(before.headers["x-map-version"]).toInt()
                val readAt = before.json().getValue("readAt").jsonPrimitive.content
                assertEquals(readAt, address.get("api/tree").json().getValue("readAt").jsonPrimitive.content)

                writeFile(root, "lib/src/main/kotlin/Extra.kt", "class Extra\n")
                KrosScope.open(root).use { it.scan() }

                val after = address.get("api/tree")
                assertEquals(200, after.status)
                assertTrue(after.body.contains("Extra.kt"))
                assertTrue(assertNotNull(after.headers["x-map-version"]).toInt() > version)
            }
        }
    }
}

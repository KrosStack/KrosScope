package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.service.page.StatusPageRequest
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class MapRemovedRoutesTest {
    private val host = MapHost(Path.of("workspace"), null) { 0L }
    private val router = MapRouter("secret", PORT, MapAssets { null }, MapApi(host))

    @Test
    fun `the five removed addresses are not found`() {
        val routes = listOf("map", "node?id=unknown", "impact?id=unknown", "task?text=Lib", "diagram?node=unknown")
        routes.forEach { route ->
            val answer = router.answer(StatusPageRequest("GET", "/secret/api/$route", "127.0.0.1:$PORT"))
                as MapResponse.Plain

            assertEquals(404, answer.status, route)
            assertEquals("text/plain; charset=utf-8", answer.contentType, route)
            assertEquals("Not Found\n", answer.body.toString(Charsets.UTF_8), route)
        }
    }

    private companion object {
        const val PORT = 4321
    }
}

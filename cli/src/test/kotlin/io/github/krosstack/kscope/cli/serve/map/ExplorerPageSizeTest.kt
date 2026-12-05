package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.files
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.functionLineCounts
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.resource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerPageSizeTest {
    @Test
    fun `every page script fits the file line limit`() {
        files.filter { it.endsWith(".js") }.forEach { name ->
            assertTrue(resource(name).lines().size <= 400, name)
        }
    }

    @Test
    fun `every page function fits the function line limit`() {
        files.filter { it.endsWith(".js") }.forEach { name ->
            assertEquals(emptyList(), functionLineCounts(resource(name)).filter { it > 40 }, name)
        }
    }

    @Test
    fun `function line checker includes nested callbacks and class methods`() {
        val source = """
            function draw() {
              const ready = () => {
                return true;
              };
            }
            class Picture {
              render() {
                return null;
              }
            }
        """.trimIndent()
        assertEquals(listOf(5, 3, 3), functionLineCounts(source))
    }
}

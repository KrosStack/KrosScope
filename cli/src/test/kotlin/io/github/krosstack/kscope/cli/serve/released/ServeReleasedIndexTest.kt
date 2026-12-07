package io.github.krosstack.kscope.cli.serve.released

import io.github.krosstack.kscope.cli.command.ScanRunner
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.serve.ServeServices
import io.github.krosstack.kscope.service.KrosScope
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.use as useResource

class ServeReleasedIndexTest {
    private val runner = ScanRunner { root, options, rebuild, verify ->
        KrosScope.open(root, options).useResource { it.scan(rebuild, verify) }
    }

    @Test
    fun `refresh publishes a rebuilt index level while the graph remains released`() {
        inWorkspace { root ->
            scan(root, "syntax")
            ServeServices(root, runner).useResource { services ->
                services.warm()
                services.release()
                assertEquals("syntax", services.indexLevel)

                scan(root, "resolved")
                services.refresh()

                assertEquals("resolved", services.indexLevel)
                assertEquals(true, services.indexed)
                assertFalse(services.loaded)
                assertEquals(0L, services.queries)
            }
        }
    }

    @Test
    fun `refresh publishes the first index without loading the graph`() {
        inWorkspace { root ->
            ServeServices(root, runner).useResource { services ->
                services.refresh()
                assertEquals(false, services.indexed)
                assertEquals(null, services.indexLevel)

                scan(root, "syntax")
                services.refresh()

                assertEquals(true, services.indexed)
                assertEquals("syntax", services.indexLevel)
                assertFalse(services.loaded)
                assertEquals(0L, services.queries)
            }
        }
    }

    @Test
    fun `refresh publishes removal of the index while the graph remains released`() {
        inWorkspace { root ->
            scan(root, "syntax")
            ServeServices(root, runner).useResource { services ->
                services.warm()
                services.release()
                assertEquals(true, services.indexed)

                Files.delete(root.resolve(".kscope/index.db"))
                services.refresh()

                assertEquals(false, services.indexed)
                assertEquals(null, services.indexLevel)
                assertFalse(services.loaded)
                assertEquals(0L, services.queries)
            }
        }
    }

    private fun scan(root: Path, level: String) {
        val result = runKscope("scan", "--level", level, "--quiet", "--no-ml", "--workspace", root.toString())
        assertEquals(0, result.statusCode, result.output)
    }
}

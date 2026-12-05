package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.cli.runKscopeWith
import io.github.krosstack.kscope.cli.serve.withTestServer
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagramServeTest {
    @Test
    fun `a served diagram is byte for byte the one-shot diagram in every kind and format`() {
        inDiagramWorkspace { root ->
            val kinds = listOf(
                listOf("modules"),
                listOf("modules", ":lib", "--depth", "0"),
                listOf("components"),
                listOf("symbol", "Greeter"),
                listOf("symbol", "salute", "--depth", "2"),
                listOf("symbol", "run", "--state"),
                listOf("symbol", "run", "--boxes", "1"),
            )
            withTestServer(root) { server ->
                for (kind in kinds) {
                    for (format in listOf("mermaid", "dot", "json")) {
                        val args = diagramArguments(root, kind + listOf("--format", format))
                        val local = runKscopeWith(listOf("--no-server") + args)
                        val remote = runKscopeWith(args)

                        assertEquals(0, local.statusCode, local.output)
                        assertEquals(local.statusCode, remote.statusCode, args.toString())
                        assertTrue(remote.stdout.isNotEmpty(), args.toString())
                        assertEquals(local.stdout, remote.stdout, args.toString())
                        assertEquals(local.stderr, remote.stderr, args.toString())
                    }
                }
                for (format in listOf("mermaid", "json")) {
                    val args = diagramArguments(root, listOf("symbol", "run", "--sequence", "--format", format))
                    val local = runKscopeWith(listOf("--no-server") + args)
                    val remote = runKscopeWith(args)
                    assertEquals(0, remote.statusCode, remote.output)
                    assertEquals(local.stdout, remote.stdout)
                    assertEquals(local.stderr, remote.stderr)
                }
                assertEquals(kinds.size * 3 + 2, server.requestCount)
            }
        }
    }

    @Test
    fun `a served diagram that is refused ends like the one-shot one`() {
        inDiagramWorkspace { root ->
            val refusals = listOf(
                listOf("symbol", "Absent"),
                listOf("symbol", "Lib"),
                listOf("symbol", "Lib", "--format", "json"),
                listOf("symbol", "value"),
                listOf("modules", ":absent"),
                listOf("modules", "--characters", "10"),
            )
            val refusedByTheClient = listOf(
                listOf("symbol"),
                listOf("modules", "--format", "text"),
                listOf("symbol", "run", "--links", "1"),
                listOf("symbol", "run", "--sequence", "--format", "dot"),
                listOf("symbol", "Greeter", "--sequence"),
                listOf("modules", "--sequence"),
                listOf("components", "--state"),
                listOf("modules", "--boxes", "26"),
            )
            withTestServer(root) { server ->
                refusals.forEach { refusal ->
                    val args = diagramArguments(root, refusal)
                    val local = runKscopeWith(listOf("--no-server") + args)
                    val remote = runKscopeWith(args)

                    assertTrue(local.stdout.isNotEmpty() || local.stderr.isNotEmpty(), args.toString())
                    assertEquals(local.statusCode, remote.statusCode, args.toString())
                    assertEquals(local.stdout, remote.stdout, args.toString())
                    assertEquals(local.stderr, remote.stderr, args.toString())
                }
                assertEquals(refusals.size, server.requestCount)
                refusedByTheClient.forEach { refusal ->
                    val args = diagramArguments(root, refusal)
                    assertEquals(2, runKscopeWith(args).statusCode, args.toString())
                }
                assertEquals(refusals.size, server.requestCount)
            }
        }
    }

    @Test
    fun `structural options and a group have identical local and served bytes`() {
        inStructureWorkspace { root ->
            val requests = listOf(
                listOf("modules", "--tests"),
                listOf("modules", "--all"),
                listOf("modules", "--unresolved"),
                listOf("modules", "--tests", "--all", "--unresolved"),
                listOf("modules", "core"),
                listOf("modules", ":core", "--depth", "0"),
                listOf("components", "--unresolved"),
            )
            withTestServer(root) { server ->
                requests.forEach { assertServedFormats(root, it) }
                assertEquals(requests.size * 3, server.requestCount)
            }
        }
    }

    @Test
    fun `structural options for another kind are refused before any server request`() {
        inStructureWorkspace { root ->
            val requests = listOf(
                listOf("components", "--tests"),
                listOf("components", "--all"),
                listOf("symbol", "Greeter", "--tests"),
                listOf("symbol", "Greeter", "--all"),
                listOf("symbol", "Greeter", "--unresolved"),
            )
            withTestServer(root) { server ->
                requests.forEach { assertClientRefusal(root, it) }
                assertEquals(0, server.requestCount)
            }
        }
    }

    @Test
    fun `sequence preflight prints no extra syntax note locally or through a server`() {
        inDiagramWorkspace(level = "syntax") { root ->
            withTestServer(root) { server ->
                val args = diagramArguments(root, listOf("symbol", "salute", "--sequence"))
                val local = runKscopeWith(listOf("--no-server") + args)
                val remote = runKscopeWith(args)
                assertEquals(0, remote.statusCode, remote.output)
                assertEquals(local.stdout, remote.stdout)
                assertEquals(local.stderr, remote.stderr)
                assertEquals(1, remote.stderr.lineSequence().count { it.startsWith("Index level: syntax;") })
                assertEquals(1, server.requestCount)
            }
        }
    }

    private fun assertClientRefusal(root: Path, request: List<String>) {
        for (format in listOf("mermaid", "dot", "json")) {
            val args = diagramArguments(root, request + listOf("--format", format))
            val local = runKscopeWith(listOf("--no-server") + args)
            val remote = runKscopeWith(args)
            assertEquals(2, local.statusCode, local.output)
            assertEquals(local.statusCode, remote.statusCode, args.toString())
            assertEquals(local.stdout, remote.stdout, args.toString())
            assertEquals(local.stderr, remote.stderr, args.toString())
        }
    }

    private fun assertServedFormats(root: Path, request: List<String>) {
        for (format in listOf("mermaid", "dot", "json")) {
            val args = diagramArguments(root, request + listOf("--format", format))
            val local = runKscopeWith(listOf("--no-server") + args)
            val remote = runKscopeWith(args)
            assertEquals(0, local.statusCode, local.output)
            assertEquals(local.statusCode, remote.statusCode, args.toString())
            assertEquals(local.stdout, remote.stdout, args.toString())
            assertEquals(local.stderr, remote.stderr, args.toString())
        }
    }
}

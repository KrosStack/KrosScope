package io.github.krosstack.kscope.cli.lookup

import io.github.krosstack.kscope.cli.ExitCodes
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.parseJson
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.runKscopeWith
import io.github.krosstack.kscope.cli.serve.withTestServer
import io.github.krosstack.kscope.cli.writeFile
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class AmbiguityLocationsTest {
    @Test
    fun `analyze keeps a root file whose name also names a member`() {
        inWorkspace { root ->
            writeFile(root, "Owner.kt", "package sample\nclass Peer\n")
            writeFile(root, "lib/src/main/kotlin/Owners.kt", "package sample\nclass Owner { fun kt() = Unit }\n")
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val result = runKscope("analyze", "Owner.kt", "--workspace", root.toString(), "--quiet")

            assertEquals(0, result.statusCode, result.output)
            assertEquals(
                "Read \"Owner.kt\" as a file (use --as task to analyse it as a task).",
                result.stdout.lineSequence().first(),
            )
        }
    }

    @Test
    fun `impact keeps the artifact root when the file name also names a member`() {
        inWorkspace { root ->
            writeFile(root, "Owner.kt", "package sample\nclass Peer\n")
            writeFile(root, "lib/src/main/kotlin/Owners.kt", "package sample\nclass Owner { fun kt() = Unit }\n")
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val result = runKscope("impact", "Owner.kt", "--workspace", root.toString(), "--format", "json")

            assertEquals(0, result.statusCode, result.output)
            val paths = parseJson(result.stdout).getValue("roots").jsonArray.mapNotNull {
                it.jsonObject["ref"]?.jsonObject?.getValue("path")?.jsonPrimitive?.content
            }
            assertEquals(listOf("Owner.kt"), paths)
        }
    }

    @Test
    fun `impact accepts a member prefixed by its type`() {
        inWorkspace { root ->
            writeFile(root, "lib/src/main/kotlin/Owners.kt", "package sample\nclass Owner { fun run() = Unit }\n")
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val common = listOf("--workspace", root.toString(), "--quiet", "--format", "json")
            val named = runKscopeWith(listOf("impact", "Owner.run") + common)
            val qualified = runKscopeWith(listOf("impact", "sample.Owner.run") + common)

            assertEquals(0, named.statusCode, named.output)
            assertEquals(0, qualified.statusCode, qualified.output)
            assertEquals(qualified.stdout, named.stdout)
        }
    }

    @Test
    fun `overloaded members keep the existing ambiguous answer`() {
        inWorkspace { root ->
            writeFile(
                root,
                "lib/src/main/kotlin/Overloads.kt",
                "package sample\nclass Owner { fun run() = Unit; fun run(value: Int) = value }\n",
            )
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val result = runKscope("impact", "Owner.run", "--workspace", root.toString(), "--quiet")

            assertEquals(ExitCodes.USAGE, result.statusCode, result.output)
            assertEquals("\"Owner.run\" is ambiguous: 2 declarations match.", result.stdout.lineSequence().first())
            assertTrue("sample/Owner#run()." in result.stdout, result.stdout)
            assertTrue("sample/Owner#run(Int)." in result.stdout, result.stdout)
        }
    }

    @Test
    fun `analyze lists the other overload of a member named with its type`() {
        inWorkspace { root ->
            writeFile(
                root,
                "lib/src/main/kotlin/Overloads.kt",
                "package sample\nclass A { fun on() = Unit; fun on(value: Int) = value }\n",
            )
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val result = runKscope("analyze", "A.on", "--workspace", root.toString(), "--quiet")

            assertEquals(0, result.statusCode, result.output)
            assertTrue("Other declarations with this name (1)" in result.stdout, result.stdout)
            assertTrue("sample/A#on(Int)." in result.stdout || "sample/A#on()." in result.stdout, result.stdout)
        }
    }

    @Test
    fun `two files print locations that select the same declarations in every node command`() {
        inWorkspace { root ->
            writeFile(root, "lib/src/main/kotlin/First.kt", "package first\n\nclass Twin\n")
            writeFile(root, "lib/src/main/kotlin/Second.kt", "package second\n\nclass Twin\n")
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val commands = listOf(listOf("symbol"), listOf("impact"), listOf("related"), listOf("diagram", "symbol"))
            commands.forEach { command ->
                val common = listOf("--workspace", root.toString(), "--quiet")
                val result = runKscopeWith(command + "Twin" + common)
                assertEquals(ExitCodes.USAGE, result.statusCode, result.output)
                assertFalse(result.stdout.contains("or with path:line"), result.stdout)
                for (file in listOf("First", "Second")) {
                    val location = "lib/src/main/kotlin/$file.kt:3"
                    assertTrue(result.stdout.contains(location), result.stdout)
                    val selected = runKscopeWith(command + location + common + listOf("--format", "json"))
                    assertEquals(0, selected.statusCode, selected.output)
                    assertFalse(selected.stdout.contains("\"candidates\""), selected.stdout)
                    assertTrue(selected.stdout.contains("${file.lowercase()}/Twin#"), selected.stdout)
                }
            }
        }
    }

    @Test
    fun `two declarations on one line print ids`() {
        inWorkspace { root ->
            writeFile(root, "lib/src/main/kotlin/Twins.kt", "class First { class Twin }; class Second { class Twin }\n")
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val result = runKscope("symbol", "Twin", "--workspace", root.toString(), "--quiet")
            assertEquals(ExitCodes.USAGE, result.statusCode, result.output)
            assertTrue(result.stdout.contains("First#Twin#"), result.stdout)
            assertTrue(result.stdout.contains("Second#Twin#"), result.stdout)
            assertFalse(result.stdout.contains("Twins.kt:1"), result.stdout)
            assertTrue(result.stdout.contains("or with path:line"), result.stdout)
            val json = runKscope("symbol", "Twin", "--workspace", root.toString(), "--format", "json")
            val id = parseJson(json.stdout).getValue("candidates").jsonArray.last().jsonPrimitive.content
            val chosen = runKscope("analyze", id, "--workspace", root.toString(), "--quiet")
            assertEquals(0, chosen.statusCode, chosen.output)
            assertTrue(chosen.stdout.lineSequence().first().contains("as a name"), chosen.stdout)
            assertFalse(chosen.stdout.contains("Other declarations with this name"), chosen.stdout)
        }
    }

    @Test
    fun `served ambiguous tables and analyze alternatives match local output`() {
        inWorkspace { root ->
            writeFile(root, "lib/src/main/kotlin/First.kt", "package first\n\nclass Twin\n")
            writeFile(root, "lib/src/main/kotlin/Second.kt", "package second\n\nclass Twin\n")
            assertEquals(0, runKscope("scan", "--workspace", root.toString()).statusCode)
            val commands = listOf("symbol", "impact", "related", "diagram symbol", "analyze").map { it.split(" ") }
            withTestServer(root) {
                commands.forEach { command ->
                    val args = command + "Twin" + listOf("--workspace", root.toString(), "--quiet")
                    val local = runKscopeWith(listOf("--no-server") + args)
                    val served = runKscopeWith(args)
                    assertEquals(local.statusCode, served.statusCode, served.output)
                    assertEquals(local.stdout, served.stdout)
                    assertTrue(served.stdout.contains("pass this to choose it"), served.stdout)
                    assertTrue(served.stdout.contains("lib/src/main/kotlin/Second.kt:3"), served.stdout)
                }
            }
        }
    }

    @Test
    fun `the same relative location in two repositories prints the workspace paths that tell them apart`() {
        inSharedNameRepositories { workspace ->
            val result = workspace.stated(listOf("symbol", "Twin", "--quiet"))
            assertEquals(ExitCodes.USAGE, result.statusCode, result.output)
            assertFalse(result.stdout.contains("kscope gradle "), result.stdout)
            assertTrue(result.stdout.contains("application/lib/src/main/kotlin/Twin.kt:1"), result.stdout)
            assertTrue(result.stdout.contains("library/lib/src/main/kotlin/Twin.kt:1"), result.stdout)
        }
    }
}

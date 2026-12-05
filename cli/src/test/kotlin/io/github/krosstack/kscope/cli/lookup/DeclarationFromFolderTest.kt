package io.github.krosstack.kscope.cli.lookup

import io.github.krosstack.kscope.cli.ExitCodes
import io.github.krosstack.kscope.cli.parseJson
import io.github.krosstack.kscope.cli.writeFile
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class DeclarationFromFolderTest {
    private fun NestedWorkspace.twins(): List<String> {
        writeFile(root, "settings.gradle.kts", "include(\":app\", \":lib\")\n")
        writeFile(root, "build.gradle.kts", "")
        writeFile(root, "app/build.gradle.kts", "")
        writeFile(root, "lib/build.gradle.kts", "")
        writeFile(root, "src/main/kotlin/Twin.kt", "package top\n\nclass Twin\n")
        writeFile(root, "app/src/main/kotlin/Twin.kt", "package app\n\nclass Twin\n")
        writeFile(root, "lib/src/main/kotlin/Twin.kt", "package lib\n\nclass Twin\n")
        scanned(root)
        return listOf("top", "app", "lib")
    }

    private fun values(output: String): List<String> = output.lines().dropWhile { !it.contains("pass this") }
        .drop(1).takeWhile { it.isNotBlank() && it.startsWith("  ") }
        .map { it.trim().split(Regex("[ ]{2,}")).last() }

    private fun NestedWorkspace.assertEveryValueChoosesOne(from: Path, packages: List<String>) {
        val listing = runIn(from, base, listOf("symbol", "Twin", "--quiet"))
        assertEquals(ExitCodes.USAGE, listing.statusCode, listing.output)
        val shown = values(listing.stdout)
        assertEquals(packages.size, shown.size, listing.stdout)
        val chosen = shown.map { value ->
            val result = runIn(from, base, listOf("symbol", value, "--format", "json", "--quiet"))
            assertEquals(0, result.statusCode, "$value: ${result.output}")
            assertFalse(result.stdout.contains("\"candidates\""), "$value: ${result.stdout}")
            val asked = parseJson(result.stdout).getValue("query").jsonObject.getValue("text").jsonPrimitive.content
            val named = packages.filter { asked.contains("$it/Twin#") }
            assertEquals(1, named.size, "$value: $asked")
            named.single()
        }
        assertEquals(packages.sorted(), chosen.sorted(), listing.stdout)
    }

    @Test
    fun `asked from the workspace root every printed value chooses one declaration`() = inNestedWorkspace { nested ->
        val packages = nested.twins()
        nested.assertEveryValueChoosesOne(nested.root, packages)
    }

    @Test
    fun `asked from a module folder a declaration of another module is chosen by the value printed`() =
        inNestedWorkspace { nested ->
            val packages = nested.twins()
            nested.assertEveryValueChoosesOne(nested.root.resolve("app"), packages)
        }

    @Test
    fun `a file of the same relative path below the folder does not take over the value of another`() =
        inNestedWorkspace { nested ->
            val packages = nested.twins()
            val listing = runIn(nested.root.resolve("app"), nested.base, listOf("symbol", "Twin", "--quiet"))
            assertTrue(values(listing.stdout).none { it == "src/main/kotlin/Twin.kt:3" }, listing.stdout)
            assertTrue(values(listing.stdout).contains("../src/main/kotlin/Twin.kt:3"), listing.stdout)
            nested.assertEveryValueChoosesOne(nested.root.resolve("app"), packages)
        }
}

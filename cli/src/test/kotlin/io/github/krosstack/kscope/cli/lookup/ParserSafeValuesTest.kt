package io.github.krosstack.kscope.cli.lookup

import com.github.ajalt.clikt.testing.CliktCommandTestResult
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

/** A printed value goes through the argument parser before the command sees it, so the parser is part of the test. */
internal class ParserSafeValuesTest {
    private fun twins(base: Path, vararg directories: String): Path {
        val root = base.resolve("workspace")
        val modules = directories.joinToString(", ") { "\":" + it.replace("/", ":") + "\"" }
        writeFile(root, "settings.gradle.kts", "include($modules)\n")
        writeFile(root, "build.gradle.kts", "")
        directories.forEach {
            writeFile(root, "$it/build.gradle.kts", "")
            writeFile(root, "$it/src/main/kotlin/Twin.kt", "package ${packageOf(it)}\n\nclass Twin\n")
        }
        return scanned(root)
    }

    private fun packageOf(directory: String): String = directory.filter(Char::isLetter).ifEmpty { "top" }

    private fun values(output: String): List<String> = output.lines().dropWhile { !it.contains("pass this") }
        .drop(1).takeWhile { it.isNotBlank() && it.startsWith("  ") }
        .map { it.trim().split(Regex("[ ]{2,}")).last() }

    private fun listing(from: Path, base: Path): List<String> {
        val result = runIn(from, base, listOf("symbol", "Twin", "--quiet"))
        assertEquals(ExitCodes.USAGE, result.statusCode, result.output)
        return values(result.stdout)
    }

    private fun choose(from: Path, base: Path, value: String): String {
        val result: CliktCommandTestResult = runIn(from, base, listOf("symbol", value, "--format", "json", "--quiet"))
        assertEquals(0, result.statusCode, "$value: ${result.output}")
        assertFalse(result.stdout.contains("\"candidates\""), "$value: ${result.stdout}")
        return parseJson(result.stdout).getValue("query").jsonObject.getValue("text").jsonPrimitive.content
    }

    private fun assertEachValueChoosesItsOwn(from: Path, base: Path, packages: List<String>) {
        val shown = listing(from, base)
        assertEquals(packages.size, shown.size, shown.toString())
        shown.forEach { assertTrue(it.passesParserUnchanged(), "the parser would change $it") }
        val chosen = shown.map { value -> packages.single { choose(from, base, value).contains("$it/Twin#") } }
        assertEquals(packages.sorted(), chosen.sorted(), shown.toString())
    }

    @Test
    fun `a file below a directory that starts with an at sign is chosen by the value printed at the root`() =
        inTemporaryFolder { base ->
            val root = twins(base, "@lib", "app")
            assertEachValueChoosesItsOwn(root, base, listOf("lib", "app"))
        }

    @Test
    fun `from inside a directory that starts with an at sign the path from that directory is printed`() =
        inTemporaryFolder { base ->
            val root = twins(base, "@lib", "app")
            val inside = root.resolve("@lib")
            val shown = listing(inside, base)
            assertTrue(shown.contains("src/main/kotlin/Twin.kt:3"), shown.toString())
            assertEachValueChoosesItsOwn(inside, base, listOf("lib", "app"))
        }

    @Test
    fun `a path that starts with a dash is never printed as an option`() = inTemporaryFolder { base ->
        val root = twins(base, "-odd", "app")
        assertEachValueChoosesItsOwn(root, base, listOf("odd", "app"))
    }

    @Test
    fun `inside a dash folder a path from it that starts with a dash is printed with a dot in front`() =
        inTemporaryFolder { base ->
            val root = twins(base, "-a/-b", "lib")
            val inside = root.resolve("-a")
            val shown = listing(inside, base)
            assertTrue(shown.contains("./-b/src/main/kotlin/Twin.kt:3"), shown.toString())
            assertEachValueChoosesItsOwn(inside, base, listOf("ab", "lib"))
        }
}

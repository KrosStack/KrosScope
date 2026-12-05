package io.github.krosstack.kscope.conventions

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PublishReleaseTest {
    @Test
    fun `publishing a prerelease draft replaces its stable release flag`() {
        val arguments = publish("0.2.0-rc.1", "true")

        assertEquals(
            listOf("release", "edit", "v0.2.0-rc.1", "--notes-file", "notes.md", "--draft=false", "--prerelease=true"),
            arguments,
        )
    }

    @Test
    fun `publishing a stable draft replaces its prerelease flag`() {
        val arguments = publish("0.2.0", "false")

        assertEquals(
            listOf("release", "edit", "v0.2.0", "--notes-file", "notes.md", "--draft=false", "--prerelease=false"),
            arguments,
        )
    }

    private fun publish(version: String, prerelease: String): List<String> {
        val process = ProcessBuilder("bash", "--noprofile", "--norc", "-e", "-s")
            .redirectErrorStream(true).start()
        try {
            process.outputStream.bufferedWriter().use { input ->
                input.write(commandDoubles())
                input.write("\nVERSION='$version'\nTAG='v$version'\nPRERELEASE='$prerelease'\n")
                input.write("GITHUB_STEP_SUMMARY=/dev/null\n")
                input.write(publishBlock())
            }
            assertTrue(process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS), "publication did not finish")
            val output = process.inputStream.bufferedReader().use { it.readText() }
            assertEquals(0, process.exitValue(), output)
            return output.lineSequence().filter { it.isNotEmpty() }.toList()
        } finally {
            process.descendants().forEach { it.destroyForcibly() }
            process.destroyForcibly()
        }
    }

    private fun publishBlock(): String {
        val directory = Path.of("").toAbsolutePath()
        val root = generateSequence(directory) { it.parent }.first {
            Files.isRegularFile(it.resolve(".github/workflows/publish-release.yml"))
        }
        val workflow = Files.readString(root.resolve(".github/workflows/publish-release.yml"))
        return workflow.substringAfter("      - name: Publish the release").substringAfter("        run: |\n")
    }

    private fun commandDoubles(): String = """
        git() {
            case "${'$'}1" in
                fetch) return 0 ;;
                rev-parse) printf '%s\n' checked-commit ;;
                *) return 1 ;;
            esac
        }
        gh() {
            case "${'$'}1 ${'$'}2" in
                'release view'|'release upload') return 0 ;;
                'release edit') printf '%s\n' "${'$'}@" ;;
                *) return 1 ;;
            esac
        }
    """.trimIndent()

    private companion object {
        const val TIMEOUT_SECONDS = 10L
    }
}

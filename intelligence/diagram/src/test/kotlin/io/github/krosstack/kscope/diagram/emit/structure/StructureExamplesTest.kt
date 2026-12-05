package io.github.krosstack.kscope.diagram.emit.structure

import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StructureExamplesTest {
    @Test
    fun `every structural CLI example is a complete golden or an explicitly shortened prefix`() {
        val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
        val document = Files.readString(root.resolve("docs/cli.md"))
            .substringAfter("## `diagram`").substringBefore("\n## ").substringAfter("### Examples")
        val resources = root.resolve("intelligence/diagram/src/test/resources")
        val command = Regex("`kscope diagram (modules|components|symbol)\\b")
        val blocks = Regex("```(mermaid|dot|json|text)\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
        val kinds = mutableSetOf<String>()
        for (block in blocks.findAll(document)) {
            val preceding = document.substring(0, block.range.first)
            val before = preceding.trimEnd().substringAfterLast("\n\n")
            val kind = checkNotNull(command.findAll(preceding).lastOrNull()) { before }.groupValues[1]
            if (kind == "symbol") continue
            kinds += kind
            val extension = when (val language = block.groupValues[1]) {
                "mermaid", "text" -> "mmd"
                else -> language
            }
            val goldens = Files.list(resources).use { paths ->
                paths.filter { it.fileName.toString().startsWith(kind) && it.toString().endsWith(".$extension") }
                    .map { Files.readString(it) }.toList()
            }
            val shown = block.groupValues[2]
            assertTrue(shown.isNotBlank(), before)
            val matches = if ("shortened" in before.lowercase()) {
                goldens.any { it.startsWith(shown.removeSuffix("...\n")) }
            } else {
                shown in goldens
            }
            assertTrue(matches, before)
        }
        assertEquals(setOf("modules", "components"), kinds)
    }
}

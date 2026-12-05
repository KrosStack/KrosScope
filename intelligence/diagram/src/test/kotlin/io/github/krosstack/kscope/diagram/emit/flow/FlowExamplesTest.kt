package io.github.krosstack.kscope.diagram.emit.flow

import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertTrue

internal class FlowExamplesTest {
    @Test
    fun `CLI examples contain the exact golden output in every form`() {
        val root = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isRegularFile(it.resolve("settings.gradle.kts")) }
        val document = Files.readString(root.resolve("docs/cli.md"))
        val examples = Regex("```(?:text|mermaid|dot|json)\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
            .findAll(document).map { it.groupValues[1] }.toSet()
        val names = listOf(
            "flow-function.mmd",
            "flow-function.dot",
            "flow-function.json",
            "sequence-function.mmd",
            "flow-type.mmd",
            "flow-state.mmd",
        )
        names.forEach { name ->
            val golden = requireNotNull(javaClass.getResource("/$name")).readText()
            assertTrue(golden in examples, name)
        }
    }
}

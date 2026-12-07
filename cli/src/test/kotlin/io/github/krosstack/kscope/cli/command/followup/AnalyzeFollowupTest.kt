package io.github.krosstack.kscope.cli.command.followup

import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.writeFile
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.resolveNode
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class AnalyzeFollowupTest {
    @Test
    fun `an exact overload id keeps the selected declaration in both followup commands`() {
        overloaded { root ->
            for (line in listOf(3, 4)) {
                val location = "$SOURCE:$line"
                val id = KrosScope.open(root).use { it.resolveNode(location).candidates.single() }
                assertFollowups(root, id, id, location)
            }
        }
    }

    @Test
    fun `an exact overload location keeps the selected declaration in both followup commands`() {
        overloaded { root ->
            for (line in listOf(3, 4)) {
                val location = "$SOURCE:$line"
                val id = KrosScope.open(root).use { it.resolveNode(location).candidates.single() }
                assertFollowups(root, location, id, location)
            }
        }
    }

    @Test
    fun `overloads on one line retain an exact id when their location is ambiguous`() {
        inWorkspace { root ->
            writeFile(root, SOURCE, "package sample\nclass Owner { fun run() = Unit; fun run(value: Int) = value }\n")
            assertEquals(0, runKscope("scan", "--no-ml", "--workspace", root.toString()).statusCode)
            val ids = KrosScope.open(root).use { it.resolveNode("sample.Owner.run").candidates }
            assertEquals(2, ids.size)
            ids.forEach { id -> assertFollowups(root, id, id, id) }
        }
    }

    private fun overloaded(block: (Path) -> Unit) {
        inWorkspace { root ->
            val source = "package sample\nclass Owner {\n    fun run() = Unit\n    fun run(value: Int) = value\n}\n"
            writeFile(root, SOURCE, source)
            assertEquals(0, runKscope("scan", "--no-ml", "--workspace", root.toString()).statusCode)
            block(root)
        }
    }

    private fun assertFollowups(root: Path, asked: String, id: String, pick: String) {
        val analyzed = runKscope("analyze", asked, "--quiet", "--workspace", root.toString())
        assertEquals(0, analyzed.statusCode, analyzed.output)
        val argument = if (' ' in pick) "'$pick'" else pick
        assertEquals(
            "Next: kscope impact $argument lists everything a change affects, nearest first; " +
                "kscope related $argument shows the closest files.",
            analyzed.stdout.lineSequence().single { it.startsWith("Next:") },
        )
        for (command in listOf("impact", "related")) {
            val chosen = runKscope(command, pick, "--quiet", "--workspace", root.toString(), "--format", "json")
            val exact = runKscope(command, id, "--quiet", "--workspace", root.toString(), "--format", "json")
            assertEquals(0, chosen.statusCode, chosen.output)
            assertEquals(0, exact.statusCode, exact.output)
            assertEquals(exact.stdout, chosen.stdout)
        }
    }

    private companion object {
        const val SOURCE = "lib/src/main/kotlin/Owner.kt"
    }
}

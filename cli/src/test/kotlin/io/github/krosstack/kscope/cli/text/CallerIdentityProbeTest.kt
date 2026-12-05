package io.github.krosstack.kscope.cli.text

import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.resolveNode
import java.nio.file.Path
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals

class CallerIdentityProbeTest {
    @Test
    fun `same module callers in different repositories keep distinct labels`() {
        assertCallers(
            listOf(caller("first//:app", "main"), caller("second//:app", "main")),
            listOf("example.Main.run() (first//:app@main)", "example.Main.run() (second//:app@main)"),
        )
    }

    @Test
    fun `same module callers in different source sets keep distinct labels`() {
        assertCallers(
            listOf(caller("repo//:app", "main"), caller("repo//:app", "test")),
            listOf("example.Main.run() (repo//:app@main)", "example.Main.run() (repo//:app@test)"),
        )
    }

    private fun assertCallers(callers: List<String>, names: List<String>) {
        inWorkspace { root ->
            val scanned = runKscope("scan", "--no-ml", "--workspace", root.toString())
            assertEquals(0, scanned.statusCode, scanned.output)
            val target = KrosScope.open(root).use { it.resolveNode("Lib").candidates.single() }
            recordCallers(root, callers, target)

            val analyzed = runKscope("analyze", target, "--quiet", "--workspace", root.toString())

            assertEquals(0, analyzed.statusCode, analyzed.output)
            val rows = analyzed.stdout.lineSequence().map(String::trim)
                .filter { it.startsWith("calls ") }.map { it.substringAfter("calls").trim() }.toList()
            assertEquals(names, rows)
            assertEquals(2, rows.distinct().size)
        }
    }

    private fun recordCallers(root: Path, callers: List<String>, target: String) {
        val sql = "INSERT INTO relationship " +
            "(unit, from_kind, from_key, kind, res_state, res_target_kind, res_target_key, " +
            "evidence_class, attributes) " +
            "SELECT unit, 'symbol', ?, 'calls', 'exact', 'symbol', ?, 'compiler', '{}' FROM symbol WHERE id = ?"
        DriverManager.getConnection("jdbc:sqlite:${root.resolve(".kscope/index.db")}").use { connection ->
            connection.prepareStatement(sql).use { statement ->
                for (caller in callers) {
                    statement.setString(1, caller)
                    statement.setString(2, target)
                    statement.setString(3, target)
                    assertEquals(1, statement.executeUpdate())
                }
            }
        }
    }

    private fun caller(module: String, sourceSet: String): String {
        val descriptor = SymbolDescriptor().namespace("example").type("Main").method("run", "")
        return SymbolIdentity.workspace(ModuleId(module), sourceSet, descriptor).toSymbolId().value
    }
}

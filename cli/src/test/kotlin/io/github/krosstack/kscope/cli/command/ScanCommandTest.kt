package io.github.krosstack.kscope.cli.command

import com.github.ajalt.clikt.testing.test
import io.github.krosstack.kscope.cli.KscopeCommand
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.isolatedExecution
import io.github.krosstack.kscope.cli.parseJson
import io.github.krosstack.kscope.cli.parseWithExitCodes
import io.github.krosstack.kscope.cli.resolve
import io.github.krosstack.kscope.cli.runKscope
import io.github.krosstack.kscope.cli.writeFile
import io.github.krosstack.kscope.service.DiagnosticSummary
import io.github.krosstack.kscope.service.FailedUnitEntry
import io.github.krosstack.kscope.service.ScanResult
import io.github.krosstack.kscope.service.VerificationResult
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScanCommandTest {
    private val complete = ScanResult(0, 0, 0, 0, DiagnosticSummary(0, 0, 0, emptyList()), null, emptyMap(), "")
    private val failed = complete.copy(failedUnits = listOf(FailedUnitEntry("kotlin", "source-set", ":app@main")))

    @Test
    fun `scan reports what it indexed and exits with zero`() = inWorkspace { root ->
        val result = runKscope("scan", "--workspace", root.toString())
        assertEquals(0, result.statusCode)
        val produced = checkNotNull(Regex("""  Work units {2}(\d+) redone""").find(result.stdout)).groupValues[1]
        assertTrue(result.stdout.startsWith("Indexed 4 files in "), result.stdout)
        assertTrue(result.stdout.contains("  Work units  $produced redone, 0 reused, 0 removed\n"), result.stdout)
        assertTrue(result.stdout.contains("  Problems    0 errors, 0 warnings, 3 notes\n"), result.stdout)
        val second = runKscope("scan", "--workspace", root.toString())
        assertTrue(second.stdout.startsWith("The index is up to date: 4 files, nothing changed"), second.stdout)
        assertTrue(second.stdout.contains("  Work units  0 redone, $produced reused, 0 removed"), second.stdout)
    }

    @Test
    fun `scan can print its result as json`() = inWorkspace { root ->
        val result = runKscope("scan", "--workspace", root.toString(), "--format", "json")
        assertEquals(0, result.statusCode)
        val scan = parseJson(result.stdout)
        assertEquals(4, scan.getValue("artifacts").jsonPrimitive.int)
        assertTrue(scan.getValue("unitsProduced").jsonPrimitive.int > 0)
    }

    @Test
    fun `the common options are accepted before the command name as well`() = inWorkspace { root ->
        val result = runKscope("--workspace", root.toString(), "--format", "json", "scan")
        assertEquals(0, result.statusCode)
        assertEquals(4, parseJson(result.stdout).getValue("artifacts").jsonPrimitive.int)
    }

    @Test
    fun `scan with verify and rebuild passes on a consistent index`() = inWorkspace { root ->
        val result = runKscope("scan", "--workspace", root.toString(), "--rebuild", "--verify")
        assertEquals(0, result.statusCode)
        assertTrue(result.stdout.contains("The incremental index matches a clean rebuild."), result.stdout)
    }

    @Test
    fun `a verification mismatch exits with code three`() = inWorkspace { root ->
        runKscope("scan", "--workspace", root.toString())
        DriverManager.getConnection("jdbc:sqlite:${root.resolve(".kscope/index.db")}").use { connection ->
            connection.createStatement().use { it.execute("DELETE FROM artifact WHERE path = 'README.md'") }
        }
        val result = runKscope("scan", "--workspace", root.toString(), "--verify")
        assertEquals(3, result.statusCode)
        assertTrue(result.stdout.startsWith("Verification failed:"), result.stdout)
        assertTrue(result.stdout.contains("differs from a clean rebuild in 1 work unit"), result.stdout)
        assertTrue(result.stdout.contains("kscope.discovery"), result.stdout)
    }

    @Test
    fun `an unreadable index is reported as a failure`() = inWorkspace { root ->
        writeFile(root, ".kscope/index.db", "this is not a database")
        val result = runKscope("scan", "--workspace", root.toString())
        assertEquals(1, result.statusCode)
        assertTrue(result.stderr.startsWith("error: "))
        assertTrue(result.stderr.contains("kscope scan --rebuild"), result.stderr)
    }

    @Test
    fun `failed scan and update exit four and name the incomplete index`() {
        for (name in listOf("scan", "update")) {
            val result = runFakeScan(failed, name)
            assertEquals(4, result.statusCode)
            assertTrue(result.stdout.contains("1 unit failed; index incomplete; next scan retries them"), result.stdout)
            assertTrue(result.stdout.contains("kotlin source-set :app@main"), result.stdout)
            assertEquals("", result.stderr)
        }
    }

    @Test
    fun `failed units take precedence over a verification mismatch`() {
        val result = runFakeScan(failed.copy(verification = VerificationResult(false, 1, emptyList())))
        assertEquals(4, result.statusCode)
        assertTrue(result.stdout.contains("Verification failed:"), result.stdout)
        assertTrue(result.stdout.contains("index incomplete"), result.stdout)
    }

    @Test
    fun `a complete scan exits zero without a failure summary`() {
        val result = runFakeScan(complete)
        assertEquals(0, result.statusCode)
        assertFalse(result.stdout.contains("index incomplete"))
        assertFalse(result.stdout.contains("Failed"))
    }

    @Test
    fun `json includes all failed units and complete scans include an empty list`() {
        val units = (1..12).map { FailedUnitEntry("kotlin", "source-set", ":app@unit$it") }
        val incomplete = runFakeScan(failed.copy(failedUnits = units), "scan", "--format", "json")
        assertEquals(4, incomplete.statusCode)
        assertEquals(12, parseJson(incomplete.stdout).getValue("failedUnits").jsonArray.size)
        val result = runFakeScan(complete, "scan", "--format", "json")
        assertEquals(0, result.statusCode)
        assertEquals(0, parseJson(result.stdout).getValue("failedUnits").jsonArray.size)
    }

    private fun runFakeScan(result: ScanResult, name: String = "scan", vararg flags: String) = inWorkspace { root ->
        val runner = ScanRunner { _, _, _, _ -> result }
        val command = KscopeCommand(execution = isolatedExecution(root, runner))
        command.test(listOf(name, "--no-ml", "--progress", "never") + flags) { command.parseWithExitCodes(it) }
    }
}

package io.github.krosstack.kscope.cli.serve.record

import io.github.krosstack.kscope.cli.command.ScanRunner
import io.github.krosstack.kscope.cli.inWorkspace
import io.github.krosstack.kscope.cli.serve.ServeServices
import io.github.krosstack.kscope.service.DiagnosticSummary
import io.github.krosstack.kscope.service.FailedUnitEntry
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.ScanResult
import io.github.krosstack.kscope.service.VerificationResult
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.use as useResource

class ServeScanRecordTest {
    private val complete = ScanResult(0, 0, 0, 0, DiagnosticSummary(0, 0, 0, emptyList()), null, emptyMap(), "")

    @Test
    fun `failed units remain a failure in the last scan record`() {
        assertRecorded(
            complete.copy(failedUnits = listOf(FailedUnitEntry("kotlin", "source-set", ":app@main"))),
            "The scan left failed units in the index.",
        )
    }

    @Test
    fun `verification differences remain a failure in the last scan record`() {
        assertRecorded(
            complete.copy(verification = VerificationResult(false, 1, emptyList())),
            "Scan verification found differences.",
        )
    }

    @Test
    fun `failed units and verification differences both remain in the last scan record`() {
        assertRecorded(
            complete.copy(
                failedUnits = listOf(FailedUnitEntry("kotlin", "source-set", ":app@main")),
                verification = VerificationResult(false, 1, emptyList()),
            ),
            "The scan left failed units in the index. Scan verification found differences.",
        )
    }

    @Test
    fun `a successful scan clears the preceding failure`() {
        inWorkspace { root ->
            var result = complete.copy(verification = VerificationResult(false, 1, emptyList()))
            val runner = ScanRunner { _, _, _, _ -> result }
            ServeServices(root, runner).useResource { services ->
                services.scan(OpenOptions(), rebuild = false, verify = true)
                assertEquals("Scan verification found differences.", services.lastScan?.failure)

                result = complete
                services.scan(OpenOptions(), rebuild = false, verify = true)

                assertEquals(null, services.lastScan?.failure)
            }
        }
    }

    @Test
    fun `a thrown scan failure remains recorded and is rethrown`() {
        inWorkspace { root ->
            val runner = ScanRunner { _, _, _, _ -> throw IOException("scan failed") }
            ServeServices(root, runner).useResource { services ->
                assertFailsWith<IOException> { services.scan(OpenOptions(), rebuild = false, verify = false) }
                assertEquals("scan failed", services.lastScan?.failure)
            }
        }
    }

    private fun assertRecorded(result: ScanResult, failure: String) {
        inWorkspace { root ->
            val runner = ScanRunner { _, _, _, _ -> result }
            ServeServices(root, runner).useResource { services ->
                assertEquals(result, services.scan(OpenOptions(), rebuild = false, verify = true))
                assertEquals(failure, services.lastScan?.failure)
            }
        }
    }
}

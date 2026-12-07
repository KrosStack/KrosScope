package io.github.krosstack.kscope.cli.status

import io.github.krosstack.kscope.service.ScanLevel
import io.github.krosstack.kscope.service.freshness.FreshnessCounts
import io.github.krosstack.kscope.service.freshness.FreshnessState
import io.github.krosstack.kscope.service.status.IndexStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SemanticFailureStatusTest {
    @Test
    fun `text and structured status include the saved startup cause and recovery action`() {
        val reason = "msvcp140.dll 14.39 requires 14.40. Startup failed; run a scan with ML on or restart."
        val freshness = StatusLineFixtures.freshness(
            FreshnessState.NOT_BEHIND,
            FreshnessCounts(0, 1, 0),
            FreshnessCounts(0, 1, 0),
        )
        val index = IndexStatus.Present(ScanLevel.RESOLVED, freshness.scannedAt, 0, freshness, 1, 0, reason)
        val report = StatusReport("/workspace", "/workspace/.kscope", index, StatusLineFixtures.noServer)
        assertEquals(reason, report.result().semanticNotice)
        assertTrue(StatusLine.of(report).contains(reason))
    }
}

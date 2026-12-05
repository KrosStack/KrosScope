package io.github.krosstack.kscope.benchmark.realrepos.report

import io.github.krosstack.kscope.service.FailedUnitEntry
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncompleteIndexReportTest {
    @Test
    fun `failed units invalidate complete measurements even without diagnostic errors`() {
        val records = RealReportFixture.measurements()
        val first = records.first()
        val failed = checkNotNull(first.scan).copy(
            failedUnits = listOf(FailedUnitEntry("kotlin", "source-set", ":app@main")),
        )
        val variants = listOf(first.copy(scan = failed), first.copy(update = failed), first.copy(verification = failed))
        for (record in variants) {
            val report = RealRepositoryReports.aggregate(RealReportFixture.manifest, listOf(record) + records.drop(1))
            assertFalse(report.valid)
            assertFalse(report.tier1Passed)
            assertTrue(RealReportIssue.INDEX_INCOMPLETE in RealReportValidation.issues(record))
        }
    }
}

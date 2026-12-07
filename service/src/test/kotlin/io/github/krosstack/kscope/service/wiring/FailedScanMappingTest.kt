package io.github.krosstack.kscope.service.wiring

import io.github.krosstack.kscope.engine.FailedUnit
import io.github.krosstack.kscope.engine.UpdateReport
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.service.FailedUnitEntry
import io.github.krosstack.kscope.service.ScanLevel
import io.github.krosstack.kscope.service.ScanResult
import io.github.krosstack.kscope.service.ServiceJson
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class FailedScanMappingTest {
    @Test
    fun `failed unit identities survive service mapping and json serialization`() {
        val report = UpdateReport(
            unitsProduced = 0,
            unitsSkipped = 0,
            unitsRemoved = 0,
            artifacts = 0,
            diagnostics = emptyList(),
            verify = null,
            stageMillis = emptyMap(),
            failedUnits = listOf(
                FailedUnit(
                    ProducerRef("kotlin", "1"),
                    OwnershipUnit(OwnershipKind.SOURCE_SET, ":app@main"),
                    listOf(ReasonCode("kotlin.read-failed")),
                ),
            ),
        )
        val result = report.toScanResult(".kscope", ScanLevel.RESOLVED)
        assertEquals(
            listOf(FailedUnitEntry("kotlin", "source-set", ":app@main", listOf("kotlin.read-failed"))),
            result.failedUnits,
        )
        val json = Json { ignoreUnknownKeys = true }
        assertEquals(result, json.decodeFromString(ScanResult.serializer(), ServiceJson.encode(result)))
    }
}

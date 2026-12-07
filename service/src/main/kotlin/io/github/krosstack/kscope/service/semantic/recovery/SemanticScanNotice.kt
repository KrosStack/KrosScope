package io.github.krosstack.kscope.service.semantic.recovery

import io.github.krosstack.kscope.retrieval.SemanticState
import io.github.krosstack.kscope.service.DiagnosticEntry
import io.github.krosstack.kscope.service.ScanResult
import io.github.krosstack.kscope.service.Severity
import io.github.krosstack.kscope.service.semantic.SemanticRuntime

internal fun ScanResult.withSemanticNotice(runtime: SemanticRuntime): ScanResult {
    val message = runtime.notice?.takeIf { runtime.status.state == SemanticState.WORKER_UNAVAILABLE } ?: return this
    val entry = DiagnosticEntry(Severity.WARNING, "semantic.worker.failed", message)
    return copy(
        diagnostics = diagnostics.copy(
            warnings = diagnostics.warnings + 1,
            entries = diagnostics.entries + entry,
        ),
    )
}

package io.github.krosstack.kscope.cli.serve

import io.github.krosstack.kscope.service.ScanResult
import java.time.Instant
import java.util.concurrent.TimeUnit

internal data class ScanRecord(val finishedAt: Instant, val durationMillis: Long, val failure: String?) {
    companion object {
        fun since(startNanos: Long, outcome: Result<ScanResult>): ScanRecord = ScanRecord(
            Instant.now(),
            TimeUnit.NANOSECONDS.toMillis((System.nanoTime() - startNanos).coerceAtLeast(0)),
            outcome.fold(::failure) { it.message?.takeIf(String::isNotBlank) ?: it.javaClass.simpleName },
        )

        private fun failure(result: ScanResult): String? = listOfNotNull(
            "The scan left failed units in the index.".takeIf { result.failedUnits.isNotEmpty() },
            "Scan verification found differences.".takeIf { result.verification?.matches == false },
        ).takeIf { it.isNotEmpty() }?.joinToString(" ")
    }
}

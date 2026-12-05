package io.github.krosstack.kscope.spi.graph

import io.github.krosstack.kscope.model.ReasonCode

public data class StoredUnitErrors(
    public val unit: StoredUnit,
    public val reasons: List<ReasonCode>,
    public val diagnosticsOnly: Boolean,
)

public interface UnitErrors {
    /** Every unit with errors, in canonical order, with distinct sorted codes and whether all facts are diagnostics. */
    public fun unitErrors(): List<StoredUnitErrors>
}

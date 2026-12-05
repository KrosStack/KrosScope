package io.github.krosstack.kscope.spi

import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.SourceSetId
import kotlinx.serialization.Serializable

/** A signature-only stub handed to the semantic analyzer in place of generated code. */
@Serializable
public data class SyntheticSource(
    public val virtualPath: String,
    public val language: String,
    public val text: String,
    public val sourceSet: SourceSetId,
    public val generator: String,
)

public interface SurfaceSynthesizer {
    public val descriptor: ProducerDescriptor

    /** Incomplete owners must also emit an ERROR diagnostic naming the unreadable input. */
    public fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult
}

/**
 * Sources are grouped by their requested owner, including partial sources for [incompleteOwners]. An absent owner
 * has no sources. Incomplete owners are retried; their partial sources and facts never replace last good state.
 */
public data class SynthesisResult(
    public val sourcesByOwner: Map<OwnershipUnit, List<SyntheticSource>> = emptyMap(),
    public val incompleteOwners: Set<OwnershipUnit> = emptySet(),
)

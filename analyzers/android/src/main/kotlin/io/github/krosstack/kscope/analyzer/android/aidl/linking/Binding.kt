package io.github.krosstack.kscope.analyzer.android.aidl.linking

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol

/** One edge of the result: [from] is the contract symbol, [target] the code side and [certainty] the compiler's. */
internal data class Binding(
    val from: Symbol,
    val target: NodeRef,
    val subKind: String,
    val certainty: Certainty,
    val scope: Scope,
    val attributes: Map<String, String> = emptyMap(),
)

/** The relationship that binds a contract to the code side of a [binding]; it is expressed in the `.aidl` file. */
internal fun bindingOf(binding: Binding, evidence: EvidenceClass = EvidenceClass.CONVENTION) = Relationship(
    from = NodeRef.OfSymbol(binding.from.id),
    kind = RelationKind.BINDS,
    subKind = binding.subKind,
    resolution = Resolution.Resolved(binding.target, binding.certainty),
    evidenceClass = evidence,
    site = binding.from.nameLocation,
    scope = binding.scope,
    attributes = binding.attributes,
)

internal fun Relationship.certainty(): Certainty =
    (resolution as? Resolution.Resolved)?.certainty ?: Certainty.HEURISTIC

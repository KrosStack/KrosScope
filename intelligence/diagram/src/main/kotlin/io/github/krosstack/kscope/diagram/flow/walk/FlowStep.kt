package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Symbol

internal data class FlowStep(val target: Symbol, val how: FlowStepKind, val position: StepPosition)

internal fun Relationship.stepKind(): FlowStepKind? = when (kind) {
    RelationKind.CALLS -> FlowStepKind.CALLS
    RelationKind.REFERENCES -> FlowStepKind.PASSES.takeIf { subKind == "callable-reference" }
    RelationKind.BINDS -> bindingKind()
    RelationKind.GENERATES -> FlowStepKind.GENERATES
    else -> null
}

private fun Relationship.bindingKind(): FlowStepKind? = when (subKind) {
    null -> FlowStepKind.NATIVE.takeIf {
        val identity = ((from as? NodeRef.OfSymbol)?.id?.identity() as? ParsedSymbolId.Valid)?.identity
        identity?.descriptor?.segments?.firstOrNull() == DescriptorSegment.Namespace("jni")
    }

    "openapi-route" -> FlowStepKind.SERVES

    "native-library" -> FlowStepKind.LOADS

    "query-table" -> FlowStepKind.QUERIES

    "implementer", "override", "parcelable-class" -> FlowStepKind.IMPLEMENTED

    "entity",
    "dao",
    "schema-entity",
    "schema-field",
    "exported-schema",
    "target-activity",
    "client",
    "variant-alternative",
    "qualified-name-match",
    "coordinate-match",
    -> null

    else -> null
}

internal val relationshipOrder: Comparator<Relationship> = compareBy(
    { it.site?.range?.startLine ?: Int.MAX_VALUE },
    { it.site?.range?.startColumn ?: Int.MAX_VALUE },
    { it.site?.range?.endLine ?: Int.MAX_VALUE },
    { it.site?.range?.endColumn ?: Int.MAX_VALUE },
    { it.site?.artifact?.path?.value.orEmpty() },
    { it.resolution.toString() },
    { it.subKind.orEmpty() },
)

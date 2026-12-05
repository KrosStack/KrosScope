package io.github.krosstack.kscope.benchmark.schema

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowState
import kotlinx.serialization.ExperimentalSerializationApi

@OptIn(ExperimentalSerializationApi::class)
internal object FlowDescriptions {
    private val byType = mapOf(
        Flow.serializer().descriptor.serialName to mapOf(
            "kind" to "Declaration flow or aggregated flow at the level of types.",
            "root" to "Key of the selected box, always retained in the picture.",
            "bands" to "Module bands in display order, optionally qualified by repository.",
            "boxes" to "Declaration or type boxes, with their band and computed row.",
            "arrows" to "Relationships between the main boxes, without reciprocal duplicates.",
            "order" to "Depth-first call-site steps, including repeats and names that leave the project.",
            "counts" to "What was drawn, counted but not drawn, or left unread.",
            "state" to "State boxes and arrows when requested for a declaration; may be empty.",
        ),
        FlowBand.serializer().descriptor.serialName to mapOf(
            "key" to "Stable identity of the module band.",
            "label" to "Module label, displayed without shortening.",
            "repository" to "Repository label when needed to distinguish the band; absent otherwise.",
        ),
        FlowBox.serializer().descriptor.serialName to mapOf(
            "key" to "Identity used by arrows, ordered steps and the selected root.",
            "symbol" to "Indexed symbol id when the box represents an indexed declaration.",
            "name" to "Declaration or type name, without its home or overload suffix.",
            "home" to "Declaring type, source file or generator label; absent for boxes without a separate home.",
            "homeKey" to "Stable home identity: declaring type id, repository and file path, or generator name.",
            "homeKind" to "Home category, serialized by enum name: TYPE, FILE or GENERATOR; absent without a home.",
            "suffix" to "Parameter suffix that distinguishes overloaded declarations in this picture.",
            "role" to "Role established from stored facts, determining the box shape.",
            "proof" to "Stored fact or kind that establishes the role; naming alone is not proof.",
            "band" to "Zero-based index into bands.",
            "row" to "Computed display row within the layout.",
            "depth" to "Distance below the selection, or -1 for an entry-only starter.",
            "isStarter" to "True for a drawn production entry into the selected declaration.",
            "isSelected" to "True for the selected box, drawn with a heavier border.",
            "isPassedOn" to "True when the declaration is only passed on, so its body was not walked.",
            "outside" to "Names written at call sites whose targets leave the indexed project.",
            "moreCalls" to "Read outgoing steps not drawn because the picture or depth was limited.",
            "testDoubles" to "Implementations in test-support modules counted here but not walked.",
        ),
        FlowArrow.serializer().descriptor.serialName to mapOf(
            "from" to "Key of the source box.",
            "to" to "Key of the target box.",
            "how" to "Relationship kind; presentation words are shared by chart and sequence.",
        ),
        FlowOrderStep.serializer().descriptor.serialName to mapOf(
            "from" to "Key of the calling box, or the box whose call leaves the project.",
            "to" to "Key of the target box; absent for a step leaving the project.",
            "how" to "Relationship kind; absent for a step leaving the project.",
            "depth" to "Depth-first walk depth of the step, with starter entries at zero.",
            "isRepeat" to "True when the target was already visited; the step does not expand it again.",
            "outside" to "Names that leave the project at this position; empty for an internal step.",
        ),
        FlowCounts.serializer().descriptor.serialName to mapOf(
            "boxes" to "Number of main boxes drawn, including the selection and drawn starters.",
            "testStarters" to "Tests that start the selected declaration, counted but not drawn.",
            "moreStarters" to "Production starters found but not drawn within the starter or box cap.",
            "stateProperties" to "State properties found for the returning-state search.",
            "stateNotDrawn" to "Found state properties not drawn within the returning-state limits.",
            "stateNotSearched" to "State properties whose return paths were not searched within the limits.",
            "membersWalked" to "Selected type's member functions walked before aggregation.",
            "members" to "Member functions available to the type walk, excluding constructors.",
            "isCutByReadLimit" to "True when the counted reader exhausted its limit; unread work has no exact count.",
        ),
        FlowState.serializer().descriptor.serialName to mapOf(
            "boxes" to "Additional returning-state boxes, displayed with the state class.",
            "arrows" to "Additional return-path and property-read arrows, including links to main boxes.",
        ),
    )

    fun of(serialName: String, field: String): String? = byType[serialName.removeSuffix("?")]?.get(field)
}

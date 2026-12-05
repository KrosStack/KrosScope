package io.github.krosstack.kscope.benchmark.schema

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramNode
import io.github.krosstack.kscope.diagram.Omission
import kotlinx.serialization.ExperimentalSerializationApi

@OptIn(ExperimentalSerializationApi::class)
internal object FieldDescriptions {
    private val byType = mapOf(
        Diagram.serializer().descriptor.serialName to mapOf(
            "title" to "A plain sentence naming the scope, box count and drawn line count of the picture.",
            "legend" to "Key sentences for only the marks present in the picture, without comment markers. " +
                "Module and component keys have no fixed length or order positions for consumers.",
        ),
        DiagramEdge.serializer().descriptor.serialName to mapOf(
            "label" to "For modules and components, the stored relation kind and optional sub-kind only, " +
                "such as depends_on:maven-coordinates; evidence counts and cycle marks are separate fields.",
            "isTest" to "True when only tests declare this module dependency; absent means false.",
            "isShortcut" to "True when another production path in this picture gives the module dependency; " +
                "absent means false.",
            "isCycle" to "True when both ends of this production dependency belong to one dependency cycle; " +
                "absent means false.",
            "words" to "Words drawn on a component connection, read from its source to its target; absent otherwise.",
        ),
        DiagramNode.serializer().descriptor.serialName to mapOf(
            "label" to "The full module path, repository name or group name; the root project reads root project. " +
                "Equal module labels gain build and repository qualifiers.",
            "modules" to "The number of modules represented by a group box; absent for other boxes.",
            "kind" to "For modules and components: module, repository or group. A group box represents modules.",
        ),
        Omission.serializer().descriptor.serialName to mapOf(
            "shortcuts" to "Production module pairs covered by another path and left out; --all draws them.",
            "testOnly" to
                "Resolved module pairs declared only by tests and hidden when tests are excluded; --tests draws " +
                "them.",
            "unresolved" to
                "Unresolved or not analysed relationships with a mapped source, hidden by options or drawing " +
                "budgets; --unresolved includes them within the line and character limits.",
            "insideGroups" to
                "Distinct module pairs hidden inside collapsed group boxes; test-only pairs count only with " +
                "--tests. Name a group to open it.",
            "intoGroup" to "Distinct module pairs entering the named group from outside it, left out of its picture; " +
                "test-only pairs count only with --tests.",
            "outOfGroup" to
                "Distinct module pairs leaving the named group for outside modules, left out of its picture; " +
                "test-only pairs count only with --tests.",
            "linkLimit" to "The line limit responsible for the last budget cut; absent after a character cut " +
                "or when no limit cut lines.",
            "characterLimit" to "The Mermaid character limit responsible for the last budget cut; absent after " +
                "a line cut or when no limit cut lines.",
            "withoutNode" to
                "Links whose source cannot map to an indexed module or repository, or whose resolved target " +
                "cannot map to one; indexed nodes excluded by depth or drawing limits do not count. Unresolved " +
                "and not analysed targets map to reason nodes instead.",
            "withinNode" to
                "Links whose ends map to the same indexed module or repository: a node has no edge to itself.",
        ),
    )

    fun of(serialName: String, field: String): String? =
        byType[serialName]?.get(field) ?: FlowDescriptions.of(serialName, field)
}

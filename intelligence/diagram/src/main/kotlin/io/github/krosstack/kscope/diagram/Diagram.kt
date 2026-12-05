package io.github.krosstack.kscope.diagram

import kotlinx.serialization.Serializable

/** The requested picture, including its key and counts of what it leaves out. */
@Serializable
public data class Diagram(
    public val kind: DiagramKind,
    public val title: String,
    public val nodes: List<DiagramNode>,
    public val groups: List<DiagramGroup>,
    public val edges: List<DiagramEdge>,
    public val reasons: List<ReasonNode>,
    public val omitted: Omission,
    public val legend: List<String>,
)

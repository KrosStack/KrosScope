package io.github.krosstack.kscope.diagram

/** The outcome of a module or component picture request. */
public sealed interface DiagramResult {
    /**
     * A picture that fits the requested limits.
     * @property diagram The structural picture with keys and omission counts.
     */
    public data class Built(public val diagram: Diagram) : DiagramResult

    /**
     * [minimumCharacters] is the smallest character limit that builds a picture
     * when only that limit changes. Every smaller limit is refused with the same minimum.
     * @property minimumCharacters Required size of the complete Mermaid output, including its closing newline.
     */
    public data class BudgetTooSmall(public val minimumCharacters: Int) : DiagramResult

    /**
     * No module, repository or group matches the requested node.
     * @property node Unmatched request value, or null when none was named.
     */
    public data class NotFound(public val node: String?) : DiagramResult
}

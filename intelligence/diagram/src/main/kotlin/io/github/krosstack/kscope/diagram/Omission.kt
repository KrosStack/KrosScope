package io.github.krosstack.kscope.diagram

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Counts structural boxes and links left out of a module or component picture.
 * Endpoint counts use relationships touching the reached scope, or all relationships when no node is named.
 * [withoutNode] counts failed endpoint mappings, not indexed boxes excluded by depth or drawing limits.
 * [withinNode] counts links whose ends map to the same indexed module or repository.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Omission(
    /** Boxes dropped with budgeted lines, counting modules inside group boxes individually. */
    public val nodes: Int,
    /** Lines dropped by a budget, counted by their weakest state. */
    public val linksByState: Map<DrawnState, Int>,
    /**
     * Links whose source cannot map to an indexed module or repository, or whose resolved target cannot map to one.
     * Unresolved and not analysed targets map to reason nodes instead.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val withoutNode: Int = 0,
    /** Links whose ends map to the same indexed module or repository. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val withinNode: Int = 0,
    /** Production pairs covered by another path and left out of the picture. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val shortcuts: Int = 0,
    /** Resolved module pairs declared only by tests and hidden when tests are excluded. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val testOnly: Int = 0,
    /** Unresolved or not analysed relationships with a mapped source, hidden by options or drawing budgets. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val unresolved: Int = 0,
    /** Distinct module pairs hidden inside collapsed group boxes, including test-only pairs only when requested. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val insideGroups: Int = 0,
    /** Distinct module pairs entering the named group, including test-only pairs only when requested. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val intoGroup: Int = 0,
    /** Distinct module pairs leaving the named group, including test-only pairs only when requested. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val outOfGroup: Int = 0,
    /** The line limit responsible for the last budget cut; absent after a character cut or when no lines were cut. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val linkLimit: Int? = null,
    /** The Mermaid character limit for the last budget cut; absent after a line cut or when no lines were cut. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val characterLimit: Int? = null,
)

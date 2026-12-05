package io.github.krosstack.kscope.diagram

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * A structural connection with separate evidence counts and drawing flags.
 *
 * @property from Local identity of the source node.
 * @property to Local identity of the target node or reason box.
 * @property label Stored relation kind and optional sub-kind.
 * @property weakest Least certain state among the merged relationships.
 * @property byState Number of relationships in each drawn state.
 * @property byEvidence Number of relationships from each evidence class.
 * @property isTest Whether only tests declare this dependency.
 * @property isShortcut Whether another production path gives this dependency.
 * @property isCycle Whether both ends belong to one production dependency cycle.
 * @property words Text read from source to target for a component connection, otherwise null.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class DiagramEdge(
    public val from: String,
    public val to: String,
    public val label: String,
    public val weakest: DrawnState,
    public val byState: Map<DrawnState, Int>,
    public val byEvidence: Map<String, Int>,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isTest: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isShortcut: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isCycle: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val words: String? = null,
)

package io.github.krosstack.kscope.diagram

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * A module, repository or collapsed group in a structural picture.
 *
 * @property id Local drawing identity used by edges and groups.
 * @property label Full display name, qualified when another node has the same name.
 * @property kind One of module, repository or group.
 * @property group Local group identity, or null when the node is ungrouped.
 * @property selected Whether the request named this node.
 * @property modules Number of modules represented by a collapsed group; zero for other nodes.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class DiagramNode(
    public val id: String,
    public val label: String,
    public val kind: String,
    public val group: String?,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val selected: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val modules: Int = 0,
)

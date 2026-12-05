package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlinx.serialization.Serializable

/** One direction of use with production groups, test groups and the counted tests switch. */
@Serializable
public data class UsesSide(
    public val heading: String,
    public val groups: List<UsesGroup>,
    public val tests: List<UsesGroup>,
    public val outside: UsesOutside? = null,
    public val testsChip: ExplorerChip? = null,
    public val empty: String? = null,
)

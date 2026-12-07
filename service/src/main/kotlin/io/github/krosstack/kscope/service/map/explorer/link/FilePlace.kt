package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal data class FilePlace(
    val branch: ExplorerBranch,
    val group: String,
    val module: String?,
    val repository: String?,
)

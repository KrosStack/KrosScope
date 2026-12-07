package io.github.krosstack.kscope.service.map.explorer.uses

internal data class UsesEntry(
    val row: UsesRow,
    val weight: Int,
    val isTest: Boolean,
    val module: String? = null,
    val repository: String? = null,
    val group: String = "",
    val isOutside: Boolean = false,
)

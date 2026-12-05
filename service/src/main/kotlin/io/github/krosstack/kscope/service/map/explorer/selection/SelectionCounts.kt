package io.github.krosstack.kscope.service.map.explorer.selection

internal data class SelectionCounts(
    val files: Long = 0,
    val code: Long = 0,
    val tests: Long = 0,
    val declarations: Long = 0,
    val modules: Long = 0,
    val libraries: Long = 0,
) {
    operator fun plus(other: SelectionCounts): SelectionCounts = SelectionCounts(
        files + other.files,
        code + other.code,
        tests + other.tests,
        declarations + other.declarations,
        modules + other.modules,
        libraries + other.libraries,
    )
}

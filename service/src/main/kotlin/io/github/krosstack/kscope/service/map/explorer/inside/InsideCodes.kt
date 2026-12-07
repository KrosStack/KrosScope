package io.github.krosstack.kscope.service.map.explorer.inside

internal object InsideCodes {
    const val PLAIN = "plain"
    const val TEST = "test"
    const val SHORTCUT = "shortcut"
    const val GREEN = "green"
    const val DASHED = "dashed"
    const val HEAVY = "heavy"
    const val REPOSITORY = "repository"
    const val MODULE = "module"
    const val FILE = "file"
    const val HEAVY_FROM = 20
    val sets = listOf(PLAIN, TEST, SHORTCUT)
    val styles = listOf(PLAIN, GREEN, DASHED, HEAVY)
    val modes = listOf(REPOSITORY, MODULE, FILE)
}

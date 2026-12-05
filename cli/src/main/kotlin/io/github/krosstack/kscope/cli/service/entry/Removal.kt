package io.github.krosstack.kscope.cli.service.entry

internal sealed interface Removal {
    data object Removed : Removal

    data object NotInstalled : Removal

    data class Refused(val message: String) : Removal
}

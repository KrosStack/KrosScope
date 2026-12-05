package io.github.krosstack.kscope.cli.service.entry.result

internal sealed interface Installation {
    data object Installed : Installation

    data class Refused(val message: String) : Installation
}

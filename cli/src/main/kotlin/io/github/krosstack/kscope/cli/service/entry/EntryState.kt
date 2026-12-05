package io.github.krosstack.kscope.cli.service.entry

internal sealed interface EntryState {
    data object NotRegistered : EntryState

    data class Registered(val command: RegisteredCommand?) : EntryState

    data class Disabled(val unit: String) : EntryState

    data class Unreadable(val reason: String) : EntryState
}

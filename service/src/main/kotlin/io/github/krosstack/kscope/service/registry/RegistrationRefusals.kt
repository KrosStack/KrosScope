package io.github.krosstack.kscope.service.registry

import io.github.krosstack.kscope.service.registry.RegistrationOutcome.Reason
import java.nio.file.Path

internal object RegistrationRefusals {
    fun insideWorkspace(checkout: Path, root: Path) =
        refused(Reason.INSIDE_WORKSPACE, "$checkout is already part of the workspace at $root.")

    fun nameTaken(name: String) = refused(Reason.NAME_TAKEN, "$name is already a name in the workspace.")

    fun invalidName(name: String) = refused(
        Reason.INVALID_NAME,
        "$name is not a valid name: use letters, digits, dots, hyphens and underscores, not starting with a dot.",
    )

    fun unreadable() = refused(
        Reason.UNREADABLE_REGISTRY,
        "The list of registered repositories is not valid; fix or delete " +
            "${RepositoryRegistry.FILE_NAME}, then try again.",
    )

    fun refused(reason: Reason, message: String) = RegistrationOutcome.Refused(reason, message)
}

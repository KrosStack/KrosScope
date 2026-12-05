package io.github.krosstack.kscope.service.registry

import java.io.IOException
import java.nio.file.Path

internal class ClonedRegistration(private val target: Path) : AutoCloseable {
    private var cleanupOnClose = true

    fun register(registration: () -> RegistrationOutcome): RegistrationOutcome {
        val outcome = registration()
        cleanupOnClose = false
        return if (outcome is RegistrationOutcome.Refused) removeRefusedClone(outcome) else outcome
    }

    override fun close() {
        if (cleanupOnClose) ClonedTree.delete(target)
    }

    private fun removeRefusedClone(refusal: RegistrationOutcome.Refused): RegistrationOutcome.Refused = try {
        ClonedTree.delete(target)
        refusal
    } catch (failure: IOException) {
        refusal.copy(message = "${refusal.message} ${failure.message} Delete $target before the next attempt.")
    }
}

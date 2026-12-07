package io.github.krosstack.kscope.cli.service.entry

import io.github.krosstack.kscope.cli.service.entry.result.Installation
import io.github.krosstack.kscope.cli.service.home.ServiceDirectory
import io.github.krosstack.kscope.cli.service.launch.ServiceLaunch
import java.nio.file.Path

internal class WindowsRunEntry(
    directory: ServiceDirectory,
    private val runner: CommandRunner,
    private val environment: (String) -> String?,
) : SessionEntry {
    private val file = LaunchFile(directory.launchFile)
    private val registration = RegistrationFile(directory.registrationFile)

    override fun install(launch: ServiceLaunch): Installation {
        val words = file.commandWords(launch)
        val commandLine = RegistryValue.commandLine(words)
        val registry = registry()
        return when {
            registry == null -> Installation.Refused(NO_SYSTEM_ROOT)
            commandLine.length > MAXIMUM_LENGTH -> Installation.Refused(tooLong(commandLine.length, words))
            else -> file.installing(launch) { register(registry, commandLine) }
        }
    }

    override fun uninstall(): Removal {
        val registry = registry() ?: return Removal.Refused(NO_SYSTEM_ROOT)
        val query = query(registry)
        return when (val outcome = runner.run(query)) {
            is CommandOutcome.Finished -> when {
                outcome.succeeded -> unregister(registry)
                outcome.exitCode == 1 && RegistryAbsence(runner).confirmed(registry, KEY) -> removeFiles()
                else -> Removal.Refused(outcome.failureOf(query))
            }

            is CommandOutcome.Unfinished -> Removal.Refused(outcome.failureOf(query))
        }
    }

    private fun removeFiles(): Removal = if (file.exists()) removed() else Removal.NotInstalled

    override fun state(): EntryState {
        val registry = registry() ?: return EntryState.Unreadable(REGISTRY_UNAVAILABLE)
        val query = query(registry)
        return when (val outcome = runner.run(query)) {
            is CommandOutcome.Finished -> when {
                outcome.succeeded -> EntryState.Registered(RegistryValue.registeredCommand(outcome.output))
                outcome.exitCode == 1 && RegistryAbsence(runner).confirmed(registry, KEY) -> EntryState.NotRegistered
                else -> EntryState.Unreadable(outcome.failureOf(query))
            }

            is CommandOutcome.Unfinished -> EntryState.Unreadable(outcome.failureOf(query))
        }
    }

    private fun register(registry: String, commandLine: String): Installation {
        val importCommand = listOf(registry, "import", registration.path.toString())
        val outcome = registration.importing(commandLine) { runner.run(importCommand) }
        return when {
            outcome.succeeded -> Installation.Installed
            else -> Installation.Refused(outcome.failureOf(importCommand))
        }
    }

    private fun unregister(registry: String): Removal {
        val delete = listOf(registry, "delete", KEY, "/v", RegistryValue.NAME, "/f")
        val outcome = runner.run(delete)
        return if (outcome.succeeded) removed() else Removal.Refused(outcome.failureOf(delete))
    }

    private fun removed(): Removal {
        file.delete()
        registration.delete()
        return Removal.Removed
    }

    private fun query(registry: String): List<String> = listOf(registry, "query", KEY, "/v", RegistryValue.NAME)

    private fun registry(): String? =
        environment("SystemRoot")?.takeIf { it.isNotBlank() }?.let { Path.of(it, "System32", "reg.exe").toString() }

    private fun tooLong(length: Int, words: List<String>): String =
        "Windows keeps at most $MAXIMUM_LENGTH characters in a Run entry, and the command for this one has $length. " +
            "The two paths that make it long are ${words[0]} and ${file.path}. Use a shorter directory for the " +
            "service (the variable KSCOPE_SERVICE_HOME) or for Java and run `kscope service install` again. " +
            "Nothing was registered."

    private companion object {
        const val KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
        const val MAXIMUM_LENGTH = 260
        const val REGISTRY_UNAVAILABLE = "The variable SystemRoot is not set, so reg.exe cannot be found."
        const val NO_SYSTEM_ROOT = "$REGISTRY_UNAVAILABLE Nothing was registered."
    }
}

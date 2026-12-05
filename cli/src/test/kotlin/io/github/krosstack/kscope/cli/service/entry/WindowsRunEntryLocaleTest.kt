package io.github.krosstack.kscope.cli.service.entry

import io.github.krosstack.kscope.cli.service.home.ServiceDirectory
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowsRunEntryLocaleTest {
    @Test
    fun `a localized missing registry value is not an uninstall failure`() {
        inTemporaryDirectory { home ->
            val runner = missingRegistryValue()

            val result = windowsEntry(ServiceDirectory(home), runner).uninstall()

            assertEquals(Removal.NotInstalled, result)
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    @Test
    fun `a localized missing registry value permits orphaned arguments to be removed`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            Files.writeString(directory.launchFile, "orphaned arguments")
            val runner = missingRegistryValue()

            val result = windowsEntry(directory, runner).uninstall()

            assertEquals(Removal.Removed, result)
            assertEquals(false, Files.exists(directory.launchFile))
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    @Test
    fun `a missing Run key is established by its readable parent`() {
        inTemporaryDirectory { home ->
            val parent = RUN_KEY.substringBeforeLast('\\')
            val runner = RecordingRunner { command ->
                if (command[2] == parent) {
                    CommandOutcome.Finished(0, "${RUN_KEY_OUTPUT.substringBeforeLast('\\')}\r\n")
                } else {
                    CommandOutcome.Finished(1, "FEHLER: Nicht gefunden.")
                }
            }

            val result = windowsEntry(ServiceDirectory(home), runner).uninstall()

            assertEquals(Removal.NotInstalled, result)
            assertEquals(listOf(regQuery(), regList(), listOf(REG_EXE, "query", parent)), runner.commands)
        }
    }

    @Test
    fun `a readable parent does not establish absence of an unreadable Run key`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            Files.writeString(directory.launchFile, "orphaned arguments")
            val parent = RUN_KEY.substringBeforeLast('\\')
            val runner = RecordingRunner { command ->
                if (command[2] == parent) {
                    val output = "${RUN_KEY_OUTPUT.substringBeforeLast('\\')}\r\n$RUN_KEY_OUTPUT\r\n"
                    CommandOutcome.Finished(0, output)
                } else {
                    CommandOutcome.Finished(1, "FEHLER: Zugriff verweigert.")
                }
            }

            val result = windowsEntry(directory, runner).uninstall()

            assertEquals(true, result is Removal.Refused)
            assertEquals("orphaned arguments", Files.readString(directory.launchFile))
        }
    }

    @Test
    fun `an existing value of another registry type is preserved after a failed query`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            Files.writeString(directory.launchFile, "orphaned arguments")
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(1, "FEHLER: Zugriff verweigert.")
                } else {
                    CommandOutcome.Finished(0, "$RUN_KEY_OUTPUT\r\n    KrosScope    REG_EXPAND_SZ    %JAVA%\r\n")
                }
            }

            val result = windowsEntry(directory, runner).uninstall()

            assertEquals(true, result is Removal.Refused)
            assertEquals("orphaned arguments", Files.readString(directory.launchFile))
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    private fun missingRegistryValue() = RecordingRunner { command ->
        if (command == regQuery()) {
            CommandOutcome.Finished(
                1,
                "FEHLER: Der angegebene Registrierungsschl\u00fcssel bzw. Wert wurde nicht gefunden.",
            )
        } else {
            CommandOutcome.Finished(0, "$RUN_KEY_OUTPUT\r\n")
        }
    }
}

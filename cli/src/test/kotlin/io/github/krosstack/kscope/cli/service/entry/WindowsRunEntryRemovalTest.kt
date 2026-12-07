package io.github.krosstack.kscope.cli.service.entry

import io.github.krosstack.kscope.cli.service.home.ServiceDirectory
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowsRunEntryRemovalTest {
    @Test
    fun `uninstall deletes the value and the argument file`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            val runner = RecordingRunner()
            val entry = windowsEntry(directory, runner)
            entry.install(sampleLaunch())
            runner.commands.clear()

            val result = entry.uninstall()

            assertEquals(Removal.Removed, result)
            assertEquals(listOf(regQuery(), regDelete()), runner.commands)
            assertTrue(Files.notExists(directory.launchFile))
        }
    }

    @Test
    fun `uninstall when nothing is installed only asks the registry`() {
        inTemporaryDirectory { home ->
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(
                        1,
                        "ERROR: The system was unable to find the specified registry key or value.",
                    )
                } else {
                    CommandOutcome.Finished(0, "$RUN_KEY_OUTPUT\r\n")
                }
            }

            val result = windowsEntry(ServiceDirectory(home), runner).uninstall()

            assertEquals(Removal.NotInstalled, result)
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    @Test
    fun `uninstall removes an argument file that was left without a value`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            Files.writeString(directory.launchFile, "leftover")
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(
                        1,
                        "ERROR: The system was unable to find the specified registry key or value.",
                    )
                } else {
                    CommandOutcome.Finished(0, "$RUN_KEY_OUTPUT\r\n")
                }
            }

            val result = windowsEntry(directory, runner).uninstall()

            assertEquals(Removal.Removed, result)
            assertEquals(listOf(regQuery(), regList()), runner.commands)
            assertTrue(Files.notExists(directory.launchFile))
        }
    }

    @Test
    fun `uninstall keeps the argument file when reg delete fails`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            windowsEntry(directory, RecordingRunner()).install(sampleLaunch())
            val runner = failing("delete", outcome = CommandOutcome.Finished(1, "ERROR: Access is denied."))

            val result = windowsEntry(directory, runner).uninstall()

            val refusal = assertIs<Removal.Refused>(result)
            assertTrue(refusal.message.contains("Access is denied."), refusal.message)
            assertTrue(Files.exists(directory.launchFile))
        }
    }

    @Test
    fun `the registered command is read from the output of reg query`() {
        inTemporaryDirectory { home ->
            val java = "C:\\Program Files\\Java\\javaw.exe"
            val runner = RecordingRunner { CommandOutcome.Finished(0, regQueryOutput(java, home)) }

            val state = windowsEntry(ServiceDirectory(home), runner).state()

            val command = assertNotNull(assertIs<EntryState.Registered>(state).command)
            assertEquals(java, command.java)
            assertEquals(home.toString(), command.argumentFile)
            assertEquals(listOf(regQuery()), runner.commands)
        }
    }

    @Test
    fun `a value that is not the command of an install is registered without a command`() {
        inTemporaryDirectory { home ->
            val output = "\r\n$RUN_KEY\r\n    KrosScope    REG_SZ    C:\\other\\tool.exe\r\n"
            val runner = RecordingRunner { CommandOutcome.Finished(0, output) }

            val state = windowsEntry(ServiceDirectory(home), runner).state()

            assertNull(assertIs<EntryState.Registered>(state).command)
        }
    }

    @Test
    fun `uninstall keeps everything when the registry query cannot finish`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            windowsEntry(directory, RecordingRunner()).install(sampleLaunch())
            val runner = failing("query", outcome = CommandOutcome.Unfinished("timed out"))

            val result = windowsEntry(directory, runner).uninstall()

            val refusal = assertIs<Removal.Refused>(result)
            assertTrue(refusal.message.contains("timed out"), refusal.message)
            assertTrue(Files.exists(directory.launchFile))
            assertEquals(listOf(regQuery()), runner.commands)
        }
    }

    @Test
    fun `uninstall refuses a denied query and preserves launch arguments`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            windowsEntry(directory, RecordingRunner()).install(sampleLaunch())
            val arguments = Files.readString(directory.launchFile)
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(1, "Access is denied.")
                } else {
                    CommandOutcome.Finished(0, regQueryOutput("C:\\Java\\javaw.exe", directory.launchFile))
                }
            }

            val result = windowsEntry(directory, runner).uninstall()

            assertIs<Removal.Refused>(result)
            assertEquals(arguments, Files.readString(directory.launchFile))
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    @Test
    fun `an empty query failure does not establish that the entry is absent`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            windowsEntry(directory, RecordingRunner()).install(sampleLaunch())
            val arguments = Files.readString(directory.launchFile)
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(1, "")
                } else {
                    CommandOutcome.Finished(0, "")
                }
            }

            val result = windowsEntry(directory, runner).uninstall()

            assertIs<Removal.Refused>(result)
            assertEquals(arguments, Files.readString(directory.launchFile))
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }
}

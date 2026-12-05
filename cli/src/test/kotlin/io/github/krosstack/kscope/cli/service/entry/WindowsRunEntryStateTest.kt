package io.github.krosstack.kscope.cli.service.entry

import io.github.krosstack.kscope.cli.service.home.ServiceDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowsRunEntryStateTest {
    @Test
    fun `an unreadable registry never claims that session startup is absent`() {
        inTemporaryDirectory { home ->
            val directory = ServiceDirectory(home)
            val cases = listOf(
                CommandOutcome.Finished(1, "Access is denied."),
                CommandOutcome.Unfinished("timed out"),
                CommandOutcome.Unfinished("no file"),
            )
            cases.forEach { outcome ->
                val state = windowsEntry(directory, RecordingRunner { outcome }).state()
                val failure = outcome.failureOf(regQuery())

                assertEquals(
                    "Whether it starts with your session could not be checked: $failure",
                    SessionLine.of(state),
                )
            }
        }
    }

    @Test
    fun `only a readable listing without the value confirms absence`() {
        inTemporaryDirectory { home ->
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(1, "missing value")
                } else {
                    CommandOutcome.Finished(0, "$RUN_KEY_OUTPUT\r\n")
                }
            }

            val state = windowsEntry(ServiceDirectory(home), runner).state()

            assertEquals(EntryState.NotRegistered, state)
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    @Test
    fun `a readable listing that still has the value does not confirm absence`() {
        inTemporaryDirectory { home ->
            val runner = RecordingRunner { command ->
                if (command == regQuery()) {
                    CommandOutcome.Finished(1, "Access is denied.")
                } else {
                    CommandOutcome.Finished(0, regQueryOutput("sample/javaw", home.resolve("launch.args")))
                }
            }

            val state = windowsEntry(ServiceDirectory(home), runner).state()

            assertEquals(
                "Whether it starts with your session could not be checked: " +
                    CommandOutcome.Finished(1, "Access is denied.").failureOf(regQuery()),
                SessionLine.of(state),
            )
            assertEquals(listOf(regQuery(), regList()), runner.commands)
        }
    }

    @Test
    fun `an unavailable registry executable does not confirm absence`() {
        inTemporaryDirectory { home ->
            val runner = RecordingRunner()
            val entry = WindowsRunEntry(ServiceDirectory(home), runner) { null }

            assertEquals(
                "Whether it starts with your session could not be checked: " +
                    "The variable SystemRoot is not set, so reg.exe cannot be found.",
                SessionLine.of(entry.state()),
            )
            assertEquals(emptyList(), runner.commands)
        }
    }
}

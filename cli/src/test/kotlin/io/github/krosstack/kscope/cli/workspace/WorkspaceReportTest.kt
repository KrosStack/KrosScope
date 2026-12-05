package io.github.krosstack.kscope.cli.workspace

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.testing.test
import io.github.krosstack.kscope.service.registry.RegistrationOutcome
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class WorkspaceReportTest {
    @Test
    fun `a refusal prints the entire cleanup diagnostic on standard error with exit code one`() {
        val message = "name taken. The cloned checkout at clone could not be completely removed. " +
            "Delete clone before the next attempt."
        val outcome = RegistrationOutcome.Refused(RegistrationOutcome.Reason.NAME_TAKEN, message)
        val command = object : CliktCommand(name = "report") {
            override fun run() {
                report(Path.of("workspace"), outcome)
            }
        }

        val result = command.test(emptyList())

        assertEquals(1, result.statusCode)
        assertEquals("", result.stdout)
        assertEquals(message, result.stderr.trimEnd())
    }
}

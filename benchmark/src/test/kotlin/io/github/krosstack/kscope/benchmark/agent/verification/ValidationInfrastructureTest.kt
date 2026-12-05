package io.github.krosstack.kscope.benchmark.agent.verification

import io.github.krosstack.kscope.benchmark.agent.AgentRunnerFixture
import io.github.krosstack.kscope.benchmark.agent.AgentTask
import io.github.krosstack.kscope.benchmark.agent.CompileStatus
import io.github.krosstack.kscope.benchmark.agent.FailureCode
import io.github.krosstack.kscope.benchmark.agent.RunFailure
import io.github.krosstack.kscope.benchmark.agent.VerificationRecord
import io.github.krosstack.kscope.benchmark.agent.agentJson
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspaceFactory
import kotlinx.serialization.encodeToString
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ValidationInfrastructureTest : AgentRunnerFixture() {
    private val failure = RunFailure(FailureCode.WORKSPACE_ERROR, "COLLECT_OUTPUT: unreadable output")

    @Test
    fun `successful references cannot validate a baseline with infrastructure failures`() {
        val result = validate(baseFailure = failure)

        assertFalse(result.valid)
        assertTrue(result.attempts.all { it.baseFails != true })
        assertTrue(result.attempts.all { it.referencePasses == true })
        assertTrue(result.problems.any { it.contains("base") && it.contains("COLLECT_OUTPUT") })
        assertFalse(result.problems.any { it.contains("base state passes") })
        assertTrue(ValidationReport.markdown(listOf(result)).contains("no verdict"))
    }

    @Test
    fun `reference infrastructure failures are exported without a task verdict`() {
        val result = validate(referenceFailure = failure)

        assertFalse(result.valid)
        result.attempts.forEach { assertNull(it.referencePasses) }
        assertFalse(result.problems.any { it.contains("reference patch fails") })
        assertTrue(result.problems.any { it.contains("reference") && it.contains("COLLECT_OUTPUT") })
        assertTrue(agentJson.encodeToString(result).contains("\"referencePasses\": null"))
    }

    private fun validate(baseFailure: RunFailure? = null, referenceFailure: RunFailure? = null): TaskValidationResult {
        val task = prepare()
        val verifier = object : Verifier {
            override fun verify(
                task: AgentTask,
                workspace: Workspace,
                logDirectory: Path,
                limit: Duration?,
            ): VerificationRecord {
                val fixed = Files.readString(workspace.root.resolve("src/Greeting.txt")) == "goodbye\n"
                val failed = if (fixed) referenceFailure else baseFailure
                return VerificationRecord(fixed && failed == null, CompileStatus.PASSED, 1, 1, failure = failed)
            }
        }
        return TaskValidator(source, temp, verifier, out::resolve, WorkspaceFactory(git)).validate(task, 3) {}
    }
}

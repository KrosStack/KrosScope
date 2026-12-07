package io.github.krosstack.kscope.benchmark.agent.verification

import io.github.krosstack.kscope.benchmark.agent.AgentTask
import io.github.krosstack.kscope.benchmark.agent.VerificationRecord
import io.github.krosstack.kscope.benchmark.agent.launch.ChildEnvironment
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessOutcome
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration

internal class GradleVerifier(
    private val runner: ProcessRunner = ProcessRunner(),
    private val environment: Map<String, String> = System.getenv(),
    private val androidSdk: String? = null,
) : Verifier {
    override fun verify(
        task: AgentTask,
        workspace: Workspace,
        logDirectory: Path,
        limit: Duration?,
    ): VerificationRecord {
        val log = logDirectory.resolve("gradle.log")
        val stderr = logDirectory.resolve("gradle.err")
        val spec = ProcessSpec(command(task, workspace), workspace.root, gradleEnvironment(), null, stderr)
        val outcome = runner.run(spec, log, limit ?: Duration.ofMinutes(task.spec.verify.timeoutMinutes.toLong()))
        return assess(task, workspace.root, log, outcome)
    }

    private fun assess(task: AgentTask, workspace: Path, log: Path, outcome: ProcessOutcome): VerificationRecord = try {
        VerificationAssessment.assess(task.spec, TestResults.read(workspace), gradleLog(outcome, Files.readString(log)))
    } catch (error: IOException) {
        VerificationAssessment.assess(task.spec, emptyMap(), gradleLog(outcome, "", "COLLECT_OUTPUT: ${error.message}"))
    } catch (error: SecurityException) {
        VerificationAssessment.assess(task.spec, emptyMap(), gradleLog(outcome, "", "COLLECT_OUTPUT: ${error.message}"))
    }

    private fun gradleLog(outcome: ProcessOutcome, text: String, failure: String? = null): GradleLog = GradleLog(
        text,
        outcome.exitCode,
        outcome.timedOut,
        outcome.wallMs / MILLIS_PER_SECOND,
        failureDetail = listOfNotNull(outcome.failureDetail, failure).takeIf { it.isNotEmpty() }?.joinToString("; "),
    )

    private fun command(task: AgentTask, workspace: Workspace): List<String> {
        val wrapper = workspace.root.toAbsolutePath().resolve(if (isWindows()) "gradlew.bat" else "gradlew").toString()
        return listOf(wrapper) + task.spec.verify.gradleTasks + GRADLE_OPTIONS
    }

    private fun gradleEnvironment(): Map<String, String> {
        val additions = buildMap {
            if (environment.keys.none { it.equals("GRADLE_OPTS", ignoreCase = true) }) put("GRADLE_OPTS", CLIENT_HEAP)
            androidSdk?.let { put("ANDROID_HOME", it) }
        }
        return ChildEnvironment.with(environment, additions)
    }

    private companion object {
        const val CLIENT_HEAP = "-Xmx256m"
        const val MILLIS_PER_SECOND = 1000
        val GRADLE_OPTIONS = listOf(
            "--no-build-cache",
            "--console=plain",
            "--continue",
            "-Dorg.gradle.daemon.idletimeout=600000",
        )
    }
}

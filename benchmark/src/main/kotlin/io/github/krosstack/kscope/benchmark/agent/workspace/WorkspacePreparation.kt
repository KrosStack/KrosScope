package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.AgentTask
import io.github.krosstack.kscope.benchmark.agent.Arm
import io.github.krosstack.kscope.benchmark.agent.RunDeadline
import io.github.krosstack.kscope.benchmark.agent.agentJson
import io.github.krosstack.kscope.benchmark.agent.launch.ChildEnvironment
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import kotlinx.serialization.encodeToString
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal class WorkspacePreparation(
    private val factory: WorkspaceFactory,
    private val contexts: ContextPreparer,
    private val command: (Path) -> List<String> = PreparationCommand::of,
) {
    fun prepare(task: AgentTask, arm: Arm, runRoot: Path, source: Path, deadline: RunDeadline): PreparationResult {
        Files.deleteIfExists(runRoot.resolve(BASE_FINGERPRINT))
        if (deadline.reached) throw PreparationTimeout()
        val input = PreparationInput(
            source.toString(),
            runRoot.toString(),
            arm,
            task.spec.statement,
            task.spec.goldFiles.toSet(),
            contexts.budget,
            contexts.estimator.id.value,
        )
        return if (deadline === RunDeadline.NONE) prepareHere(input) else bounded(input, deadline)
    }

    fun prepareHere(input: PreparationInput): PreparationResult {
        val root = Path.of(input.runRoot)
        Files.deleteIfExists(root.resolve(BASE_FINGERPRINT))
        val workspace = factory.create(Path.of(input.source), root.resolve(WorkspaceLayout.WORKSPACE))
        val pending = root.resolve("$BASE_FINGERPRINT.tmp")
        Files.writeString(pending, workspace.baseFingerprint)
        Files.move(pending, root.resolve(BASE_FINGERPRINT), StandardCopyOption.ATOMIC_MOVE)
        val leaks = workspace.forbiddenEntries(WorkspaceLayout.FORBIDDEN_NAMES)
        check(leaks.isEmpty()) { "The workspace copy holds forbidden entries: ${leaks.joinToString()}" }
        val context = contexts.prepare(
            input.arm,
            input.statement,
            workspace.root,
            root.resolve(WorkspaceLayout.INDEX),
            input.gold,
        )
        return PreparationResult(workspace.baseFingerprint, context)
    }

    private fun bounded(input: PreparationInput, deadline: RunDeadline): PreparationResult {
        val root = Path.of(input.runRoot).toAbsolutePath()
        Files.createDirectories(root)
        val request = root.resolve("preparation-input.json")
        Files.writeString(request, agentJson.encodeToString(input))
        val spec = ProcessSpec(
            command(request),
            root,
            ChildEnvironment.isolatedGit(),
            null,
            root.resolve("preparation.err"),
        )
        if (deadline.reached) throw PreparationTimeout()
        val result = ProcessRunner().run(spec, root.resolve("preparation.out"), checkNotNull(deadline.remaining))
        if (result.timedOut || deadline.reached) throw PreparationTimeout()
        check(result.failures.isEmpty() && result.exitCode == 0) {
            val detail = result.failureDetail ?: Files.readString(root.resolve("preparation.err")).take(ERROR_LIMIT)
            "exit ${result.exitCode}: $detail"
        }
        return agentJson.decodeFromString<PreparationResult>(Files.readString(root.resolve(RESULT)))
    }

    companion object {
        const val RESULT = "preparation-result.json"
        private const val BASE_FINGERPRINT = "base-fingerprint.txt"
        private const val ERROR_LIMIT = 300

        fun baseFingerprintAt(root: Path): String? {
            val file = root.resolve(BASE_FINGERPRINT)
            return if (Files.isRegularFile(file)) Files.readString(file) else null
        }
    }
}

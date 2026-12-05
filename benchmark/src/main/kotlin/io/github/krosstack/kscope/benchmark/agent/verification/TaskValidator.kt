package io.github.krosstack.kscope.benchmark.agent.verification

import io.github.krosstack.kscope.benchmark.agent.AgentTask
import io.github.krosstack.kscope.benchmark.agent.SingleRun
import io.github.krosstack.kscope.benchmark.agent.workspace.FileTrees
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspaceFactory
import java.nio.file.Files
import java.nio.file.Path

internal class TaskValidator(
    private val source: Path,
    private val tempRoot: Path,
    private val verifier: Verifier,
    private val logs: (String) -> Path,
    private val factory: WorkspaceFactory = WorkspaceFactory(),
) {
    fun validate(task: AgentTask, repeats: Int, print: (String) -> Unit): TaskValidationResult {
        val problems = patchProblems(task).toMutableList()
        val attempts = (1..repeats).map { repeat ->
            print("validate ${task.id} repeat $repeat")
            attempt(task, repeat).also { print("  ${describe(it)}") }
        }
        problems += attempts.flatMap(::problemsOf)
        return TaskValidationResult(task.id, problems.isEmpty(), problems, attempts)
    }

    private fun attempt(task: AgentTask, repeat: Int): ValidationAttempt {
        val key = "${task.id}-validate-r$repeat"
        val baseLogs = logs(key).resolve("base").also { Files.createDirectories(it) }
        val referenceLogs = logs(key).resolve("reference").also { Files.createDirectories(it) }
        val root = tempRoot.resolve(key)
        try {
            val workspace = factory.create(source, root.resolve(SingleRun.WORKSPACE))
            workspace.copyIn(task.hiddenTests)
            val base = verifier.verify(task, workspace, baseLogs)
            workspace.restoreBase()
            check(workspace.applyPatch(task.referencePatch)) { "${task.id}: the reference patch does not apply" }
            workspace.copyIn(task.hiddenTests)
            val reference = verifier.verify(task, workspace, referenceLogs)
            return ValidationAttempt(
                repeat = repeat,
                baseFails = base.verdict?.not(),
                referencePasses = reference.verdict,
                baseSeconds = base.seconds,
                referenceSeconds = reference.seconds,
                baseCompile = base.compile,
                referenceMissing = reference.missing,
                referenceRegressions = reference.regressions,
                baseFailure = base.failure,
                referenceFailure = reference.failure,
            )
        } finally {
            FileTrees.deleteQuietly(root)
        }
    }

    private fun patchProblems(task: AgentTask): List<String> {
        val allowed = task.spec.goldFiles.toSet() + task.spec.mayEditFiles
        return task.patchFiles().filter { it !in allowed }.map { "the reference patch touches $it, not a gold file" }
    }

    private fun problemsOf(attempt: ValidationAttempt): List<String> = listOfNotNull(
        when (attempt.baseFails) {
            null -> "repeat ${attempt.repeat}: base verification has no verdict: ${attempt.baseFailure}"
            false -> "repeat ${attempt.repeat}: the base state passes verification"
            true -> null
        },
        when (attempt.referencePasses) {
            null -> "repeat ${attempt.repeat}: reference verification has no verdict: ${attempt.referenceFailure}"
            false -> "repeat ${attempt.repeat}: the reference patch fails"
            true -> null
        },
    )

    private fun describe(attempt: ValidationAttempt): String =
        "base fails: ${attempt.baseFails ?: "no verdict"} (${attempt.baseSeconds} s), " +
            "reference passes: ${attempt.referencePasses ?: "no verdict"} (${attempt.referenceSeconds} s)"
}

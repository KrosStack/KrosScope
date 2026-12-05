package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.AgentExecutor
import io.github.krosstack.kscope.benchmark.agent.launch.AgentRequest
import io.github.krosstack.kscope.benchmark.agent.telemetry.ParseContext
import io.github.krosstack.kscope.benchmark.agent.verification.Verifier
import io.github.krosstack.kscope.benchmark.agent.workspace.ContextPreparer
import io.github.krosstack.kscope.benchmark.agent.workspace.FileTrees
import io.github.krosstack.kscope.benchmark.agent.workspace.PreparationTimeout
import io.github.krosstack.kscope.benchmark.agent.workspace.PromptTemplate
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspaceFactory
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspaceLayout
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspacePreparation
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.Path
import java.sql.SQLException
import java.time.Duration

internal class SingleRun(
    private val environment: RunEnvironment,
    private val executor: AgentExecutor,
    private val verifier: Verifier,
    private val contexts: ContextPreparer,
    private val factory: WorkspaceFactory = WorkspaceFactory(),
) {
    fun inputsOf(task: AgentTask): String = inputsOf(task, factory.baseFingerprint(environment.source))

    private fun inputsOf(task: AgentTask, base: String): String = Fingerprint.of(
        sequenceOf(INPUT_VERSION, base, task.contentDigest()).map { it.toByteArray(Charsets.UTF_8) },
    )

    fun execute(
        task: AgentTask,
        arm: Arm,
        repeat: Int,
        timeout: Duration,
        deadline: RunDeadline = RunDeadline.NONE,
    ): RunRecord {
        val runRoot = environment.tempRoot.resolve(RunRecord.runKey(task.id, arm, repeat))
        val start = RunStart(runRoot, deadline)
        var inputs = ""
        fun failure(error: Exception): RunRecord {
            val failedInputs = inputs.ifEmpty { recoveredInputsOf(task, runRoot) }
            return failedRecord(task, arm, repeat, error, start).copy(inputs = failedInputs)
        }
        return try {
            val session = prepare(task, arm, repeat, start)
            inputs = session.inputs
            if (deadline.reached) throw PreparationTimeout()
            finish(session, runAgent(session, deadline.limit(timeout)), deadline)
        } catch (error: PreparationTimeout) {
            failure(error).copy(failure = RunFailure(FailureCode.TIMEOUT, error.message))
        } catch (error: IllegalStateException) {
            failure(error)
        } catch (error: IllegalArgumentException) {
            failure(error)
        } catch (error: IOException) {
            failure(error)
        } catch (error: UncheckedIOException) {
            failure(error)
        } catch (error: SQLException) {
            failure(error)
        } finally {
            if (!environment.keepWorkspaces) FileTrees.deleteQuietly(runRoot)
        }
    }

    private fun recoveredInputsOf(task: AgentTask, runRoot: Path): String =
        WorkspacePreparation.baseFingerprintAt(runRoot)?.let { inputsOf(task, it) }.orEmpty()

    private fun prepare(task: AgentTask, arm: Arm, repeat: Int, start: RunStart): RunSession {
        val prepared = WorkspacePreparation(factory, contexts).prepare(
            task,
            arm,
            start.root,
            environment.source,
            start.deadline,
        )
        val logs = environment.logs(RunRecord.runKey(task.id, arm, repeat)).also { Files.createDirectories(it) }
        val workspace = factory.open(start.root.resolve(WORKSPACE), prepared.baseFingerprint)
        val inputs = inputsOf(task, workspace.baseFingerprint)
        val context = prepared.context
        val prompt = PromptTemplate.render(task.spec.statement, context.markdown)
        val promptFile = logs.resolve("prompt.txt").also { Files.writeString(it, prompt) }
        val request = AgentRequest(workspace, prompt, promptFile, logs, task.referencePatch)
        return RunSession(task, arm, repeat, workspace, logs, context, request, start, inputs)
    }

    private fun runAgent(session: RunSession, timeout: Duration): RunRecord {
        val spec = session.task.spec
        val root = session.workspace.root.toString()
        val parseContext = ParseContext(spec.goldFiles.toSet(), session.workspace.baseFiles(), root)
        val agentStart = System.nanoTime()
        val run = executor.execute(session.request, parseContext, timeout)
        val agentMs = elapsedMs(agentStart)
        return RunRecord(
            taskId = session.task.id,
            arm = session.arm,
            repeat = session.repeat,
            agent = executor.name,
            model = executor.model,
            dryRun = executor.dryRun,
            status = if (run.failure == null) RunStatus.COMPLETED else RunStatus.FAILED,
            failure = run.failure,
            context = session.context.record,
            telemetry = run.telemetry,
            gold = goldRecord(spec, session.workspace.changedFiles()),
            timing = RunTiming(session.start.instant.toString(), agentMs),
            inputs = session.inputs,
        )
    }

    private fun finish(session: RunSession, skeleton: RunRecord, deadline: RunDeadline): RunRecord {
        if (skeleton.status == RunStatus.FAILED) {
            return skeleton.copy(timing = skeleton.timing.copy(totalMs = elapsedMs(session.start.clock)))
        }
        val verifyStart = System.nanoTime()
        session.workspace.copyIn(session.task.hiddenTests)
        val requested = Duration.ofMinutes(session.task.spec.verify.timeoutMinutes.toLong())
        val allowed = deadline.limit(requested)
        val verification = verifier.verify(session.task, session.workspace, session.logs, allowed)
        val timing = skeleton.timing.copy(verifyMs = elapsedMs(verifyStart), totalMs = elapsedMs(session.start.clock))
        val record = skeleton.copy(
            status = if (verification.failure == null) RunStatus.COMPLETED else RunStatus.FAILED,
            failure = verification.failure,
            verification = verification,
            timing = timing,
        )
        return if (verification.timedOut && allowed < requested) record.endedByGlobalLimit() else record
    }

    private fun RunRecord.endedByGlobalLimit() = copy(
        status = RunStatus.FAILED,
        failure = RunFailure(
            FailureCode.TIMEOUT,
            listOfNotNull("the global time limit ended the verification", verification?.failure?.detail)
                .joinToString("; "),
        ),
    )

    private fun goldRecord(spec: AgentTaskSpec, changed: List<String>): GoldRecord {
        val expected = spec.goldFiles.toSet()
        val allowed = expected + spec.mayEditFiles
        return GoldRecord(
            modifiedFiles = changed,
            goldFilesHit = changed.filter { it in expected },
            goldFilesMissed = spec.goldFiles.filter { it !in changed }.sorted(),
            unnecessaryFiles = changed.filter { it !in allowed },
        )
    }

    private fun failedRecord(task: AgentTask, arm: Arm, repeat: Int, error: Exception, start: RunStart) = RunRecord(
        taskId = task.id,
        arm = arm,
        repeat = repeat,
        agent = executor.name,
        model = executor.model,
        dryRun = executor.dryRun,
        status = RunStatus.FAILED,
        failure = RunFailure(FailureCode.WORKSPACE_ERROR, error.message?.take(DETAIL_LIMIT)),
        timing = RunTiming(start.instant.toString(), totalMs = elapsedMs(start.clock)),
    )

    private fun elapsedMs(start: Long): Long = (System.nanoTime() - start) / NANOS_PER_MILLI

    companion object {
        const val WORKSPACE = WorkspaceLayout.WORKSPACE
        const val INDEX = WorkspaceLayout.INDEX
        private const val DETAIL_LIMIT = 300
        private const val INPUT_VERSION = "indexed-snapshot-v2"
        private const val NANOS_PER_MILLI = 1_000_000L
        val FORBIDDEN_NAMES = WorkspaceLayout.FORBIDDEN_NAMES
    }
}

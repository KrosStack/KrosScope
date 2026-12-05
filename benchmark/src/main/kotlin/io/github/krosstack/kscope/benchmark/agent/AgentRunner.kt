package io.github.krosstack.kscope.benchmark.agent

internal class AgentRunner(
    private val settings: RunnerSettings,
    private val store: RunStore,
    private val single: SingleRun,
    private val print: (String) -> Unit,
) {
    fun run(tasks: List<AgentTask>, dryRun: Boolean): RunSummary = store.locked {
        val plan = RunPlan.build(tasks, settings.arms, settings.repeats, settings.seed)
        val deadline = RunDeadline.after(settings.globalCap)
        val ledger = RunLedger()
        plan.forEachIndexed { index, planned ->
            val kept = store.load(planned.key)?.takeIf { reusable(it, planned.task) }
            when {
                kept != null -> {
                    ledger.reused += planned.key
                    if (!kept.completed) ledger.failed += planned.key
                    if (dryRun) checkExpectation(kept, ledger)
                }

                deadline.reached -> ledger.notStarted += planned.key

                else -> {
                    print("run ${index + 1}/${plan.size} ${planned.key}")
                    execute(planned, deadline, dryRun, ledger)
                }
            }
        }
        ledger.summary()
    }

    private fun reusable(record: RunRecord, task: AgentTask): Boolean =
        (record.completed || settings.keepFailed) && record.inputs == single.inputsOf(task)

    private fun execute(planned: PlannedRun, deadline: RunDeadline, dryRun: Boolean, ledger: RunLedger) {
        val record = single.execute(planned.task, planned.arm, planned.repeat, settings.perRunTimeout, deadline)
        store.save(record)
        print("  ${describe(record)}")
        if (record.completed) ledger.completed += planned.key else ledger.failed += planned.key
        if (dryRun) checkExpectation(record, ledger)
    }

    private fun checkExpectation(record: RunRecord, ledger: RunLedger) {
        expectation(record)?.let { ledger.mismatches += "${record.key}: $it" }
    }

    private fun describe(record: RunRecord): String = when {
        !record.completed -> "failed: ${record.effectiveFailure?.code?.label}"
        record.verification?.verdict == null -> "verification: no verdict"
        record.verification.verdict == true -> "verified: pass"
        else -> "verified: fail"
    }

    private fun expectation(record: RunRecord): String? {
        val passed = record.verification?.verdict
        return when {
            !record.completed -> "the stand-in run failed: ${record.effectiveFailure?.code?.label}"
            passed == null -> "verification has no verdict"
            record.agent == "reference" && passed != true -> "verification must pass after the reference patch"
            record.agent == "noop" && passed != false -> "verification must fail without a change"
            else -> null
        }
    }
}

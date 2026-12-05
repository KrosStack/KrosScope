package io.github.krosstack.kscope.analyzer.kotlin.process

import io.github.krosstack.kscope.analyzer.kotlin.WorkerSettings

/** Starts a worker for one piece of work; every call starts a new JVM. */
internal class WorkerLauncher(
    private val command: (String?) -> WorkerCommand,
    private val timeouts: WorkerTimeouts = WorkerTimeouts.DEFAULT,
) {
    fun start(heap: String? = null, onDiagnostic: (String) -> Unit): WorkerStart = when (val found = command(heap)) {
        is WorkerCommand.Missing -> WorkerStart.Unavailable(found.reason)
        is WorkerCommand.Runnable -> KotlinWorkerProcess.start(found.arguments, timeouts, onDiagnostic)
    }

    companion object {
        fun fromEnvironment(settings: () -> WorkerSettings = { WorkerSettings.NONE }): WorkerLauncher =
            WorkerLauncher(command = { heap ->
                val selected = heap ?: WorkerHeap.resolve(System::getenv, settings()).forSourceBytes(0)
                WorkerLocator.system().command(heap = selected)
            })
    }
}

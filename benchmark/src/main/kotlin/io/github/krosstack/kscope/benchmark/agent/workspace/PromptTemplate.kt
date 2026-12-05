package io.github.krosstack.kscope.benchmark.agent.workspace

internal object PromptTemplate {
    const val VERSION = "p8-1"

    fun render(statement: String, context: String?): String = buildString {
        appendLine("You are working in the root directory of a software project. Complete the task below by editing")
        appendLine("the project's files in place. Nobody can answer questions during the run, so decide and act.")
        appendLine("The project is built and its tests are run after you finish. Stop when the change is complete.")
        appendLine()
        appendLine("## Task")
        appendLine()
        appendLine(statement.trim())
        if (context != null) {
            appendLine()
            appendLine("## Context")
            appendLine()
            appendLine("This source context was collected automatically for the task. It can be incomplete, and it may")
            appendLine("contain files that do not matter.")
            appendLine()
            appendLine(context.trim())
        }
    }
}

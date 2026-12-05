package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.retrieval.SignalKind

internal fun describe(kind: SignalKind): TaskReason = when (kind) {
    SignalKind.LEXICAL_SYMBOL -> TaskReason(
        "declaration matches",
        "Declaration text matches the task.",
    )

    SignalKind.LEXICAL_ARTIFACT -> TaskReason(
        "file text matches",
        "The file's path or content matches the task.",
    )

    SignalKind.GRAPH -> TaskReason("linked to matches", "This file connects to files that match the task.")

    SignalKind.HISTORY -> TaskReason(
        "changed often",
        "This file has changed more often than other files that match the task.",
    )

    SignalKind.EXACT -> TaskReason("exact mention", "A name or path in the task leads to this file.")

    SignalKind.TEST_REFERENCE, SignalKind.TEST_RELATION -> describeTest(kind)

    SignalKind.TEST_EDIT -> TaskReason("matches the task", "The test file itself matches the task.")

    SignalKind.SEMANTIC -> TaskReason("similar meaning", "The file has a similar meaning to the task.")

    SignalKind.CATEGORY -> TaskReason(
        "kind matches",
        "The file contains a kind of declaration suggested by the task.",
    )
}

private fun describeTest(kind: SignalKind): TaskReason = if (kind == SignalKind.TEST_REFERENCE) {
    TaskReason("uses matching code", "This test uses code in files that match the task.")
} else {
    TaskReason("tests matching code", "This test covers files that match the task.")
}

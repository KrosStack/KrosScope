package io.github.krosstack.kscope.context.fragment

import io.github.krosstack.kscope.model.context.ContextFragment

internal fun ContextFragment.withMetadata(contributors: List<ContextFragment>): ContextFragment = copy(
    role = contributors.maxBy { it.role.priority() }.role,
    evidenceNote = contributors.flatMap { it.evidenceNote?.lines().orEmpty() }.distinct().sorted()
        .joinToString("\n").ifEmpty { null },
)

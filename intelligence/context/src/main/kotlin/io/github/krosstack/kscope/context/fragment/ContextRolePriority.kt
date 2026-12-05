package io.github.krosstack.kscope.context.fragment

import io.github.krosstack.kscope.model.context.ContextRole

private val ROLE_ORDER = listOf(ContextRole.READ, ContextRole.TEST, ContextRole.BOUNDARY, ContextRole.EDIT)

internal fun ContextRole.priority(): Int = ROLE_ORDER.indexOf(this)

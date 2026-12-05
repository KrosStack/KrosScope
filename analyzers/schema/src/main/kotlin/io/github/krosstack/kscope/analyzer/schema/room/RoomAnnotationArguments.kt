package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.model.Symbol

internal fun Symbol.roomArgument(key: String): String? =
    attributes["annotation.androidx.room.$key"] ?: attributes["annotation.$key"]

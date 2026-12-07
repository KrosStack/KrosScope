package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.jvm

import io.github.krosstack.kscope.analyzer.kotlin.worker.TemporarySources
import io.github.krosstack.kscope.analyzer.kotlin.worker.analyze
import io.github.krosstack.kscope.analyzer.kotlin.worker.symbols
import kotlin.test.assertEquals

internal fun assertResolvedParameters(
    name: String,
    text: String,
    expected: String,
    vararg others: Pair<String, String>,
) {
    TemporarySources().use { sources ->
        val module = sources.module(name to text, *others)
        val method = analyze(module).symbols().single { it.name == "f" }
        assertEquals(expected, method.attributes["jvm.parameter-descriptors"])
    }
}

package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.assertEquals

internal fun assertBindingSelection(
    source: String,
    selected: Boolean,
    vararg others: Pair<String, String>,
    unread: List<String> = emptyList(),
) {
    val plugin = OutlineFixture().use {
        it.ofSourceTexts(mapOf("ConventionPlugin.kt" to source) + others)
            .getValue("ConventionPlugin.kt").pluginClasses.single()
    }
    val calls = bindingDescendants(plugin.apply)
    val setup = calls.single { it.name == "setup" }

    assertEquals(selected, setup.inlined)
    assertEquals(
        if (selected) listOf("java") else emptyList(),
        bindingDescendants(setup.body)
            .filter { it.name == "apply" }.flatMap { it.literals() },
    )
    assertEquals((if (selected) unread else unread + "setup").sorted(), plugin.notInlined)
}

private fun bindingDescendants(calls: List<ScriptCall>): List<ScriptCall> =
    calls.flatMap { listOf(it) + bindingDescendants(it.body) }

/** No source declaration can take the call, so it is a call of something outside the sources. */
internal fun assertExternalCall(source: String, vararg others: Pair<String, String>) {
    val plugin = OutlineFixture().use {
        it.ofSourceTexts(mapOf("ConventionPlugin.kt" to source) + others)
            .getValue("ConventionPlugin.kt").pluginClasses.single()
    }
    val setup = bindingDescendants(plugin.apply).single { it.name == "setup" }

    assertEquals(false, setup.inlined)
    assertEquals(emptyList(), plugin.notInlined)
}

internal fun assertParameterCall(parameters: String, call: String, selected: Boolean) {
    val source = """
        class ConventionPlugin : Plugin<Project> {
            fun setup($parameters) { project.plugins.apply("java") }
            override fun apply(target: Project) { $call }
        }
    """.trimIndent()
    if (selected) assertBindingSelection(source, true) else assertExternalCall(source)
}

package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.assertEquals

fun assertHelper(member: String, call: String = "setup(target)", inlined: Boolean = true) {
    val source = """
        class ConventionPlugin : external.Base(), Plugin<Project> {
            $member
            override fun apply(target: Project) { $call }
        }
    """.trimIndent()

    assertSource(source, inlined)
}

fun assertSource(source: String, inlined: Boolean) {
    val plugin = OutlineFixture().use {
        it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
    }
    val calls = descendants(plugin.apply)
    val setup = calls.singleOrNull { it.name == "setup" }

    assertEquals(inlined, setup?.inlined == true)
    assertEquals(
        if (inlined) listOf("java") else emptyList(),
        calls.filter { it.name == "apply" }.flatMap {
            it.literals()
        },
    )
    assertEquals(if (inlined) emptyList() else listOf("setup"), plugin.notInlined)
}

private fun descendants(calls: List<ScriptCall>): List<ScriptCall> = calls.flatMap { listOf(it) + descendants(it.body) }

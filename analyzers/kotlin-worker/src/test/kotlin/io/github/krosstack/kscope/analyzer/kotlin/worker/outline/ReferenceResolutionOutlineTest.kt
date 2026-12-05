package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.LineIndex
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptOutline
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReferenceResolutionOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `helper outlines follow only unique reachable declarations`() {
        (ReferenceResolutionCases.all + MainResolutionCases.all).forEach { case ->
            val actual = fixture.ofSourceTexts(case.sources)
            val expected = case.sources.mapValues { (name, _) ->
                if (name == "ConventionPlugin.kt") expectedOutline(case) else ScriptOutline(emptyList())
            }

            assertEquals(expected, actual, case.name)
        }
    }

    private fun expectedOutline(case: ReferenceResolutionCase): ScriptOutline {
        val source = case.sources.getValue("ConventionPlugin.kt")
        val lines = LineIndex(source)
        val start = source.indexOf("class ConventionPlugin")
        val range = lines.range(start, source.lastIndexOf('}') + 1)
        val callStart = source.indexOf("${case.callName}(target)")
        val callEnd = source.indexOf(" }", callStart)
        val callRange = lines.range(callStart, callEnd)
        val setup = ScriptCall(
            name = case.callName,
            receiver = null,
            arguments = listOf(ScriptArgument(null, null, "target", ScriptExpression.Access("target"))),
            body = if (case.inlined) helperBody(callRange, case.pluginId) else emptyList(),
            assignments = emptyMap(),
            range = callRange,
            inlined = case.inlined,
            hasLambda = case.hasLambda,
        )
        val plugin = PluginClassOutline(
            name = "acme.ConventionPlugin",
            apply = listOf(binding("target", null, range), setup),
            range = range,
            notInlined = case.notInlined,
        )
        return ScriptOutline(emptyList(), listOf(plugin))
    }

    private fun helperBody(range: TextRange, pluginId: String): List<ScriptCall> = listOf(
        binding("project", ScriptArgument(null, null, "target", ScriptExpression.Access("target")), range),
        ScriptCall(
            name = "apply",
            receiver = "project.plugins",
            arguments = listOf(ScriptArgument(null, pluginId, "\"$pluginId\"")),
            body = emptyList(),
            assignments = emptyMap(),
            range = range,
        ),
    )

    private fun binding(name: String, value: ScriptArgument?, range: TextRange): ScriptCall = ScriptCall(
        name = "val",
        receiver = null,
        arguments = listOf(ScriptArgument(null, name, name)) + listOfNotNull(value),
        body = emptyList(),
        assignments = emptyMap(),
        range = range,
        typeArguments = listOf("Project"),
    )
}

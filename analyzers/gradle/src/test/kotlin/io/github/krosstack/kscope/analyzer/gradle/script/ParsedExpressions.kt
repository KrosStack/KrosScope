package io.github.krosstack.kscope.analyzer.gradle.script

import io.github.krosstack.kscope.analyzer.gradle.groovy.GroovyScriptOutliner
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptOutline

internal object ParsedExpressions {
    private val kotlin by lazy {
        val resource = checkNotNull(javaClass.getResource("/expressions.gradle.kts.outline.json"))
        KscopeJson.decodeFromString(ScriptOutline.serializer(), resource.readText()).calls.flatMap { it.arguments }
    }

    fun of(text: String): ScriptArgument = kotlin.firstOrNull {
        it.expression == text.trim()
    } ?: groovy(text)

    fun groovy(text: String): ScriptArgument = GroovyScriptOutliner().outlineOf("value($text)")
        ?.calls?.singleOrNull()?.arguments?.singleOrNull() ?: ScriptArgument(null, null, text, ScriptExpression.Unknown)
}

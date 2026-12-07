package io.github.krosstack.kscope.analyzer.gradle.script

import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptCall
import java.util.Collections
import java.util.IdentityHashMap

private val conditionalKeywords = setOf("if", "when", "for", "while", "do", "try")
private val escapingKeywords = setOf("leave")
private val localExits = setOf("return", "throw")
private val placeholderRange = TextRange(1, 1, 1, 1)

internal class ScriptConditions(calls: List<ScriptCall>) {
    private val ranges = calls.allCalls()
        .filter { it.isControlMarker() && it.name in conditionalKeywords && it.range != placeholderRange }
        .map { it.range }
    private val conditional = Collections.newSetFromMap(IdentityHashMap<ScriptCall, Boolean>())

    init {
        read(calls, inherited = false)
    }

    fun contains(call: ScriptCall): Boolean = call in conditional

    fun contains(call: ScriptCall, assignment: TextRange): Boolean = contains(call) ||
        ranges.any { contains(it, assignment) } || call.body.any {
            (guardsFollowing(it) || escapes(it)) &&
                (it.range == placeholderRange || startsBefore(it.range, assignment))
        }

    private fun startsBefore(first: TextRange, second: TextRange): Boolean = first.startLine < second.startLine ||
        (first.startLine == second.startLine && first.startColumn <= second.startColumn)

    private fun read(calls: List<ScriptCall>, inherited: Boolean): Boolean {
        var following = inherited
        var escapes = false
        calls.forEach { call ->
            val enclosed = following || ranges.any { contains(it, call.range) }
            if (enclosed) conditional += call
            val escaping = read(call.body, enclosed) || call.isMarker(escapingKeywords)
            escapes = escapes || escaping
            if (escaping || guardsFollowing(call)) following = true
        }
        return escapes
    }

    private fun escapes(call: ScriptCall): Boolean = call.isMarker(escapingKeywords) || call.body.any(::escapes)

    private fun guardsFollowing(call: ScriptCall): Boolean =
        call.isMarker(localExits) || (call.isMarker(conditionalKeywords) && call.range == placeholderRange)

    private fun ScriptCall.isMarker(names: Set<String>): Boolean = isControlMarker() && name in names

    private fun contains(outer: TextRange, inner: TextRange): Boolean {
        val startsInside = inner.startLine > outer.startLine ||
            (inner.startLine == outer.startLine && inner.startColumn >= outer.startColumn)
        val endsInside = inner.endLine < outer.endLine ||
            (inner.endLine == outer.endLine && inner.endColumn <= outer.endColumn)
        return startsInside && endsInside
    }
}

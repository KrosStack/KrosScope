package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.LineIndex
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control.ControlFlow
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control.controlBranches
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control.controlKeyword
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control.exitKeyword
import io.github.krosstack.kscope.spi.worker.ScriptAssignment
import io.github.krosstack.kscope.spi.worker.ScriptCall
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLabeledExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtScriptInitializer

private val assignmentTokens =
    setOf(KtTokens.EQ, KtTokens.PLUSEQ, KtTokens.MINUSEQ, KtTokens.MULTEQ, KtTokens.DIVEQ, KtTokens.PERCEQ)

/** The calls of a list of statements and the plain assignments among them. */
internal class Body(
    val calls: List<ScriptCall>,
    val assignments: Map<String, String>,
    val assignedValues: Map<String, ScriptAssignment>,
)

/**
 * Turns the statements of a script or of a lambda into a [Body]. A reader given [forms] reads the body of a function:
 * it keeps conditionals and loops as calls instead of listing their branches as if unconditional, keeps locals as
 * `val` calls, and inlines the functions that the body calls.
 */
internal class OutlineReader(
    private val lines: LineIndex,
    private val forms: SourceForms? = null,
    private val controlFlow: ControlFlow = ControlFlow.FLATTEN,
) {
    private val calls = CallReader(lines) { readStatements(it, nested = true) }
    private val assignments = AssignmentReader(lines)

    fun readStatements(statements: List<KtExpression>, nested: Boolean): Body {
        val readCalls = mutableListOf<ScriptCall>()
        val readAssignments = linkedMapOf<String, String>()
        val values = linkedMapOf<String, ScriptAssignment>()
        statements.flatMap(::leavesOf).forEach { leaf ->
            val assignment = (leaf as? KtBinaryExpression)?.takeIf { it.operationToken in assignmentTokens }
            when {
                assignment != null && nested && assignment.operationToken == KtTokens.EQ -> {
                    assignments.entryOf(assignment)?.let { readAssignments += it }
                    assignments.valueOf(assignment)?.let { values += it }
                    readCalls += listOfNotNull(unrepresented(assignment))
                }

                assignment != null ->
                    readCalls += listOfNotNull(assignments.callOf(assignment), unrepresented(assignment))

                leaf is KtProperty -> readCalls += listOfNotNull(propertyCall(leaf))

                else -> readCalls += listOfNotNull(callOf(leaf))
            }
        }
        return Body(readCalls, readAssignments, values)
    }

    private fun unrepresented(assignment: KtBinaryExpression): ScriptCall? =
        markerOf(assignment, "unknown").takeIf { assignments.entryOf(assignment) == null }

    private fun propertyCall(property: KtProperty): ScriptCall? = when {
        forms != null -> forms.valueCall(property) { calls.callOf(it, property) }
        controlFlow == ControlFlow.MARK -> declarationOf(property)
        else -> calls.delegatedCall(property) ?: declarationOf(property)
    }

    private fun declarationOf(property: KtProperty): ScriptCall? = markerOf(property, "declaration")?.let { marker ->
        val value = property.initializer?.let { ExpressionReader(lines).argument(null, it) }
        val assigned = value?.let { mapOf(property.name.orEmpty() to ScriptAssignment(it, marker.range)) }
        if (assigned == null) marker else marker.copy(assignedValues = assigned)
    }

    private fun callOf(leaf: KtExpression): ScriptCall? {
        if (forms == null) return controlMarker(leaf) ?: calls.callOf(leaf, leaf) ?: markerOf(leaf, "unknown")
        return forms.controlCall(leaf) { readStatements(it, nested = true) }
            ?: calls.callOf(leaf, leaf)?.let { forms.inlined(it, leaf) }
    }

    private fun controlMarker(leaf: KtExpression): ScriptCall? {
        val keyword = controlBranches(leaf)?.let { controlKeyword(leaf) } ?: exitKeyword(leaf)
        return keyword?.takeIf { controlFlow != ControlFlow.FLATTEN }?.let { markerOf(leaf, it) }
    }

    private fun markerOf(leaf: KtExpression, name: String): ScriptCall? {
        if (controlFlow == ControlFlow.FLATTEN) return null
        return ScriptCall(
            name,
            null,
            emptyList(),
            emptyList(),
            emptyMap(),
            lines.range(leaf.textRange.startOffset, leaf.textRange.endOffset),
        )
    }

    private fun leavesOf(statement: KtExpression): List<KtExpression> =
        forms?.unwrap(statement)?.flatMap(::leavesOf) ?: when {
            statement is KtLabeledExpression -> listOfNotNull(statement.baseExpression).flatMap(::leavesOf)
            statement is KtScriptInitializer -> listOfNotNull(statement.body).flatMap(::leavesOf)
            forms == null && controlFlow != ControlFlow.MARK -> controlLeaves(statement)
            else -> listOf(statement)
        }

    private fun controlLeaves(statement: KtExpression): List<KtExpression> {
        val branches = controlBranches(statement) ?: return listOf(statement)
        val marker = if (controlFlow == ControlFlow.ANNOUNCE) listOf(statement) else emptyList()
        return marker + branches.flatMap(::branchLeaves)
    }

    private fun branchLeaves(branch: KtExpression): List<KtExpression> =
        if (branch is KtBlockExpression) branch.statements.flatMap(::leavesOf) else leavesOf(branch)
}

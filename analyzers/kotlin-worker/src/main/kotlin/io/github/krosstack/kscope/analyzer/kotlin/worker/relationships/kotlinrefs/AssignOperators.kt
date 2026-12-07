package io.github.krosstack.kscope.analyzer.kotlin.worker.relationships.kotlinrefs

import io.github.krosstack.kscope.analyzer.kotlin.worker.relationships.Attempt
import org.jetbrains.kotlin.analysis.api.symbols.KaNamedFunctionSymbol
import org.jetbrains.kotlin.psi.KtBinaryExpression

private const val ASSIGN_SUFFIX = "Assign"

/** Whether the compound assignment calls an operator such as `plusAssign` instead of assigning its target. */
internal fun KotlinResolver.callsAssignOperator(assignment: KtBinaryExpression): Boolean {
    val symbols = (symbolsOf(assignment) as? Attempt.Resolved)?.symbols.orEmpty()
    return symbols.any { it is KaNamedFunctionSymbol && it.name.asString().endsWith(ASSIGN_SUFFIX) }
}

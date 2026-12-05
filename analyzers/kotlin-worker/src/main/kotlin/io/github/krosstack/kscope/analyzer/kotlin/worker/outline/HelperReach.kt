package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.HelperCandidates
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

/**
 * Which declarations a call without a visible receiver provably reaches: top-level and local declarations, explicit
 * imports, and the members of the classes enclosing the call, of their supertypes and companions, and of the receiver
 * of the extension function the call is written in. Only such a declaration is followed; any other member stays a
 * candidate, because a receiver the reader cannot see, or an override, may supply it.
 * With an explicit receiver, top-level and local declarations are reached only if they are extension functions.
 */
internal class HelperReach(
    private val symbols: SourceSymbols,
    private val inheritance: HelperInheritance,
    private val receivers: ReceiverTypes,
    private val candidates: HelperCandidates,
) {
    fun reaches(declaration: KtNamedDeclaration, name: String, statement: KtExpression, scope: ReadScope): Boolean {
        if (declaration.containingClassOrObject == null || declaration.getStrictParentOfType<KtFunction>() != null) {
            return receiverExpression(statement) == null ||
                (declaration as? KtNamedFunction)?.receiverTypeReference != null
        }
        val extended = statement.getStrictParentOfType<KtNamedFunction>()?.receiverTypeReference
        val owners = receivers.lexicalOwners(scope) + extended?.let(symbols::classes).orEmpty()
        val members = owners.flatMap { inheritance.reachable(it, declaration.name.orEmpty()) }
        return declaration in members || declaration in candidates.imported(name, scope)
    }
}

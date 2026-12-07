package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtThisExpression
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.psiUtil.containingClassOrObject
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

internal class ReceiverTypes(private val symbols: SourceSymbols) {
    fun lexicalOwners(scope: ReadScope): List<KtClassOrObject> {
        val owners = generateSequence(scope.owner) { it.containingClassOrObject }.toList()
        val boundary = owners.indexOfFirst { !it.hasModifier(KtTokens.INNER_KEYWORD) }
        val instances = if (boundary < 0) owners else owners.take(boundary + 1)
        val available = (instances + owners.filterIsInstance<KtObjectDeclaration>()).toSet()
        return owners.flatMap { owner ->
            listOfNotNull(owner.takeIf { it in available }) +
                owner.declarations.filterIsInstance<KtObjectDeclaration>().filter { it.isCompanion() }
        }.distinct()
    }

    fun owners(expression: KtExpression?, scope: ReadScope, seen: Set<KtProperty> = emptySet()): List<KtClassOrObject> =
        when (expression) {
            is KtParenthesizedExpression -> owners(expression.expression, scope, seen)
            is KtThisExpression -> thisOwners(expression, scope)
            is KtNameReferenceExpression -> named(expression, scope, seen)
            is KtCallExpression -> declarations(expression.calleeExpression)
            is KtQualifiedExpression -> qualified(expression, scope, seen)
            else -> emptyList()
        }

    private fun named(
        expression: KtNameReferenceExpression,
        scope: ReadScope,
        seen: Set<KtProperty>,
    ): List<KtClassOrObject> {
        val name = expression.getReferencedName()
        val local = localValue(expression)
        val property = scope.owner?.declarations?.filterIsInstance<KtProperty>()?.singleOrNull { it.name == name }
        val constructor = (scope.owner as? KtClass)?.primaryConstructorParameters.orEmpty()
            .singleOrNull { it.hasValOrVar() && it.name == name }
        return when {
            local is KtProperty -> propertyTypes(local, scope, seen)
            local is KtParameter -> local.typeReference?.let(symbols::classes).orEmpty()
            local != null -> emptyList()
            property != null -> propertyTypes(property, scope, seen)
            constructor != null -> constructor.typeReference?.let(symbols::classes).orEmpty()
            else -> declarations(expression)
        }
    }

    private fun thisReference(expression: KtThisExpression, scope: ReadScope): KtTypeReference? =
        if (expression.getLabelName() == null) {
            scope.stack.lastOrNull()?.receiverTypeReference
        } else {
            (labelledOwner(expression) as? KtNamedFunction)?.receiverTypeReference
        }

    private fun thisOwners(expression: KtThisExpression, scope: ReadScope): List<KtClassOrObject> =
        if (expression.getLabelName() == null) {
            thisReference(expression, scope)?.let(symbols::classes)
                ?: listOfNotNull(scope.owner.takeIf { isOwnerThis(expression, scope) })
        } else {
            when (val owner = labelledOwner(expression)) {
                is KtClassOrObject -> listOf(owner)
                is KtNamedFunction -> owner.receiverTypeReference?.let(symbols::classes).orEmpty()
                else -> emptyList()
            }
        }

    private fun qualified(
        expression: KtQualifiedExpression,
        scope: ReadScope,
        seen: Set<KtProperty>,
    ): List<KtClassOrObject> {
        val selector = expression.selectorExpression
        val name = (selector as? KtNameReferenceExpression)?.getReferencedName()
        val properties = owners(expression.receiverExpression, scope, seen)
            .flatMap { propertyOwners(it, name, scope, seen) }
        val declarations = if (selector is KtCallExpression) {
            referencePath(expression.receiverExpression)?.let { receiver ->
                (selector.calleeExpression as? KtNameReferenceExpression)?.getReferencedName()?.let { "$receiver.$it" }
            }?.let { classesAt(it, expression) }.orEmpty()
        } else {
            declarations(expression)
        }
        return (properties + declarations).distinct()
    }

    private fun propertyOwners(
        owner: KtClassOrObject,
        name: String?,
        scope: ReadScope,
        seen: Set<KtProperty>,
    ): List<KtClassOrObject> {
        val declared = owner.declarations.filterIsInstance<KtProperty>().filter { it.name == name }
            .flatMap { propertyTypes(it, scope, seen) }
        val constructor = (owner as? KtClass)?.primaryConstructorParameters.orEmpty()
            .filter { it.hasValOrVar() && it.name == name }
            .flatMap { it.typeReference?.let(symbols::classes).orEmpty() }
        return declared + constructor
    }

    private fun propertyTypes(property: KtProperty, scope: ReadScope, seen: Set<KtProperty>): List<KtClassOrObject> =
        when {
            property in seen -> emptyList()
            property.typeReference != null -> checkNotNull(property.typeReference).let(symbols::classes)
            else -> owners(property.initializer, scope, seen + property)
        }

    private fun declarations(expression: KtExpression?): List<KtClassOrObject> =
        expression?.let { referencePath(it)?.let { path -> classesAt(path, expression) } }.orEmpty()

    private fun classesAt(path: String, expression: KtExpression): List<KtClassOrObject> =
        symbols.paths(path, expression.containingKtFile, expression.getStrictParentOfType<KtClassOrObject>())
            .flatMap(symbols::named).filterIsInstance<KtClassOrObject>()
}

private fun referencePath(expression: KtExpression?): String? = when (expression) {
    is KtNameReferenceExpression -> expression.getReferencedName()

    is KtQualifiedExpression -> referencePath(expression.receiverExpression)?.let { receiver ->
        (expression.selectorExpression as? KtNameReferenceExpression)?.getReferencedName()?.let { "$receiver.$it" }
    }

    else -> null
}

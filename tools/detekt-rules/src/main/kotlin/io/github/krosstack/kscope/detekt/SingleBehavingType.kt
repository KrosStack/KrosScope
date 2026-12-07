package io.github.krosstack.kscope.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.isPrivate

/** Unknown member bindings leave the call counted as a use of the shared private function. */
public class SingleBehavingType(config: Config) :
    Rule(config, "A class, object or interface with behaviour has its own file.") {

    override fun visitKtFile(file: KtFile) {
        val behavingTypes = file.behavingTypes()
        if (behavingTypes.areLinkedByPrivateDeclarationsOf(file)) return
        val names = behavingTypes.joinToString { it.name.orEmpty() }
        report(Finding(Entity.atPackageOrFirstDecl(file), "$names each have behaviour. Give each its own file."))
    }
}

private fun KtFile.behavingTypes(): List<KtClassOrObject> {
    val declared = declaredTypesByPath()
    return declarations.filterIsInstance<KtClassOrObject>().filter { it.hasBehaviour(declared) }
}

private fun KtClassOrObject.hasBehaviour(declared: Map<List<String>, KtClassOrObject>) =
    !isPrivate() && !isSealed() && !extendsSealedTypeOf(declared) && declaredFunctionCount() >= 2

private fun KtClassOrObject.declaredFunctionCount() = declarations.count { it is KtNamedFunction && it.name != null }

private fun List<KtClassOrObject>.areLinkedByPrivateDeclarationsOf(file: KtFile): Boolean {
    val privateDeclarations = file.declarations.filterIsInstance<KtNamedDeclaration>().filter { it.isPrivate() }
    return map { it.referencedNames(privateDeclarations) }.mergeOverlapping().size <= 1
}

private fun List<Set<String>>.mergeOverlapping(): List<Set<String>> = fold(emptyList()) { groups, names ->
    val (overlapping, apart) = groups.partition { group -> group.any { it in names } }
    apart + listOf(overlapping.flatten().toSet() + names)
}

private fun KtClassOrObject.referencedNames(privateDeclarations: List<KtNamedDeclaration>): Set<String> {
    val ownFunctions = declarations.filterIsInstance<KtNamedFunction>().filter { it.name != null }
    val ownOthers = declarations.filterIsInstance<KtNamedDeclaration>().filter { it !is KtNamedFunction }
        .mapNotNull { it.name } + primaryConstructorParameters.mapNotNull { it.name }
    return collectDescendantsOfType<KtSimpleNameExpression>()
        .filter { reference -> privateDeclarations.any { reference.canReferTo(it) } }
        .filterNot { reference -> reference.isShadowedBy(ownFunctions) }
        .map { it.getReferencedName() }.toSet() - ownOthers.toSet()
}

private fun KtSimpleNameExpression.canReferTo(declaration: KtNamedDeclaration): Boolean {
    if (getReferencedName() != declaration.name) return false
    return declaration !is KtNamedFunction || declaration.receiverTypeReference != null || !hasNonPackageReceiver()
}

private fun KtSimpleNameExpression.hasNonPackageReceiver(): Boolean {
    val access = (parent as? KtCallExpression)?.takeIf { it.calleeExpression == this } ?: this
    val qualified = access.parent as? KtQualifiedExpression
    val callableReference = parent as? KtCallableReferenceExpression
    val isCallableSelector = callableReference != null &&
        callableReference.callableReference == this && callableReference.receiverExpression != null
    val hasQualifiedReceiver = qualified != null && qualified.selectorExpression == access &&
        !qualified.isPackageQualifier()
    return hasQualifiedReceiver || isCallableSelector
}

private fun KtQualifiedExpression.isPackageQualifier(): Boolean = this is KtDotQualifiedExpression &&
    receiverExpression.packagePath() == containingKtFile.packageFqName.pathSegments().map { it.asString() }

private fun KtExpression.packagePath(): List<String>? = when (this) {
    is KtSimpleNameExpression -> listOf(getReferencedName())

    is KtDotQualifiedExpression -> {
        val receiver = receiverExpression.packagePath()
        val selector = selectorExpression as? KtSimpleNameExpression
        if (receiver != null && selector != null) receiver + selector.getReferencedName() else null
    }

    else -> null
}

private fun KtSimpleNameExpression.isShadowedBy(functions: List<KtNamedFunction>): Boolean {
    val candidates = functions.filter { it.name == getReferencedName() }
    val call = (parent as? KtCallExpression)?.takeIf { it.calleeExpression == this }
    return when {
        candidates.isEmpty() -> false
        call == null -> true
        else -> candidates.any { ArgumentBinding(it).bind(call) == ArgumentApplicability.Accepts }
    }
}

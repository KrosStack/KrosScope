package io.github.krosstack.kscope.detekt

import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

internal fun KtFile.declaredTypesByPath(): Map<List<String>, KtClassOrObject> =
    collectDescendantsOfType<KtClassOrObject>().filter { it.name != null && !it.isLocal }.associateBy { it.path() }

internal fun KtClassOrObject.isSealed() = hasModifier(KtTokens.SEALED_KEYWORD)

private fun KtClassOrObject.path(): List<String> =
    generateSequence(this) { it.getStrictParentOfType<KtClassOrObject>() }.mapNotNull { it.name }.toList().reversed()

internal fun KtClassOrObject.extendsSealedTypeOf(declared: Map<List<String>, KtClassOrObject>): Boolean {
    val scope = path().dropLast(1)
    val packageSegments = containingKtFile.packageFqName.pathSegments().map { it.asString() }
    return superTypeListEntries.mapNotNull { it.typeReference?.typeElement as? KtUserType }
        .any { type -> declared.resolve(type.path().withoutPrefix(packageSegments), scope)?.isSealed() == true }
}

private fun List<String>.withoutPrefix(prefix: List<String>) =
    if (take(prefix.size) == prefix) drop(prefix.size) else this

private fun KtUserType.path(): List<String> =
    generateSequence(this) { it.qualifier }.mapNotNull { it.referencedName }.toList().reversed()

private fun Map<List<String>, KtClassOrObject>.resolve(reference: List<String>, scope: List<String>) =
    (scope.size downTo 0).firstNotNullOfOrNull { this[scope.take(it) + reference] }
